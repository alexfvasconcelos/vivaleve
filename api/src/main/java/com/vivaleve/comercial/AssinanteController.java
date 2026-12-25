package com.vivaleve.comercial;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vivaleve.compartilhado.crypto.AesGcmCipher;
import com.vivaleve.identidade.sessao.SessaoAtual;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

// Resumo da área do assinante. O dono é sempre o usuário da sessão (nunca um id enviado pelo cliente).
@RestController
public class AssinanteController {
    private static final List<String> PREFERENCIAS =
            List.of("objetivos", "refeicoes_dia", "tipo_alimentacao", "restricoes", "tempo_cozinhar");

    private final JdbcTemplate jdbc;
    private final SessaoAtual sessaoAtual;
    private final AesGcmCipher cifra;
    private final ObjectMapper json;
    private final AssinaturaService assinaturas;

    public AssinanteController(JdbcTemplate jdbc, SessaoAtual sessaoAtual, AesGcmCipher cifra, ObjectMapper json,
                               AssinaturaService assinaturas) {
        this.jdbc = jdbc;
        this.sessaoAtual = sessaoAtual;
        this.cifra = cifra;
        this.json = json;
        this.assinaturas = assinaturas;
    }

    public record CancelamentoRequest(String motivo, String chavePix) {}

    @GetMapping("/app/assinatura")
    public Map<String, Object> assinatura(HttpServletRequest request) {
        return assinaturas.situacao(sessaoAtual.usuarioId(request));
    }

    @PostMapping("/app/assinatura/cancelar")
    public Map<String, Object> cancelar(@RequestBody(required = false) CancelamentoRequest body, HttpServletRequest request) {
        return assinaturas.cancelar(sessaoAtual.usuarioId(request), body == null ? null : body.motivo());
    }

    @PostMapping("/app/assinatura/reembolso")
    public Map<String, Object> reembolso(@RequestBody(required = false) CancelamentoRequest body, HttpServletRequest request) {
        return assinaturas.reembolsar(sessaoAtual.usuarioId(request), body == null ? null : body.motivo(),
                body == null ? null : body.chavePix());
    }

    @GetMapping("/app/me/resumo")
    public Map<String, Object> resumo(HttpServletRequest request) {
        Long usuarioId = sessaoAtual.usuarioId(request);
        Map<String, Object> saida = new LinkedHashMap<>();
        List<String> nomes = jdbc.queryForList("SELECT nome FROM perfil_usuario WHERE usuario_id = ?", String.class,
                usuarioId);
        saida.put("nome", nomes.isEmpty() ? null : nomes.get(0));
        Map<String, Object> situacao = assinaturas.situacao(usuarioId);
        if (!situacao.isEmpty()) {
            saida.put("assinatura", situacao);
        }
        Map<String, Object> perfil = perfil(usuarioId);
        if (perfil != null) {
            saida.put("perfil", perfil);
        }
        return saida;
    }

    // Só o que a pessoa respondeu + IMC (cálculo direto). Metas de calorias e água dependem de validação clínica.
    private Map<String, Object> perfil(Long usuarioId) {
        List<Map<String, Object>> linhas = jdbc.queryForList(
                "SELECT quiz_versao_id, respostas_cifradas FROM perfil_nutricional WHERE usuario_id = ?", usuarioId);
        if (linhas.isEmpty()) {
            return null;
        }
        long versao = ((Number) linhas.get(0).get("quiz_versao_id")).longValue();
        JsonNode r;
        try {
            r = json.readTree(cifra.decifrar((byte[]) linhas.get(0).get("respostas_cifradas"), "perfil_nutricional",
                    "usuario:" + usuarioId));
        } catch (Exception ex) {
            return null;
        }
        Map<String, Object> p = new LinkedHashMap<>();
        if (r.hasNonNull("altura")) {
            p.put("alturaCm", r.get("altura").decimalValue());
        }
        if (r.hasNonNull("peso_atual")) {
            p.put("pesoKg", r.get("peso_atual").decimalValue());
        }
        if (r.hasNonNull("peso_desejado")) {
            p.put("metaKg", r.get("peso_desejado").decimalValue());
        }
        if (r.hasNonNull("altura") && r.hasNonNull("peso_atual")) {
            BigDecimal m = r.get("altura").decimalValue().divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP);
            p.put("imc", r.get("peso_atual").decimalValue().divide(m.multiply(m), 1, RoundingMode.HALF_UP));
        }
        Map<String, List<String>> preferencias = new LinkedHashMap<>();
        for (String codigo : PREFERENCIAS) {
            if (r.hasNonNull(codigo)) {
                preferencias.put(codigo, rotulos(versao, codigo, r.get(codigo)));
            }
        }
        p.put("preferencias", preferencias);
        return p;
    }

    // Converte os códigos das opções nos textos exibidos no quiz.
    private List<String> rotulos(long versao, String pergunta, JsonNode valor) {
        List<String> codigos = new ArrayList<>();
        if (valor.isArray()) {
            valor.forEach(v -> codigos.add(v.asText()));
        } else {
            codigos.add(valor.asText());
        }
        List<String> textos = new ArrayList<>();
        for (String c : codigos) {
            List<String> t = jdbc.queryForList(
                    "SELECT o.texto FROM quiz_opcao o JOIN quiz_pergunta q ON q.id = o.quiz_pergunta_id "
                            + "WHERE q.quiz_versao_id = ? AND q.codigo = ? AND o.codigo = ?",
                    String.class, versao, pergunta, c);
            textos.add(t.isEmpty() ? c : t.get(0));
        }
        return textos;
    }
}
