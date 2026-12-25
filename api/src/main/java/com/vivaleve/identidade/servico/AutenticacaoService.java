package com.vivaleve.identidade.servico;

import com.vivaleve.compartilhado.auditoria.AuditoriaService;
import com.vivaleve.compartilhado.crypto.Argon2PasswordHasher;
import com.vivaleve.compartilhado.seguranca.EnderecoCliente;
import com.vivaleve.compartilhado.seguranca.TaxaLimiteService;
import com.vivaleve.compartilhado.web.ApiExceptionHandler.RegraNegocioException;
import com.vivaleve.identidade.dados.UsuarioRepository;
import com.vivaleve.identidade.dominio.Usuario;
import com.vivaleve.identidade.sessao.ContextoAcesso;
import com.vivaleve.identidade.sessao.PrefixoCookieHttpSessionIdResolver;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.time.Clock;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AutenticacaoService {
    private static final Logger log = LoggerFactory.getLogger(AutenticacaoService.class);
    private static final String SENHA_DUMMY =
            "$argon2id$v=19$m=65536,t=3,p=1$AAAAAAAAAAAAAAAAAAAAAA$AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA";
    private static final int LIMITE_FALHAS_CONTA = 5;
    private static final long SEGUNDOS_BLOQUEIO = 300;

    private final UsuarioRepository usuarios;
    private final Argon2PasswordHasher passwordHasher;
    private final TaxaLimiteService taxaLimite;
    private final AuditoriaService auditoria;
    private final Autorizacoes autorizacoes;
    private final SessaoService sessaoService;
    private final Clock relogio;
    private final boolean exigir2faPainel;

    public AutenticacaoService(UsuarioRepository usuarios, Argon2PasswordHasher passwordHasher,
                               TaxaLimiteService taxaLimite, AuditoriaService auditoria,
                               Autorizacoes autorizacoes, SessaoService sessaoService, Clock relogio,
                               @Value("${vivaleve.seguranca.exigir-2fa-painel:true}") boolean exigir2faPainel,
                               Environment ambiente) {
        this.usuarios = usuarios;
        this.passwordHasher = passwordHasher;
        this.taxaLimite = taxaLimite;
        this.auditoria = auditoria;
        this.autorizacoes = autorizacoes;
        this.sessaoService = sessaoService;
        this.relogio = relogio;
        this.exigir2faPainel = exigir2faPainel;
        // 2FA desligado é exceção temporária de desenvolvimento (pendência registrada em 06 §8.4).
        if (!exigir2faPainel) {
            if (ambiente.acceptsProfiles(Profiles.of("prod", "hml"))) {
                throw new IllegalStateException("2FA do painel nao pode ser desativado em prod/hml");
            }
            log.warn("2FA DO PAINEL DESATIVADO (vivaleve.seguranca.exigir-2fa-painel=false). Somente desenvolvimento.");
        }
    }

    @Transactional
    public Usuario autenticar(String email, String senha, ContextoAcesso contexto,
                              HttpServletRequest request, HttpSession session) {
        String emailNormalizado = normalizar(email);
        String ip = EnderecoCliente.obter(request);
        var limite = taxaLimite.avaliar(contexto.valor(), emailNormalizado, request);
        if (limite.bloqueado()) {
            auditoria.registrar("LOGIN_BLOQUEADO_RATE_LIMIT", AuditoriaService.BLOQUEADO, contexto.valor(),
                    null, null, ip, Map.of("esperaSegundos", limite.esperaSegundos()));
            throw credenciaisInvalidas();
        }

        Usuario usuario = usuarios.findByEmailParaAtualizar(emailNormalizado).orElse(null);
        boolean senhaValida = passwordHasher.verificar(senha,
                usuario == null ? SENHA_DUMMY : usuario.getSenhaHash());
        if (usuario == null || usuario.getEstado().equals("encerrada")) {
            auditoria.registrar("LOGIN_FALHA", AuditoriaService.FALHA, contexto.valor(),
                    null, usuario == null ? null : usuario.getId(), ip, Map.of());
            throw credenciaisInvalidas();
        }
        usuario.desbloquearSeExpirado(relogio.instant());
        if (!senhaValida || !usuario.podeAutenticar(relogio.instant())) {
            if (senhaValida) {
                usuario.limparFalhas(relogio.instant());
            } else {
                usuario.registrarFalha(relogio.instant(), LIMITE_FALHAS_CONTA, SEGUNDOS_BLOQUEIO);
            }
            usuarios.save(usuario);
            auditoria.registrar("LOGIN_FALHA", AuditoriaService.FALHA, contexto.valor(),
                    null, usuario.getId(), ip, Map.of("estado", usuario.getEstado()));
            throw credenciaisInvalidas();
        }

        boolean papelPermitido = contexto == ContextoAcesso.APP
                ? autorizacoes.papeisDoUsuario(usuario.getId()).contains(Autorizacoes.MEMBRO)
                : autorizacoes.possuiPapelEquipe(usuario.getId());
        if (!papelPermitido) {
            auditoria.registrar("LOGIN_FALHA_CONTEXTO", AuditoriaService.FALHA, contexto.valor(),
                    null, usuario.getId(), ip, Map.of());
            throw credenciaisInvalidas();
        }

        usuario.limparFalhas(relogio.instant());
        usuarios.save(usuario);
        taxaLimite.limpar(contexto.valor(), emailNormalizado, request);
        request.changeSessionId();
        boolean fator2Concluido = contexto == ContextoAcesso.APP || !exigir2faPainel;
        session.setAttribute(PrefixoCookieHttpSessionIdResolver.ATRIBUTO_CONTEXTO, contexto.valor());
        session.setAttribute(SessaoService.ATRIBUTO_USUARIO_ID, usuario.getId());
        session.setAttribute(SessaoService.ATRIBUTO_PUBLIC_ID, usuario.getPublicId());
        session.setAttribute(SessaoService.ATRIBUTO_FATOR2, fator2Concluido);
        session.setAttribute("vivaleve.email", usuario.getEmail());
        SessaoService.salvarAutenticacao(session, new UsernamePasswordAuthenticationToken(
                usuario.getPublicId(), null, autorizacoes.autoridades(usuario.getId(), fator2Concluido)));
        sessaoService.registrar(request, session, usuario.getId(), contexto, fator2Concluido);
        auditoria.registrar("LOGIN_SUCESSO", AuditoriaService.SUCESSO, contexto.valor(),
                usuario.getId(), usuario.getId(), ip, Map.of());
        return usuario;
    }

    private RegraNegocioException credenciaisInvalidas() {
        return new RegraNegocioException("CREDENCIAIS_INVALIDAS",
                "Credenciais invalidas ou acesso temporariamente bloqueado", HttpStatus.UNAUTHORIZED);
    }

    private String normalizar(String email) {
        if (email == null) {
            return "";
        }
        return email.trim().toLowerCase(java.util.Locale.ROOT);
    }
}
