package com.vivaleve.comercial;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

// Adaptador do Asaas (camada de infraestrutura). O domínio não conhece classes nem status do Asaas
// além do texto guardado em status_provedor.
@Component
public class AsaasCliente {
    private static final Logger log = LoggerFactory.getLogger(AsaasCliente.class);

    private final RestClient http;
    private final boolean configurado;
    private final boolean simulado;

    public AsaasCliente(@Value("${vivaleve.asaas.url:https://api-sandbox.asaas.com/v3}") String url,
                        @Value("${vivaleve.asaas.chave:}") String chave,
                        @Value("${vivaleve.asaas.simulado:false}") boolean simulado, Environment ambiente) {
        // Simulado: nenhuma chamada sai para o Asaas; só desenvolvimento (CHG-015).
        if (simulado && ambiente.acceptsProfiles(Profiles.of("prod", "hml"))) {
            throw new IllegalStateException("Pagamento simulado e proibido em prod/hml");
        }
        if (simulado) {
            log.warn("PAGAMENTO SIMULADO ATIVO (vivaleve.asaas.simulado=true). Nenhuma cobranca real. Somente desenvolvimento.");
        }
        this.simulado = simulado;
        var fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(5_000);
        fabrica.setReadTimeout(15_000);
        this.configurado = simulado || (chave != null && !chave.isBlank());
        this.http = RestClient.builder()
                .baseUrl(url)
                .requestFactory(fabrica)
                .defaultHeader("access_token", chave == null ? "" : chave)
                .defaultHeader(HttpHeaders.USER_AGENT, "Vivaleve/0.1")
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    public record Cobranca(String id, String status, String linkFatura, LocalDate vencimento, String forma,
                           BigDecimal valor) {}

    public static class FalhaProvedor extends RuntimeException {
        public FalhaProvedor(String mensagem) {
            super(mensagem);
        }
    }

    public boolean configurado() {
        return configurado;
    }

    public boolean simulado() {
        return simulado;
    }

    public String criarCliente(String nome, String cpf, String email, String referencia) {
        if (simulado) {
            return "sim_cus_" + UUID.randomUUID();
        }
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("name", nome);
        corpo.put("cpfCnpj", cpf);
        corpo.put("email", email);
        corpo.put("externalReference", referencia);
        corpo.put("notificationDisabled", true);
        return post("/customers", corpo).path("id").asText();
    }

    // billingType UNDEFINED: a pessoa escolhe Pix, boleto ou cartão na página de pagamento do Asaas;
    // o Vivaleve nunca recebe dados de cartão.
    public String criarAssinatura(String clienteId, BigDecimal valor, String ciclo, LocalDate vencimento,
                                  String descricao, String referencia) {
        if (simulado) {
            return "sim_sub_" + UUID.randomUUID();
        }
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("customer", clienteId);
        corpo.put("billingType", "UNDEFINED");
        corpo.put("value", valor);
        corpo.put("nextDueDate", vencimento.toString());
        corpo.put("cycle", ciclo);
        corpo.put("description", descricao);
        corpo.put("externalReference", referencia);
        return post("/subscriptions", corpo).path("id").asText();
    }

    public Cobranca primeiraCobranca(String assinaturaId) {
        if (simulado) {
            return new Cobranca("sim_pay_" + UUID.randomUUID(), "PENDING", null, LocalDate.now(), "UNDEFINED",
                    BigDecimal.ZERO);
        }
        JsonNode lista = get("/subscriptions/" + assinaturaId + "/payments").path("data");
        if (!lista.isArray() || lista.isEmpty()) {
            throw new FalhaProvedor("Assinatura sem cobranca gerada");
        }
        return cobranca(lista.get(lista.size() - 1));
    }

    public Cobranca consultarCobranca(String cobrancaId) {
        if (simulado) {
            // Sem estado no provedor fictício: a confirmação vem de CheckoutService.simularConfirmacao.
            return new Cobranca(cobrancaId, "PENDING", null, null, "UNDEFINED", BigDecimal.ZERO);
        }
        return cobranca(get("/payments/" + cobrancaId));
    }

    // Encerra a recorrência no Asaas (sem novas cobranças).
    public void cancelarAssinatura(String assinaturaId) {
        if (simulado || assinaturaId == null) {
            return;
        }
        exigirConfigurado();
        try {
            http.delete().uri("/subscriptions/" + assinaturaId).retrieve().toBodilessEntity();
        } catch (RestClientResponseException ex) {
            throw new FalhaProvedor(descrever(ex));
        } catch (RuntimeException ex) {
            throw new FalhaProvedor("Asaas indisponivel");
        }
    }

    // Estorno integral da cobrança (Pix e cartão). Boleto é devolvido por Pix fora do Asaas.
    public void estornar(String cobrancaId) {
        if (simulado) {
            return;
        }
        post("/payments/" + cobrancaId + "/refund", Map.of());
    }

    private Cobranca cobranca(JsonNode c) {
        String vencimento = c.path("dueDate").asText(null);
        return new Cobranca(c.path("id").asText(), c.path("status").asText(), c.path("invoiceUrl").asText(null),
                vencimento == null ? null : LocalDate.parse(vencimento), c.path("billingType").asText(null),
                c.path("value").decimalValue());
    }

    private JsonNode post(String caminho, Object corpo) {
        exigirConfigurado();
        try {
            return http.post().uri(caminho).contentType(MediaType.APPLICATION_JSON).body(corpo)
                    .retrieve().body(JsonNode.class);
        } catch (RestClientResponseException ex) {
            throw new FalhaProvedor(descrever(ex));
        } catch (RuntimeException ex) {
            throw new FalhaProvedor("Asaas indisponivel");
        }
    }

    private JsonNode get(String caminho) {
        exigirConfigurado();
        try {
            return http.get().uri(caminho).retrieve().body(JsonNode.class);
        } catch (RestClientResponseException ex) {
            throw new FalhaProvedor(descrever(ex));
        } catch (RuntimeException ex) {
            throw new FalhaProvedor("Asaas indisponivel");
        }
    }

    private void exigirConfigurado() {
        if (!configurado) {
            throw new FalhaProvedor("Asaas nao configurado");
        }
    }

    // Só o código de erro do Asaas, sem ecoar dados enviados (CPF, e-mail).
    private static String descrever(RestClientResponseException ex) {
        String corpo = ex.getResponseBodyAsString();
        var m = java.util.regex.Pattern.compile("\"code\"\\s*:\\s*\"([^\"]+)\"").matcher(corpo);
        return "HTTP " + ex.getStatusCode().value() + (m.find() ? " " + m.group(1) : "");
    }
}
