package com.vivaleve.identidade.servico;

import com.vivaleve.compartilhado.config.VivaleveProperties;
import com.vivaleve.compartilhado.crypto.TokenDigester;
import com.vivaleve.compartilhado.seguranca.EnderecoCliente;
import com.vivaleve.identidade.dados.DispositivoUsuarioRepository;
import com.vivaleve.identidade.dados.SessaoUsuarioRepository;
import com.vivaleve.identidade.dominio.DispositivoUsuario;
import com.vivaleve.identidade.dominio.SessaoUsuario;
import com.vivaleve.identidade.sessao.ContextoAcesso;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.time.Clock;
import java.time.Instant;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SessaoService {
    public static final String ATRIBUTO_USUARIO_ID = "vivaleve.usuarioId";
    public static final String ATRIBUTO_FATOR2 = "vivaleve.fator2";
    public static final String ATRIBUTO_PUBLIC_ID = "vivaleve.publicId";

    private final SessaoUsuarioRepository sessoes;
    private final DispositivoUsuarioRepository dispositivos;
    private final TokenDigester digester;
    private final VivaleveProperties properties;
    private final Clock relogio;

    public SessaoService(SessaoUsuarioRepository sessoes, DispositivoUsuarioRepository dispositivos,
                         TokenDigester digester, VivaleveProperties properties, Clock relogio) {
        this.sessoes = sessoes;
        this.dispositivos = dispositivos;
        this.digester = digester;
        this.properties = properties;
        this.relogio = relogio;
    }

    // Desde o Spring Security 6 o contexto não é salvo automaticamente: sem gravar na sessão,
    // a requisição seguinte chega anônima e toda rota protegida responde 403.
    public static void salvarAutenticacao(HttpSession session, Authentication autenticacao) {
        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(autenticacao);
        SecurityContextHolder.setContext(contexto);
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, contexto);
    }

    @Transactional
    public void registrar(HttpServletRequest request, HttpSession session, Long usuarioId,
                          ContextoAcesso contexto, boolean fator2Concluido) {
        Instant agora = relogio.instant();
        String fingerprint = digester.hash(EnderecoCliente.agente(request) + "|" + EnderecoCliente.obter(request));
        DispositivoUsuario dispositivo = dispositivos
                .findByUsuarioIdAndFingerprintHashAndRevogadoEmIsNull(usuarioId, fingerprint)
                .orElseGet(() -> {
                    DispositivoUsuario novo = new DispositivoUsuario();
                    novo.preencher(usuarioId, "Dispositivo local", fingerprint, agora);
                    return dispositivos.save(novo);
                });
        dispositivo.atualizarVistoPorUltimoEm(agora);
        SessaoUsuario registro = new SessaoUsuario();
        registro.preencher(usuarioId, dispositivo.getId(), contexto.valor(),
                digester.hash(session.getId()), fator2Concluido, agora,
                agora.plusSeconds(properties.sessao().maxAgeSeconds()),
                digester.hash(EnderecoCliente.obter(request)),
                digester.hash(EnderecoCliente.agente(request)));
        sessoes.save(registro);
    }

    @Transactional
    public void revogar(HttpSession session) {
        if (session == null) {
            return;
        }
        sessoes.findBySessaoIdHash(digester.hash(session.getId()))
                .ifPresent(registro -> registro.revogar(relogio.instant()));
        session.invalidate();
    }

    @Transactional
    public void rotacionar(HttpServletRequest request, HttpSession session, boolean fator2Concluido) {
        String hashAntigo = digester.hash(session.getId());
        request.changeSessionId();
        String hashNovo = digester.hash(session.getId());
        sessoes.findBySessaoIdHash(hashAntigo).ifPresent(registro -> {
            registro.atualizarSessaoIdHash(hashNovo);
            if (fator2Concluido) {
                registro.concluirFator2();
            }
        });
    }
}
