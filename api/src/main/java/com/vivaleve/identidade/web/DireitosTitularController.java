package com.vivaleve.identidade.web;

import com.vivaleve.compartilhado.seguranca.EnderecoCliente;
import com.vivaleve.identidade.servico.DireitosTitularService;
import com.vivaleve.identidade.sessao.SessaoAtual;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

// Direitos do titular (LGPD, CHG-045): baixar os próprios dados e excluir a conta.
@RestController
public class DireitosTitularController {
    private final DireitosTitularService direitos;
    private final SessaoAtual sessaoAtual;

    public DireitosTitularController(DireitosTitularService direitos, SessaoAtual sessaoAtual) {
        this.direitos = direitos;
        this.sessaoAtual = sessaoAtual;
    }

    public record ExclusaoRequest(String senha) {}

    @GetMapping("/app/me/dados")
    public ResponseEntity<Map<String, Object>> exportar(HttpServletRequest request) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"meus-dados-vivaleve.json\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(direitos.exportar(sessaoAtual.usuarioId(request), EnderecoCliente.obter(request)));
    }

    @PostMapping("/app/me/excluir-conta")
    public ResponseEntity<Void> excluir(@RequestBody(required = false) ExclusaoRequest body, HttpServletRequest request) {
        direitos.excluir(sessaoAtual.usuarioId(request), body == null ? null : body.senha(), EnderecoCliente.obter(request));
        HttpSession sessao = request.getSession(false);
        if (sessao != null) {
            sessao.invalidate();
        }
        SecurityContextHolder.clearContext();
        return ResponseEntity.noContent().build();
    }
}
