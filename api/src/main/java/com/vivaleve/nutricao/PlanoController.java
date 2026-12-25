package com.vivaleve.nutricao;

import com.vivaleve.identidade.sessao.SessaoAtual;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// Plano do próprio assinante (cadeia do app: papel membro). Nunca recebe id de usuário do cliente.
@RestController
@RequestMapping("/app/plano")
public class PlanoController {
    private final PlanoService planos;
    private final SessaoAtual sessaoAtual;

    public PlanoController(PlanoService planos, SessaoAtual sessaoAtual) {
        this.planos = planos;
        this.sessaoAtual = sessaoAtual;
    }

    public record TrocaRequest(int semana, int dia, String refeicao, String receita) {}

    // semana ausente = semana corrente.
    @GetMapping
    public Map<String, Object> atual(@RequestParam(required = false) Integer semana, HttpServletRequest request) {
        return planos.planoAtual(sessaoAtual.usuarioId(request), semana);
    }

    @PostMapping("/gerar")
    public Map<String, Object> gerar(HttpServletRequest request) {
        return planos.gerar(sessaoAtual.usuarioId(request));
    }

    @GetMapping("/alternativas")
    public List<Map<String, Object>> alternativas(@RequestParam int semana, @RequestParam int dia,
                                                  @RequestParam String refeicao, HttpServletRequest request) {
        return planos.alternativas(sessaoAtual.usuarioId(request), semana, dia, refeicao);
    }

    @PostMapping("/trocar")
    public Map<String, Object> trocar(@RequestBody TrocaRequest body, HttpServletRequest request) {
        return planos.trocar(sessaoAtual.usuarioId(request), body.semana(), body.dia(), body.refeicao(), body.receita());
    }

    @GetMapping("/compras")
    public Map<String, Object> compras(@RequestParam(required = false) Integer semana, HttpServletRequest request) {
        return planos.listaCompras(sessaoAtual.usuarioId(request), semana);
    }
}
