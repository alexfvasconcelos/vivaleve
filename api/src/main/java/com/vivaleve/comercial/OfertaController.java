package com.vivaleve.comercial;

import com.vivaleve.compartilhado.crypto.TokenDigester;
import com.vivaleve.compartilhado.seguranca.EnderecoCliente;
import com.vivaleve.compartilhado.seguranca.TaxaLimiteService;
import com.vivaleve.compartilhado.web.ApiExceptionHandler.RegraNegocioException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Vitrine pública de planos (CHG-010). Preços e valores derivados calculados aqui, nunca no frontend.
@RestController
@RequestMapping("/app/oferta")
public class OfertaController {
    private static final Set<String> EVENTOS = Set.of("oferta_vista", "assinar_clicado");

    private final JdbcTemplate jdbc;
    private final TaxaLimiteService taxaLimite;
    private final TokenDigester digester;

    public OfertaController(JdbcTemplate jdbc, TaxaLimiteService taxaLimite, TokenDigester digester) {
        this.jdbc = jdbc;
        this.taxaLimite = taxaLimite;
        this.digester = digester;
    }

    public record Plano(String codigo, String nome, int meses, int precoCentavos, int precoMensalCentavos,
                        int precoDiaCentavos, boolean destaque) {}

    public record EventoRequest(String tipo) {}

    // Versão mais recente e ativa de cada plano.
    @GetMapping("/planos")
    public List<Plano> planos() {
        return jdbc.query("""
                SELECT p.codigo, p.nome, p.meses, p.preco_centavos, p.destaque FROM plano_comercial p
                WHERE p.ativo AND p.versao = (SELECT MAX(x.versao) FROM plano_comercial x WHERE x.codigo = p.codigo)
                ORDER BY p.ordem
                """, (rs, i) -> {
            int meses = rs.getInt("meses");
            int preco = rs.getInt("preco_centavos");
            return new Plano(rs.getString("codigo"), rs.getString("nome"), meses, preco,
                    Math.round(preco / (float) meses), Math.round(preco / (meses * 30f)), rs.getBoolean("destaque"));
        });
    }

    // Funil anônimo da oferta (CHG-012): só incrementa contadores agregados.
    @PostMapping("/eventos")
    public ResponseEntity<Void> evento(@RequestBody EventoRequest body, HttpServletRequest request) {
        if (body == null || !EVENTOS.contains(body.tipo())) {
            throw new RegraNegocioException("EVENTO_INVALIDO", "Evento invalido", HttpStatus.BAD_REQUEST);
        }
        String chave = "oferta:evento:ip:" + digester.hash(EnderecoCliente.obter(request));
        if (taxaLimite.permitir(chave, 60, Duration.ofMinutes(15))) {
            jdbc.update("INSERT INTO quiz_contador (chave, valor) VALUES (?, 1) "
                    + "ON DUPLICATE KEY UPDATE valor = valor + 1", "oferta:" + body.tipo());
        }
        return ResponseEntity.noContent().build();
    }
}
