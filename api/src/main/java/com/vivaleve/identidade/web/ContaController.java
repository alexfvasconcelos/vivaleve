package com.vivaleve.identidade.web;

import com.vivaleve.compartilhado.seguranca.EnderecoCliente;
import com.vivaleve.identidade.dados.PerfilUsuarioRepository;
import com.vivaleve.identidade.servico.ConsentimentoService;
import com.vivaleve.identidade.servico.ContaService;
import com.vivaleve.identidade.sessao.SessaoAtual;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/app")
public class ContaController {
    private final ContaService contas;
    private final ConsentimentoService consentimentos;
    private final PerfilUsuarioRepository perfis;
    private final SessaoAtual sessaoAtual;

    public ContaController(ContaService contas, ConsentimentoService consentimentos,
                           PerfilUsuarioRepository perfis, SessaoAtual sessaoAtual) {
        this.contas = contas;
        this.consentimentos = consentimentos;
        this.perfis = perfis;
        this.sessaoAtual = sessaoAtual;
    }

    public record AtualizarPerfilRequest(String nome) {}
    public record RegistrarConsentimentoRequest(Long textoId, boolean aceito) {}
    public record VincularConsentimentoRequest(String consentimentoPublicId) {}

    @GetMapping("/contas/me/perfil")
    public Map<String, Object> obterPerfil(HttpServletRequest request) {
        Long usuarioId = sessaoAtual.usuarioId(request);
        var perfil = perfis.findByUsuarioId(usuarioId)
                .orElseThrow(() -> new com.vivaleve.compartilhado.web.ApiExceptionHandler.RegraNegocioException(
                        "PERFIL_AUSENTE", "Perfil nao localizado", HttpStatus.NOT_FOUND));
        return Map.of("publicId", sessaoAtual.publicId(request), "nome", perfil.getNome());
    }

    @PutMapping("/contas/me/perfil")
    public ResponseEntity<Void> atualizarPerfil(@RequestBody AtualizarPerfilRequest body,
                                                HttpServletRequest request) {
        contas.atualizarPerfil(sessaoAtual.usuarioId(request), body.nome(), EnderecoCliente.obter(request));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/consentimentos/versao-atual")
    public Map<String, Object> versaoAtual(@RequestParam String codigo) {
        var texto = consentimentos.versaoAtual(codigo);
        return Map.of("id", texto.getId(), "codigo", texto.getCodigo(), "versao", texto.getVersao(),
                "titulo", texto.getTitulo(), "conteudo", texto.getConteudo(),
                "baseLegal", texto.getBaseLegal(), "obrigatorio", texto.isObrigatorio());
    }

    @PostMapping("/consentimentos")
    public ResponseEntity<Map<String, Object>> registrar(@RequestBody RegistrarConsentimentoRequest body,
                                                         HttpServletRequest request) {
        HttpSession session = request.getSession();
        Long usuarioId = (Long) session.getAttribute(
                com.vivaleve.identidade.servico.SessaoService.ATRIBUTO_USUARIO_ID);
        String anonima = usuarioId == null ? sessaoAtual.idSessaoAnonima(request) : null;
        var evento = consentimentos.registrar(body.textoId(), body.aceito(), usuarioId, anonima,
                EnderecoCliente.obter(request), "app");
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("publicId", evento.getPublicId()));
    }

    @PostMapping("/consentimentos/vincular")
    public ResponseEntity<Void> vincular(@RequestBody VincularConsentimentoRequest body,
                                         HttpServletRequest request) {
        consentimentos.vincularAnonimo(body.consentimentoPublicId(), sessaoAtual.usuarioId(request),
                EnderecoCliente.obter(request));
        return ResponseEntity.noContent().build();
    }
}
