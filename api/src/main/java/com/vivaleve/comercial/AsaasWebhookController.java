package com.vivaleve.comercial;

import com.fasterxml.jackson.databind.JsonNode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

// Webhook do Asaas: autenticado pelo token configurado, evento gravado antes de processar,
// repetição ignorada. Fora de CORS/CSRF (chamada servidor a servidor).
@RestController
public class AsaasWebhookController {
    private static final Logger log = LoggerFactory.getLogger(AsaasWebhookController.class);

    private final CheckoutService checkout;
    private final JdbcTemplate jdbc;
    private final Clock relogio;
    private final byte[] tokenEsperado;

    public AsaasWebhookController(CheckoutService checkout, JdbcTemplate jdbc, Clock relogio,
                                  @Value("${vivaleve.asaas.webhook-token:}") String token) {
        this.checkout = checkout;
        this.jdbc = jdbc;
        this.relogio = relogio;
        this.tokenEsperado = token == null ? new byte[0] : token.getBytes(StandardCharsets.UTF_8);
    }

    @PostMapping("/webhooks/asaas")
    public ResponseEntity<Void> receber(@RequestHeader(value = "asaas-access-token", required = false) String token,
                                        @RequestBody(required = false) JsonNode corpo) {
        // Sem token configurado, nenhum webhook é aceito.
        if (tokenEsperado.length == 0 || token == null
                || !MessageDigest.isEqual(tokenEsperado, token.getBytes(StandardCharsets.UTF_8))) {
            return ResponseEntity.status(401).build();
        }
        if (corpo == null) {
            return ResponseEntity.badRequest().build();
        }
        String eventoId = corpo.path("id").asText(null);
        String tipo = corpo.path("event").asText("desconhecido");
        String cobranca = corpo.path("payment").path("id").asText(null);
        String status = corpo.path("payment").path("status").asText(null);
        try {
            jdbc.update("INSERT INTO pagamento_evento (origem, provedor_evento_id, tipo, provedor_pagamento_id, "
                    + "status_provedor, recebido_em) VALUES ('webhook', ?, ?, ?, ?, ?)",
                    eventoId, tipo, cobranca, status, Timestamp.from(relogio.instant()));
        } catch (DuplicateKeyException ex) {
            return ResponseEntity.ok().build();
        }
        try {
            if (cobranca != null) {
                checkout.aplicar(cobranca, status, "webhook", eventoId);
            }
            jdbc.update("UPDATE pagamento_evento SET processado_em = ? WHERE provedor_evento_id <=> ?",
                    Timestamp.from(relogio.instant()), eventoId);
        } catch (RuntimeException ex) {
            // Registrado para reprocessamento; responde 200 para o Asaas não repetir indefinidamente.
            log.error("Falha ao processar webhook evento={} tipo={}: {}", eventoId, tipo, ex.getClass().getSimpleName());
            jdbc.update("UPDATE pagamento_evento SET erro = ? WHERE provedor_evento_id <=> ?",
                    ex.getClass().getSimpleName(), eventoId);
        }
        return ResponseEntity.ok().build();
    }
}
