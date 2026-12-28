package com.vivaleve.identidade.web;

import com.vivaleve.compartilhado.auditoria.AuditoriaEventoRepository;
import com.vivaleve.compartilhado.outbox.OutboxMensagemRepository;
import com.vivaleve.compartilhado.seguranca.EnderecoCliente;
import com.vivaleve.identidade.servico.ConviteService;
import com.vivaleve.identidade.servico.ConsentimentoService;
import com.vivaleve.identidade.servico.ContaService;
import com.vivaleve.identidade.servico.EquipePainelService;
import com.vivaleve.identidade.servico.TotpService;
import com.vivaleve.identidade.sessao.SessaoAtual;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/painel")
public class PainelController {
    private final ContaService contas;
    private final ConviteService convites;
    private final TotpService totp;
    private final ConsentimentoService consentimentos;
    private final SessaoAtual sessaoAtual;
    private final AuditoriaEventoRepository auditoria;
    private final OutboxMensagemRepository outbox;
    private final EquipePainelService equipe;

    public PainelController(ContaService contas, ConviteService convites, TotpService totp,
                            ConsentimentoService consentimentos, SessaoAtual sessaoAtual,
                            AuditoriaEventoRepository auditoria, OutboxMensagemRepository outbox,
                            EquipePainelService equipe) {
        this.equipe = equipe;
        this.contas = contas;
        this.convites = convites;
        this.totp = totp;
        this.consentimentos = consentimentos;
        this.sessaoAtual = sessaoAtual;
        this.auditoria = auditoria;
        this.outbox = outbox;
    }

    public record CriarContaRequest(String email, String nome) {}
    public record ConvidarRequest(String email, String papel) {}
    public record AceitarConviteRequest(String token, String nome, String senha) {}
    public record CodigoRequest(String codigo) {}
    public record TextoConsentimentoRequest(String codigo, int versao, String titulo, String conteudo,
                                            String baseLegal, boolean obrigatorio) {}

    @PostMapping("/contas")
    public ResponseEntity<Map<String, Object>> criarConta(@RequestBody CriarContaRequest body,
                                                          HttpServletRequest request) {
        sessaoAtual.exigirAdmin(request);
        var criada = contas.criarContaInterna(body.email(), body.nome(), "membro",
                sessaoAtual.usuarioId(request), EnderecoCliente.obter(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "publicId", criada.publicId(), "tokenAtivacao", criada.tokenAtivacao() == null ? "" : criada.tokenAtivacao()));
    }

    @PostMapping("/convites")
    public ResponseEntity<ConviteService.ConviteCriado> convidar(@RequestBody ConvidarRequest body,
                                                                  HttpServletRequest request) {
        sessaoAtual.exigirAdmin(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(convites.convidar(body.email(), body.papel(),
                sessaoAtual.usuarioId(request), EnderecoCliente.obter(request)));
    }

    @PostMapping("/convites/aceitar")
    public ResponseEntity<Map<String, Object>> aceitarConvite(@RequestBody AceitarConviteRequest body,
                                                              HttpServletRequest request) {
        var usuario = convites.aceitar(body.token(), body.nome(), body.senha(), EnderecoCliente.obter(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("publicId", usuario.getPublicId()));
    }

    @PostMapping("/2fa/configurar/iniciar")
    public TotpService.ConfiguracaoIniciada iniciar2fa(HttpServletRequest request) {
        Long usuarioId = sessaoAtual.usuarioId(request);
        String email = (String) request.getSession().getAttribute("vivaleve.email");
        return totp.iniciarConfiguracao(usuarioId, email == null ? "equipe@vivaleve" : email,
                EnderecoCliente.obter(request));
    }

    @PostMapping("/2fa/configurar/confirmar")
    public TotpService.ConfiguracaoConfirmada confirmar2fa(@RequestBody CodigoRequest body,
                                                           HttpServletRequest request, HttpSession session) {
        return totp.confirmarConfiguracao(sessaoAtual.usuarioId(request), body.codigo(),
                request, session, EnderecoCliente.obter(request));
    }

    @PostMapping("/2fa/validar")
    public ResponseEntity<Void> validar2fa(@RequestBody CodigoRequest body,
                                           HttpServletRequest request, HttpSession session) {
        totp.validarCodigo(sessaoAtual.usuarioId(request), body.codigo(),
                request, session, EnderecoCliente.obter(request));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/2fa/validar-recuperacao")
    public ResponseEntity<Void> validarRecuperacao(@RequestBody CodigoRequest body,
                                                   HttpServletRequest request, HttpSession session) {
        totp.validarCodigoRecuperacao(sessaoAtual.usuarioId(request), body.codigo(),
                request, session, EnderecoCliente.obter(request));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/2fa/revogar")
    public ResponseEntity<Void> revogar2fa(HttpServletRequest request) {
        Long usuarioId = sessaoAtual.usuarioId(request);
        totp.revogar(usuarioId, usuarioId, EnderecoCliente.obter(request));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/admin/consentimentos/textos")
    public ResponseEntity<Map<String, Object>> registrarTexto(
            @RequestBody TextoConsentimentoRequest body, HttpServletRequest request) {
        sessaoAtual.exigirAdmin(request);
        var texto = consentimentos.registrarTexto(body.codigo(), body.versao(), body.titulo(),
                body.conteudo(), body.baseLegal(), body.obrigatorio(),
                sessaoAtual.usuarioId(request), EnderecoCliente.obter(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", texto.getId()));
    }

    @GetMapping("/admin/equipe")
    public Map<String, Object> listarEquipe(HttpServletRequest request) {
        sessaoAtual.exigirAdmin(request);
        return equipe.listar();
    }

    @PostMapping("/admin/convites/{publicId}/revogar")
    public ResponseEntity<Void> revogarConvite(@PathVariable String publicId, HttpServletRequest request) {
        sessaoAtual.exigirAdmin(request);
        equipe.revogarConvite(publicId, sessaoAtual.usuarioId(request), EnderecoCliente.obter(request));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/admin/auditoria")
    public Object listarAuditoria(HttpServletRequest request) {
        sessaoAtual.exigirAdmin(request);
        return auditoria.findAll(PageRequest.of(0, 50,
                org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "ocorridoEm")))
                .getContent();
    }

    @GetMapping("/admin/outbox")
    public Object listarOutbox(HttpServletRequest request) {
        sessaoAtual.exigirAdmin(request);
        return outbox.findAll(PageRequest.of(0, 50,
                org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "criadoEm")))
                .getContent();
    }
}
