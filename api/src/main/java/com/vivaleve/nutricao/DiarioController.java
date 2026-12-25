package com.vivaleve.nutricao;

import com.vivaleve.identidade.sessao.SessaoAtual;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// Diário, métricas e progresso do próprio assinante (papel membro).
@RestController
public class DiarioController {
    private final DiarioService diario;
    private final SessaoAtual sessaoAtual;

    public DiarioController(DiarioService diario, SessaoAtual sessaoAtual) {
        this.diario = diario;
        this.sessaoAtual = sessaoAtual;
    }

    @GetMapping("/app/diario")
    public Map<String, Object> dia(@RequestParam(required = false) String data, HttpServletRequest request) {
        return diario.dia(sessaoAtual.usuarioId(request), data);
    }

    @PostMapping("/app/diario/refeicoes")
    public Map<String, Object> registrar(@RequestBody DiarioService.RefeicaoRequest body, HttpServletRequest request) {
        return diario.registrarRefeicao(sessaoAtual.usuarioId(request), body);
    }

    @PutMapping("/app/diario/registros/{id}")
    public Map<String, Object> editar(@PathVariable String id, @RequestBody DiarioService.EdicaoRequest body,
                                      HttpServletRequest request) {
        return diario.editar(sessaoAtual.usuarioId(request), id, body);
    }

    @DeleteMapping("/app/diario/registros/{id}")
    public Map<String, Object> remover(@PathVariable String id, HttpServletRequest request) {
        return diario.remover(sessaoAtual.usuarioId(request), id);
    }

    @PutMapping("/app/diario/metricas")
    public Map<String, Object> metricas(@RequestBody DiarioService.MetricasRequest body, HttpServletRequest request) {
        return diario.salvarMetricas(sessaoAtual.usuarioId(request), body);
    }

    @GetMapping("/app/progresso")
    public Map<String, Object> progresso(HttpServletRequest request) {
        return diario.progresso(sessaoAtual.usuarioId(request));
    }

    @PostMapping("/app/progresso")
    public Map<String, Object> registrarCorpo(@RequestBody DiarioService.CorpoRequest body, HttpServletRequest request) {
        return diario.registrarCorpo(sessaoAtual.usuarioId(request), body);
    }

    @DeleteMapping("/app/progresso/{data}")
    public Map<String, Object> removerCorpo(@PathVariable String data, HttpServletRequest request) {
        return diario.removerCorpo(sessaoAtual.usuarioId(request), data);
    }

    @GetMapping("/app/alimentos")
    public List<Map<String, Object>> buscar(@RequestParam String q) {
        return diario.buscarAlimentos(q);
    }
}
