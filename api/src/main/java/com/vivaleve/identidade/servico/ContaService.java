package com.vivaleve.identidade.servico;

import com.vivaleve.compartilhado.auditoria.AuditoriaService;
import com.vivaleve.compartilhado.crypto.Argon2PasswordHasher;
import com.vivaleve.compartilhado.crypto.TokenDigester;
import com.vivaleve.compartilhado.outbox.OutboxService;
import com.vivaleve.compartilhado.web.ApiExceptionHandler.RegraNegocioException;
import com.vivaleve.identidade.dados.PerfilUsuarioRepository;
import com.vivaleve.identidade.dados.TokenContaRepository;
import com.vivaleve.identidade.dados.UsuarioPapelRepository;
import com.vivaleve.identidade.dados.UsuarioRepository;
import com.vivaleve.identidade.dominio.PerfilUsuario;
import com.vivaleve.identidade.dominio.TokenConta;
import com.vivaleve.identidade.dominio.Usuario;
import com.vivaleve.identidade.dominio.UsuarioPapel;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ContaService {
    private static final Duration VALIDADE_ATIVACAO = Duration.ofHours(24);
    private static final Duration VALIDADE_RECUPERACAO = Duration.ofMinutes(30);

    private final UsuarioRepository usuarios;
    private final UsuarioPapelRepository papeis;
    private final PerfilUsuarioRepository perfis;
    private final TokenContaRepository tokens;
    private final Argon2PasswordHasher passwordHasher;
    private final TokenDerivacaoService derivacao;
    private final TokenDigester digester;
    private final OutboxService outbox;
    private final AuditoriaService auditoria;
    private final Clock relogio;
    private final SecureRandom aleatorio = new SecureRandom();

    public ContaService(UsuarioRepository usuarios, UsuarioPapelRepository papeis,
                        PerfilUsuarioRepository perfis, TokenContaRepository tokens,
                        Argon2PasswordHasher passwordHasher, TokenDerivacaoService derivacao,
                        TokenDigester digester, OutboxService outbox, AuditoriaService auditoria, Clock relogio) {
        this.usuarios = usuarios;
        this.papeis = papeis;
        this.perfis = perfis;
        this.tokens = tokens;
        this.passwordHasher = passwordHasher;
        this.derivacao = derivacao;
        this.digester = digester;
        this.outbox = outbox;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    public record ContaCriada(String publicId, String tokenAtivacao) {}

    @Transactional
    public ContaCriada criarContaInterna(String email, String nome, String papel, Long atorId, String ip) {
        String emailNormalizado = ValidacaoIdentidade.normalizarEmail(email);
        String nomeValido = ValidacaoIdentidade.validarNome(nome);
        if (!Autorizacoes.MEMBRO.equals(papel)) {
            throw new RegraNegocioException("PAPEL_INVALIDO", "Papel invalido", HttpStatus.BAD_REQUEST);
        }
        Instant agora = relogio.instant();
        var existente = usuarios.findByEmail(emailNormalizado);
        if (existente.isPresent()) {
            auditoria.registrar("CONTA_CRIACAO_IDEMPOTENTE", AuditoriaService.SUCESSO,
                    "painel", atorId, existente.get().getId(), ip, Map.of());
            return new ContaCriada(existente.get().getPublicId(), null);
        }

        byte[] senhaAleatoria = new byte[32];
        aleatorio.nextBytes(senhaAleatoria);
        Usuario usuario = new Usuario();
        usuario.preencher(UUID.randomUUID().toString(), emailNormalizado,
                passwordHasher.gerarHash(Base64.getUrlEncoder().withoutPadding().encodeToString(senhaAleatoria)), agora);
        usuario = usuarios.save(usuario);

        PerfilUsuario perfil = new PerfilUsuario();
        perfil.preencher(usuario.getId(), nomeValido, agora);
        perfis.save(perfil);

        UsuarioPapel papelUsuario = new UsuarioPapel();
        papelUsuario.preencher(usuario.getId(), Autorizacoes.MEMBRO, atorId, agora);
        papeis.save(papelUsuario);

        TokenConta token = emitirToken(usuario, "ativacao", VALIDADE_ATIVACAO, agora, ip, null);
        String tokenTexto = derivacao.gerar("ativacao", token.getPublicId(), usuario.getPublicId());
        outbox.enfileirar("ativacao_conta", emailNormalizado,
                Map.of("tokenPublicId", token.getPublicId(), "publicId", usuario.getPublicId(), "tipo", "ativacao"));
        auditoria.registrar("CONTA_CRIADA", AuditoriaService.SUCESSO,
                "painel", atorId, usuario.getId(), ip, Map.of("publicId", usuario.getPublicId()));
        return new ContaCriada(usuario.getPublicId(), tokenTexto);
    }

    // E-mail da conta de um token de ativação ainda válido: a tela mostra que ele é o usuário de acesso.
    @Transactional(readOnly = true)
    public String emailDaAtivacao(String token) {
        return tokens.findByTokenHash(digester.hash(token == null ? "" : token))
                .filter(t -> "ativacao".equals(t.getTipo()) && t.getUsadoEm() == null
                        && t.getExpiraEm().isAfter(relogio.instant()))
                .flatMap(t -> usuarios.findById(t.getUsuarioId()))
                .map(Usuario::getEmail)
                .orElseThrow(() -> new RegraNegocioException("TOKEN_INVALIDO", "Token invalido ou expirado",
                        HttpStatus.BAD_REQUEST));
    }

    @Transactional
    public void ativar(String token, String senha, String ip) {
        ValidacaoIdentidade.validarSenhaAssinante(senha);
        Instant agora = relogio.instant();
        TokenConta registro = tokens.findByTokenHash(digester.hash(token))
                .orElseThrow(() -> new RegraNegocioException("TOKEN_INVALIDO",
                        "Token invalido ou expirado", HttpStatus.BAD_REQUEST));
        if (!"ativacao".equals(registro.getTipo()) || tokens.consumir(registro.getId(), agora) == 0) {
            throw new RegraNegocioException("TOKEN_INVALIDO", "Token invalido ou expirado", HttpStatus.BAD_REQUEST);
        }
        Usuario usuario = usuarios.findById(registro.getUsuarioId())
                .orElseThrow(() -> new IllegalStateException("Usuario do token nao localizado"));
        usuario.atualizarSenha(passwordHasher.gerarHash(senha), agora);
        usuario.ativar(agora);
        usuarios.save(usuario);
        auditoria.registrar("CONTA_ATIVADA", AuditoriaService.SUCESSO,
                "app", usuario.getId(), usuario.getId(), ip, Map.of());
    }

    @Transactional
    public void solicitarRecuperacao(String email, String ip, String agente) {
        Instant agora = relogio.instant();
        usuarios.findByEmail(ValidacaoIdentidade.normalizarEmail(email)).ifPresent(usuario -> {
            if ("ativa".equals(usuario.getEstado())) {
                TokenConta token = emitirToken(usuario, "recuperacao_senha", VALIDADE_RECUPERACAO, agora, ip, agente);
                // Como na ativação: o envio deriva o link a partir do tokenPublicId (o texto do token não fica na fila).
                outbox.enfileirar("recuperacao_senha", usuario.getEmail(), Map.of("tokenPublicId", token.getPublicId(),
                        "publicId", usuario.getPublicId(), "tipo", "recuperacao_senha"));
            }
            auditoria.registrar("RECUPERACAO_SOLICITADA", AuditoriaService.SUCESSO,
                    "app", null, usuario.getId(), ip, Map.of());
        });
    }

    @Transactional
    public void redefinirSenha(String token, String novaSenha, String ip) {
        ValidacaoIdentidade.validarSenhaAssinante(novaSenha);
        Instant agora = relogio.instant();
        TokenConta registro = tokens.findByTokenHash(digester.hash(token))
                .orElseThrow(() -> new RegraNegocioException("TOKEN_INVALIDO",
                        "Token invalido ou expirado", HttpStatus.BAD_REQUEST));
        if (!"recuperacao_senha".equals(registro.getTipo()) || tokens.consumir(registro.getId(), agora) == 0) {
            throw new RegraNegocioException("TOKEN_INVALIDO", "Token invalido ou expirado", HttpStatus.BAD_REQUEST);
        }
        Usuario usuario = usuarios.findById(registro.getUsuarioId())
                .orElseThrow(() -> new IllegalStateException("Usuario do token nao localizado"));
        usuario.atualizarSenha(passwordHasher.gerarHash(novaSenha), agora);
        usuarios.save(usuario);
        auditoria.registrar("SENHA_REDEFINIDA", AuditoriaService.SUCESSO,
                "app", usuario.getId(), usuario.getId(), ip, Map.of());
    }

    @Transactional
    public void atualizarPerfil(Long usuarioId, String nome, String ip) {
        String nomeValido = ValidacaoIdentidade.validarNome(nome);
        PerfilUsuario perfil = perfis.findByUsuarioId(usuarioId)
                .orElseThrow(() -> new RegraNegocioException("PERFIL_AUSENTE", "Perfil nao localizado",
                        HttpStatus.NOT_FOUND));
        perfil.atualizarNome(nomeValido, relogio.instant());
        // Grava já: quem chama pode ler o nome em seguida na mesma transação (ex.: PerfilService).
        perfis.saveAndFlush(perfil);
        auditoria.registrar("PERFIL_ATUALIZADO", AuditoriaService.SUCESSO,
                "app", usuarioId, usuarioId, ip, Map.of());
    }

    private TokenConta emitirToken(Usuario usuario, String tipo, Duration validade,
                                   Instant agora, String ip, String agente) {
        String tokenPublicId = UUID.randomUUID().toString();
        String texto = derivacao.gerar(tipo, tokenPublicId, usuario.getPublicId());
        TokenConta token = new TokenConta();
        token.preencher(tokenPublicId, usuario.getId(), tipo, digester.hash(texto), agora,
                agora.plus(validade),
                ip == null ? null : digester.hash(ip),
                agente == null ? null : digester.hash(agente));
        return tokens.save(token);
    }
}
