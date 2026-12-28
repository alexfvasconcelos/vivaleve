package com.vivaleve.identidade.servico;

import com.vivaleve.compartilhado.auditoria.AuditoriaService;
import com.vivaleve.compartilhado.crypto.TokenDigester;
import com.vivaleve.compartilhado.outbox.OutboxService;
import com.vivaleve.compartilhado.web.ApiExceptionHandler.RegraNegocioException;
import com.vivaleve.identidade.dados.ConviteEquipeRepository;
import com.vivaleve.identidade.dados.UsuarioRepository;
import com.vivaleve.identidade.dominio.ConviteEquipe;
import com.vivaleve.identidade.dominio.Usuario;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ConviteService {
    private static final Duration VALIDADE = Duration.ofDays(7);

    private final ConviteEquipeRepository convites;
    private final UsuarioRepository usuarios;
    private final TokenDerivacaoService derivacao;
    private final TokenDigester digester;
    private final OutboxService outbox;
    private final AuditoriaService auditoria;
    private final EquipeService equipe;
    private final Clock relogio;

    public ConviteService(ConviteEquipeRepository convites, UsuarioRepository usuarios,
                          TokenDerivacaoService derivacao, TokenDigester digester,
                          OutboxService outbox, AuditoriaService auditoria, EquipeService equipe,
                          Clock relogio) {
        this.convites = convites;
        this.usuarios = usuarios;
        this.derivacao = derivacao;
        this.digester = digester;
        this.outbox = outbox;
        this.auditoria = auditoria;
        this.equipe = equipe;
        this.relogio = relogio;
    }

    public record ConviteCriado(String publicId, String token) {}

    @Transactional
    public ConviteCriado convidar(String email, String papel, Long adminId, String ip) {
        String emailNormalizado = ValidacaoIdentidade.normalizarEmail(email);
        if (!Autorizacoes.NUTRICIONISTA.equals(papel) && !Autorizacoes.ADMIN.equals(papel)) {
            throw new RegraNegocioException("PAPEL_INVALIDO", "Papel invalido", HttpStatus.BAD_REQUEST);
        }
        Instant agora = relogio.instant();
        var existente = convites.findByEmailAndPapelAndAceitoEmIsNullAndRevogadoEmIsNull(emailNormalizado, papel);
        if (existente.isPresent()) {
            auditoria.registrar("CONVITE_IDEMPOTENTE", AuditoriaService.SUCESSO,
                    "painel", adminId, null, ip, Map.of("convitePublicId", existente.get().getPublicId()));
            return new ConviteCriado(existente.get().getPublicId(), null);
        }
        String publicId = UUID.randomUUID().toString();
        String token = derivacao.gerar("convite_equipe", publicId, emailNormalizado);
        ConviteEquipe convite = new ConviteEquipe();
        convite.preencher(publicId, emailNormalizado, papel, digester.hash(token), adminId,
                agora, agora.plus(VALIDADE));
        convites.save(convite);
        outbox.enfileirar("convite_equipe", emailNormalizado,
                Map.of("convitePublicId", publicId, "papel", papel, "tipo", "convite_equipe"));
        auditoria.registrar("CONVITE_CRIADO", AuditoriaService.SUCESSO,
                "painel", adminId, null, ip, Map.of("convitePublicId", publicId, "papel", papel));
        return new ConviteCriado(publicId, token);
    }

    @Transactional
    public Usuario aceitar(String token, String nome, String senha, String ip) {
        ConviteEquipe convite = convites.findByTokenHash(digester.hash(token))
                .orElseThrow(() -> new RegraNegocioException("CONVITE_INVALIDO",
                        "Convite invalido ou expirado", HttpStatus.BAD_REQUEST));
        Instant agora = relogio.instant();
        if (convites.consumir(convite.getId(), agora) == 0) {
            throw new RegraNegocioException("CONVITE_INVALIDO", "Convite invalido ou expirado",
                    HttpStatus.BAD_REQUEST);
        }
        Usuario usuario = usuarios.findByEmail(convite.getEmail()).orElse(null);
        if (usuario == null) {
            usuario = equipe.criar(convite.getEmail(), nome, senha, convite.getPapel(),
                    convite.getConvidadoPorUsuarioId(), ip);
        } else {
            equipe.atribuirPapel(usuario, convite.getPapel(), convite.getConvidadoPorUsuarioId(), ip);
        }
        auditoria.registrar("CONVITE_ACEITO", AuditoriaService.SUCESSO,
                "painel", usuario.getId(), usuario.getId(), ip, Map.of("papel", convite.getPapel()));
        return usuario;
    }
}
