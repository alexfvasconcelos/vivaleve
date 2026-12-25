package com.vivaleve.nutricao;

import com.fasterxml.jackson.databind.JsonNode;
import com.vivaleve.compartilhado.seguranca.EnderecoCliente;
import com.vivaleve.identidade.sessao.SessaoAtual;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

// Perfil do próprio assinante.
@RestController
public class PerfilController {
    private final PerfilService perfis;
    private final SessaoAtual sessaoAtual;

    public PerfilController(PerfilService perfis, SessaoAtual sessaoAtual) {
        this.perfis = perfis;
        this.sessaoAtual = sessaoAtual;
    }

    public record AlteracaoRequest(String nome, Map<String, JsonNode> valores) {}

    @GetMapping("/app/me/perfil")
    public Map<String, Object> obter(HttpServletRequest request) {
        return perfis.obter(sessaoAtual.usuarioId(request));
    }

    @PutMapping("/app/me/perfil")
    public Map<String, Object> alterar(@RequestBody AlteracaoRequest body, HttpServletRequest request) {
        return perfis.alterar(sessaoAtual.usuarioId(request), body == null ? null : body.nome(),
                body == null ? null : body.valores(), EnderecoCliente.obter(request));
    }
}
