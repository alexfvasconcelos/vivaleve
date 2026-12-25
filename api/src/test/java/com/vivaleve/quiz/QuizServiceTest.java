package com.vivaleve.quiz;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vivaleve.compartilhado.web.ApiExceptionHandler.RegraNegocioException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class QuizServiceTest {
    private final ObjectMapper json = new ObjectMapper();
    // 25/12/2026 12:00 UTC = 09:00 em America/Sao_Paulo
    private final QuizService quiz = new QuizService(null, json, null, null, null, null,
            Clock.fixed(Instant.parse("2026-12-25T12:00:00Z"), ZoneOffset.UTC), 7);

    private QuizService.Pergunta pergunta(String codigo, String tipo, boolean obrigatoria, BigDecimal min,
                                          BigDecimal max, List<QuizService.Opcao> opcoes) {
        return new QuizService.Pergunta(1, codigo, "b", "t", null, tipo, obrigatoria, false, min, max,
                null, null, null, null, opcoes);
    }

    private JsonNode ler(String valor) throws Exception {
        return json.readTree(valor);
    }

    private final List<QuizService.Opcao> opcoes = List.of(
            new QuizService.Opcao("a", "A", false), new QuizService.Opcao("b", "B", false),
            new QuizService.Opcao("nenhuma", "Nenhuma", true));

    @Test
    void idadeMinimaContaAniversarioNoFusoDeSaoPaulo() {
        assertEquals(18, quiz.idade(LocalDate.of(2008, 12, 25)));
        assertEquals(17, quiz.idade(LocalDate.of(2008, 12, 26)));
    }

    @Test
    void unicaAceitaSomenteOpcaoExistente() throws Exception {
        var p = pergunta("x", "unica", true, null, null, opcoes);
        assertEquals("a", quiz.validar(p, ler("\"a\"")).asText());
        assertThrows(RegraNegocioException.class, () -> quiz.validar(p, ler("\"z\"")));
        assertThrows(RegraNegocioException.class, () -> quiz.validar(p, ler("1")));
    }

    @Test
    void multiplaRejeitaOpcaoExclusivaCombinadaEDuplicada() throws Exception {
        var p = pergunta("x", "multipla", true, null, null, opcoes);
        assertEquals(2, quiz.validar(p, ler("[\"a\",\"b\"]")).size());
        assertEquals(1, quiz.validar(p, ler("[\"nenhuma\"]")).size());
        assertThrows(RegraNegocioException.class, () -> quiz.validar(p, ler("[\"a\",\"nenhuma\"]")));
        assertThrows(RegraNegocioException.class, () -> quiz.validar(p, ler("[\"a\",\"a\"]")));
        assertThrows(RegraNegocioException.class, () -> quiz.validar(p, ler("[]")));
    }

    @Test
    void numeroRespeitaFaixa() throws Exception {
        var p = pergunta("altura", "numero", true, new BigDecimal("120"), new BigDecimal("230"), List.of());
        assertEquals(new BigDecimal("172.5"), quiz.validar(p, ler("172.5")).decimalValue());
        assertThrows(RegraNegocioException.class, () -> quiz.validar(p, ler("119")));
        assertThrows(RegraNegocioException.class, () -> quiz.validar(p, ler("\"172\"")));
    }

    @Test
    void escalaExigeInteiroNaFaixa() throws Exception {
        var p = pergunta("e", "escala", true, BigDecimal.ONE, new BigDecimal("5"), List.of());
        assertEquals(3, quiz.validar(p, ler("3")).intValue());
        assertThrows(RegraNegocioException.class, () -> quiz.validar(p, ler("6")));
        assertThrows(RegraNegocioException.class, () -> quiz.validar(p, ler("2.5")));
    }

    @Test
    void datasDeNascimentoEEvento() throws Exception {
        var nasc = pergunta("data_nascimento", "data", true, null, null, List.of());
        assertEquals("1990-05-10", quiz.validar(nasc, ler("\"1990-05-10\"")).asText());
        assertThrows(RegraNegocioException.class, () -> quiz.validar(nasc, ler("\"2027-01-01\"")));
        assertThrows(RegraNegocioException.class, () -> quiz.validar(nasc, ler("\"10/05/1990\"")));
        var evento = pergunta("data_evento", "data", false, null, null, List.of());
        assertTrue(quiz.validar(evento, ler("null")).isNull());
        assertThrows(RegraNegocioException.class, () -> quiz.validar(evento, ler("\"2020-01-01\"")));
    }
}
