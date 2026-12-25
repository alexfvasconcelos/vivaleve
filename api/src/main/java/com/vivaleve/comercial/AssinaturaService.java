package com.vivaleve.comercial;

import com.vivaleve.compartilhado.crypto.AesGcmCipher;
import com.vivaleve.compartilhado.web.ApiExceptionHandler.RegraNegocioException;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Situação, cancelamento e reembolso da assinatura do próprio usuário (CHG-027).
// Até 7 dias após o 1º pagamento: reembolso integral e acesso encerrado na hora (CDC, art. 49).
// Depois: cancelamento sem reembolso, com acesso até o fim do período pago.
@Service
public class AssinaturaService {
    static final int DIAS_ARREPENDIMENTO = 7;
    private static final Logger log = LoggerFactory.getLogger(AssinaturaService.class);
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    private final JdbcTemplate jdbc;
    private final AsaasCliente asaas;
    private final AesGcmCipher cifra;
    private final Clock relogio;

    public AssinaturaService(JdbcTemplate jdbc, AsaasCliente asaas, AesGcmCipher cifra, Clock relogio) {
        this.jdbc = jdbc;
        this.asaas = asaas;
        this.cifra = cifra;
        this.relogio = relogio;
    }

    // Acesso ao conteúdo: assinatura ativa, ou cancelada ainda dentro do período pago.
    public boolean temAcesso(Long usuarioId) {
        Integer n = jdbc.queryForObject("""
                SELECT COUNT(*) FROM assinatura WHERE usuario_id = ?
                  AND (estado = 'ativa' OR (estado = 'cancelada' AND acesso_ate >= ?))
                """, Integer.class, usuarioId, Date.valueOf(hoje()));
        return n != null && n > 0;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> situacao(Long usuarioId) {
        Map<String, Object> a = ultima(usuarioId);
        if (a == null) {
            return Map.of();
        }
        Map<String, Object> s = new LinkedHashMap<>();
        String estado = (String) a.get("estado");
        int meses = ((Number) a.get("meses")).intValue();
        s.put("plano", a.get("plano"));
        s.put("estado", estado);
        s.put("precoCentavos", a.get("preco_centavos"));
        s.put("meses", meses);
        Timestamp ativada = (Timestamp) a.get("ativada_em");
        if (ativada != null) {
            LocalDate inicio = ativada.toInstant().atZone(FUSO).toLocalDate();
            s.put("ativadaEm", inicio.toString());
            s.put("arrependimentoAte", inicio.plusDays(DIAS_ARREPENDIMENTO).toString());
            if ("ativa".equals(estado)) {
                s.put("proximaCobranca", inicio.plusMonths(meses).toString());
            }
        }
        if (a.get("acesso_ate") != null) {
            s.put("acessoAte", a.get("acesso_ate").toString());
        }
        s.put("formaPagamento", a.get("forma"));
        s.put("podeReembolso", podeReembolso(a));
        s.put("podeCancelar", "ativa".equals(estado));
        s.put("temAcesso", temAcesso(usuarioId));
        List<Map<String, Object>> reembolsos = jdbc.queryForList(
                "SELECT estado, valor_centavos, solicitado_em FROM reembolso WHERE assinatura_id = ? ORDER BY id DESC LIMIT 1",
                a.get("id"));
        if (!reembolsos.isEmpty()) {
            Map<String, Object> r = reembolsos.get(0);
            s.put("reembolso", Map.of("estado", r.get("estado"), "valorCentavos", r.get("valor_centavos"),
                    "solicitadoEm", ((Timestamp) r.get("solicitado_em")).toInstant().toString()));
        }
        return s;
    }

    @Transactional
    public Map<String, Object> cancelar(Long usuarioId, String motivo) {
        Map<String, Object> a = ultima(usuarioId);
        if (a == null || !"ativa".equals(a.get("estado"))) {
            throw new RegraNegocioException("NAO_CANCELAVEL", "Não há assinatura ativa para cancelar.", HttpStatus.CONFLICT);
        }
        encerrarRecorrencia(a);
        LocalDate inicio = ((Timestamp) a.get("ativada_em")).toInstant().atZone(FUSO).toLocalDate();
        LocalDate acessoAte = inicio.plusMonths(((Number) a.get("meses")).intValue()).minusDays(1);
        jdbc.update("UPDATE assinatura SET estado = 'cancelada', cancelada_em = ?, acesso_ate = ?, motivo_cancelamento = ?, "
                        + "atualizado_em = ? WHERE id = ?", agora(), Date.valueOf(acessoAte), limitar(motivo), agora(), a.get("id"));
        historico(a, "cancelada", "cancelamento_pelo_assinante");
        return situacao(usuarioId);
    }

    @Transactional
    public Map<String, Object> reembolsar(Long usuarioId, String motivo, String chavePix) {
        Map<String, Object> a = ultima(usuarioId);
        if (a == null || !podeReembolso(a)) {
            throw new RegraNegocioException("FORA_DO_PRAZO",
                    "O reembolso integral só pode ser pedido em até 7 dias após o primeiro pagamento.", HttpStatus.CONFLICT);
        }
        Map<String, Object> pagamento = jdbc.queryForMap("""
                SELECT id, provedor_pagamento_id, valor_centavos, forma FROM pagamento
                WHERE assinatura_id = ? AND estado = 'confirmado' ORDER BY id LIMIT 1
                """, a.get("id"));
        boolean boleto = "BOLETO".equals(pagamento.get("forma"));
        if (boleto && (chavePix == null || chavePix.isBlank() || chavePix.length() > 140)) {
            throw new RegraNegocioException("CHAVE_PIX", "Pagamento por boleto: informe uma chave Pix para a devolução.",
                    HttpStatus.BAD_REQUEST);
        }
        String publicId = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO reembolso (public_id, assinatura_id, pagamento_id, valor_centavos, estado, chave_pix_cifrada, "
                        + "solicitado_em) VALUES (?, ?, ?, ?, 'solicitado', ?, ?)", publicId, a.get("id"), pagamento.get("id"),
                pagamento.get("valor_centavos"), boleto ? cifra.cifrar(chavePix.trim(), "reembolso", publicId) : null, agora());
        // Acesso encerrado na solicitação (decisão registrada); recorrência cancelada no provedor.
        jdbc.update("UPDATE assinatura SET estado = 'reembolsada', cancelada_em = ?, acesso_ate = NULL, motivo_cancelamento = ?, "
                + "atualizado_em = ? WHERE id = ?", agora(), limitar(motivo), agora(), a.get("id"));
        historico(a, "reembolsada", "arrependimento_7_dias");
        encerrarRecorrencia(a);
        if (boleto) {
            // Devolução por Pix feita pela operação (fila do admin).
            jdbc.update("UPDATE reembolso SET estado = 'em_processamento' WHERE public_id = ?", publicId);
        } else {
            try {
                asaas.estornar((String) pagamento.get("provedor_pagamento_id"));
                jdbc.update("UPDATE reembolso SET estado = 'concluido', concluido_em = ? WHERE public_id = ?", agora(), publicId);
            } catch (AsaasCliente.FalhaProvedor ex) {
                log.error("Estorno falhou reembolso={}: {}", publicId, ex.getMessage());
                jdbc.update("UPDATE reembolso SET estado = 'falhou', erro = ? WHERE public_id = ?",
                        limitar(ex.getMessage()), publicId);
            }
        }
        return situacao(usuarioId);
    }

    // ---------- apoio ----------

    private boolean podeReembolso(Map<String, Object> a) {
        if (!"ativa".equals(a.get("estado")) || a.get("ativada_em") == null) {
            return false;
        }
        LocalDate inicio = ((Timestamp) a.get("ativada_em")).toInstant().atZone(FUSO).toLocalDate();
        Integer pedidos = jdbc.queryForObject("SELECT COUNT(*) FROM reembolso WHERE assinatura_id = ?", Integer.class, a.get("id"));
        return !hoje().isAfter(inicio.plusDays(DIAS_ARREPENDIMENTO)) && pedidos != null && pedidos == 0;
    }

    private void encerrarRecorrencia(Map<String, Object> a) {
        try {
            asaas.cancelarAssinatura((String) a.get("provedor_assinatura_id"));
        } catch (AsaasCliente.FalhaProvedor ex) {
            // Registrado para a operação; o cancelamento interno vale mesmo assim.
            log.error("Cancelamento no Asaas falhou assinatura={}: {}", a.get("public_id"), ex.getMessage());
        }
    }

    private Map<String, Object> ultima(Long usuarioId) {
        List<Map<String, Object>> linhas = jdbc.queryForList("""
                SELECT a.id, a.public_id, a.estado, a.meses, a.preco_centavos, a.ativada_em, a.acesso_ate,
                       a.provedor_assinatura_id, p.nome AS plano,
                       (SELECT pg.forma FROM pagamento pg WHERE pg.assinatura_id = a.id ORDER BY pg.id LIMIT 1) AS forma
                FROM assinatura a JOIN plano_comercial p ON p.codigo = a.plano_codigo AND p.versao = a.plano_versao
                WHERE a.usuario_id = ? ORDER BY a.id DESC LIMIT 1
                """, usuarioId);
        return linhas.isEmpty() ? null : linhas.get(0);
    }

    private void historico(Map<String, Object> a, String novo, String motivo) {
        jdbc.update("INSERT INTO historico_assinatura (assinatura_id, estado_anterior, estado_novo, motivo, ocorrido_em) "
                + "VALUES (?, ?, ?, ?, ?)", a.get("id"), a.get("estado"), novo, motivo, agora());
    }

    private static String limitar(String texto) {
        if (texto == null) return null;
        String t = texto.trim();
        return t.length() > 300 ? t.substring(0, 300) : t;
    }

    private Timestamp agora() {
        return Timestamp.from(relogio.instant());
    }

    private LocalDate hoje() {
        return LocalDate.now(relogio.withZone(FUSO));
    }
}
