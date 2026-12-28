package com.vivaleve.quiz;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vivaleve.compartilhado.web.ApiExceptionHandler.RegraNegocioException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class QuizNavegacaoTest {
    private final Instant agora = Instant.parse("2026-12-28T12:00:00Z");
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final QuizService quiz = spy(new QuizService(jdbc, new ObjectMapper(), null, null, null, null,
            Clock.fixed(agora, ZoneOffset.UTC), 7));

    private Map<String, Object> sessao(long id, String estado, long minutos, String etapa) {
        return Map.of("id", id, "estado", estado, "atualizado_em", Timestamp.from(agora.minusSeconds(minutos * 60)),
                "ultima_etapa", etapa);
    }

    @Test
    void abandonoDependeDeInatividadeENaoIncluiConcluidasOuEncerradas() {
        doReturn(new QuizService.Estrutura(1, 1, List.of())).when(quiz).estrutura();
        when(jdbc.queryForList(contains("SELECT s.id"), any(Timestamp.class))).thenReturn(List.of(
                sessao(1, "em_andamento", 30, "email"), sessao(2, "em_andamento", 29, "email"),
                sessao(3, "concluida", 60, "oferta"), sessao(4, "encerrada_sem_consentimento", 60, "consentimento_saude")));
        when(jdbc.queryForList(contains("SUM(n.exibida)"), any(Timestamp.class))).thenReturn(List.of());
        Map<String, Object> r = quiz.navegacao();
        assertEquals(4, r.get("iniciadas"));
        assertEquals(1L, r.get("abandonadas"));
        assertEquals(1L, r.get("ativas"));
        assertEquals(1L, r.get("concluidas"));
        assertEquals(1L, r.get("encerradas"));
        @SuppressWarnings("unchecked")
        var etapas = (List<Map<String, Object>>) r.get("etapas");
        assertEquals(1L, etapas.stream().filter(e -> "email".equals(e.get("etapa"))).findFirst().orElseThrow().get("abandonos"));
        assertFalse(r.toString().contains("ultima_etapa"));
        assertFalse(r.containsKey("sessoes"));
    }

    @Test
    void naoAceitaConteudoArbitrarioComoTipoDeEvento() {
        assertThrows(RegraNegocioException.class, () -> quiz.registrarNavegacao("token", "email", "resposta:alguem@teste.com"));
        assertThrows(RegraNegocioException.class, () -> quiz.registrarNavegacao("token", null, "clique"));
        verifyNoInteractions(jdbc);
    }
}
