package com.vivaleve.identidade.web;

import com.vivaleve.compartilhado.seguranca.EnderecoCliente;
import com.vivaleve.identidade.dados.UsuarioTotpRepository;
import com.vivaleve.identidade.servico.Autorizacoes;
import com.vivaleve.identidade.servico.AutenticacaoService;
import com.vivaleve.identidade.servico.BootstrapService;
import com.vivaleve.identidade.servico.ContaService;
import com.vivaleve.identidade.servico.SessaoService;
import com.vivaleve.identidade.sessao.ContextoAcesso;
import com.vivaleve.identidade.sessao.SessaoAtual;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthController {
    private final AutenticacaoService autenticacao;
    private final ContaService contas;
    private final BootstrapService bootstrap;
    private final SessaoService sessaoService;
    private final SessaoAtual sessaoAtual;
    private final Autorizacoes autorizacoes;
    private final UsuarioTotpRepository totp;

    public AuthController(AutenticacaoService autenticacao, ContaService contas,
                          BootstrapService bootstrap, SessaoService sessaoService,
                          SessaoAtual sessaoAtual, Autorizacoes autorizacoes, UsuarioTotpRepository totp) {
        this.autenticacao = autenticacao;
        this.contas = contas;
        this.bootstrap = bootstrap;
        this.sessaoService = sessaoService;
        this.sessaoAtual = sessaoAtual;
        this.autorizacoes = autorizacoes;
        this.totp = totp;
    }

    public record LoginRequest(String email, String senha) {}
    public record AtivacaoRequest(String token, String senha) {}
    public record SolicitarRecuperacaoRequest(String email) {}
    public record RedefinirSenhaRequest(String token, String novaSenha) {}
    public record BootstrapRequest(String token, String email, String nome, String senha) {}

    @GetMapping("/app/auth/csrf")
    public CsrfToken csrfApp(CsrfToken token) {
        return token;
    }

    @GetMapping("/painel/auth/csrf")
    public CsrfToken csrfPainel(CsrfToken token) {
        return token;
    }

    @PostMapping("/app/auth/login")
    public Map<String, Object> loginApp(@RequestBody LoginRequest body, HttpServletRequest request,
                                        HttpSession session) {
        var usuario = autenticacao.autenticar(body.email(), body.senha(), ContextoAcesso.APP, request, session);
        return Map.of("publicId", usuario.getPublicId(), "contexto", "app",
                "papeis", autorizacoes.papeisDoUsuario(usuario.getId()));
    }

    @PostMapping("/painel/auth/login")
    public Map<String, Object> loginPainel(@RequestBody LoginRequest body, HttpServletRequest request,
                                           HttpSession session) {
        var usuario = autenticacao.autenticar(body.email(), body.senha(), ContextoAcesso.PAINEL, request, session);
        boolean totpAtivo = totp.findByUsuarioId(usuario.getId())
                .filter(r -> r.getAtivadoEm() != null && r.getRevogadoEm() == null).isPresent();
        return Map.of("publicId", usuario.getPublicId(), "contexto", "painel",
                "fator2Concluido", false, "totpAtivo", totpAtivo, "papeis", List.of());
    }

    @PostMapping("/app/auth/logout")
    public ResponseEntity<Void> logoutApp(HttpServletRequest request) {
        sessaoService.revogar(request.getSession(false));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/painel/auth/logout")
    public ResponseEntity<Void> logoutPainel(HttpServletRequest request) {
        sessaoService.revogar(request.getSession(false));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/app/auth/me")
    public Map<String, Object> meApp(HttpServletRequest request) {
        Long id = sessaoAtual.usuarioId(request);
        return Map.of("publicId", sessaoAtual.publicId(request), "contexto", "app",
                "papeis", autorizacoes.papeisDoUsuario(id));
    }

    @GetMapping("/painel/auth/me")
    public Map<String, Object> mePainel(HttpServletRequest request) {
        Long id = sessaoAtual.usuarioId(request);
        boolean totpAtivo = totp.findByUsuarioId(id)
                .filter(r -> r.getAtivadoEm() != null && r.getRevogadoEm() == null).isPresent();
        return Map.of("publicId", sessaoAtual.publicId(request), "contexto", "painel",
                "fator2Concluido", sessaoAtual.fator2Concluido(request), "totpAtivo", totpAtivo,
                "papeis", autorizacoes.papeisDoUsuario(id));
    }

    public record TokenRequest(String token) {}

    @PostMapping("/app/auth/ativar/email")
    public Map<String, String> emailDaAtivacao(@RequestBody TokenRequest body) {
        return Map.of("email", contas.emailDaAtivacao(body == null ? null : body.token()));
    }

    @PostMapping("/app/auth/ativar")
    public ResponseEntity<Void> ativar(@RequestBody AtivacaoRequest body, HttpServletRequest request) {
        contas.ativar(body.token(), body.senha(), EnderecoCliente.obter(request));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/app/auth/recuperar-senha/solicitar")
    public ResponseEntity<Void> solicitarRecuperacao(@RequestBody SolicitarRecuperacaoRequest body,
                                                      HttpServletRequest request) {
        contas.solicitarRecuperacao(body.email(), EnderecoCliente.obter(request), EnderecoCliente.agente(request));
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/app/auth/recuperar-senha/redefinir")
    public ResponseEntity<Void> redefinirSenha(@RequestBody RedefinirSenhaRequest body,
                                               HttpServletRequest request) {
        contas.redefinirSenha(body.token(), body.novaSenha(), EnderecoCliente.obter(request));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/painel/auth/bootstrap")
    public ResponseEntity<Map<String, Object>> bootstrap(@RequestBody BootstrapRequest body,
                                                          HttpServletRequest request) {
        var admin = bootstrap.executar(body.token(), body.email(), body.nome(), body.senha(),
                EnderecoCliente.obter(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("publicId", admin.getPublicId()));
    }
}
