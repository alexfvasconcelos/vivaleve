package com.vivaleve.identidade.servico;

import com.vivaleve.compartilhado.auditoria.AuditoriaService;
import com.vivaleve.compartilhado.config.VivaleveProperties;
import com.vivaleve.compartilhado.crypto.TokenDigester;
import com.vivaleve.compartilhado.web.ApiExceptionHandler.RegraNegocioException;
import com.vivaleve.identidade.dados.BootstrapControleRepository;
import com.vivaleve.identidade.dominio.BootstrapControle;
import com.vivaleve.identidade.dominio.Usuario;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BootstrapService {
    private final BootstrapControleRepository controle;
    private final VivaleveProperties properties;
    private final TokenDigester digester;
    private final EquipeService equipe;
    private final AuditoriaService auditoria;
    private final Clock relogio;

    public BootstrapService(BootstrapControleRepository controle, VivaleveProperties properties,
                            TokenDigester digester, EquipeService equipe, AuditoriaService auditoria,
                            Clock relogio) {
        this.controle = controle;
        this.properties = properties;
        this.digester = digester;
        this.equipe = equipe;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    @Transactional
    public Usuario executar(String token, String email, String nome, String senha, String ip) {
        String esperado = properties.bootstrap().tokenHash();
        if (esperado == null || esperado.isBlank()) {
            throw new RegraNegocioException("BOOTSTRAP_NAO_CONFIGURADO",
                    "Bootstrap nao configurado", HttpStatus.SERVICE_UNAVAILABLE);
        }
        boolean valido = MessageDigest.isEqual(
                digester.hash(token == null ? "" : token).getBytes(StandardCharsets.UTF_8),
                esperado.getBytes(StandardCharsets.UTF_8));
        if (!valido) {
            auditoria.registrar("BOOTSTRAP_FALHA", AuditoriaService.FALHA,
                    "painel", null, null, ip, Map.of());
            throw new RegraNegocioException("CREDENCIAIS_INVALIDAS",
                    "Credenciais invalidas", HttpStatus.UNAUTHORIZED);
        }
        BootstrapControle registro = controle.buscarParaAtualizar();
        if (registro.isExecutado()) {
            auditoria.registrar("BOOTSTRAP_JA_EXECUTADO", AuditoriaService.BLOQUEADO,
                    "painel", null, null, ip, Map.of());
            throw new RegraNegocioException("BOOTSTRAP_CONCLUIDO",
                    "Bootstrap ja foi executado", HttpStatus.CONFLICT);
        }
        Usuario admin = equipe.criar(email, nome, senha, Autorizacoes.ADMIN, null, ip);
        registro.marcarExecutado(admin.getId(), relogio.instant());
        controle.save(registro);
        auditoria.registrar("BOOTSTRAP_EXECUTADO", AuditoriaService.SUCESSO,
                "painel", admin.getId(), admin.getId(), ip, Map.of());
        return admin;
    }
}
