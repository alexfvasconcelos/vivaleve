package com.vivaleve.nutricao;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AcompanhamentoTest {
    static final LocalDate HOJE = LocalDate.of(2027, 1, 21);

    static Acompanhamento.Medida m(int diasAtras, Double peso, Double cintura) {
        return new Acompanhamento.Medida(HOJE.minusDays(diasAtras), peso, cintura);
    }

    @Test
    void obesidadeUsaPesoAjustadoNaProteina() {
        // 1,70 m e 120 kg (IMC 41,5): peso ajustado = 72,25 + 0,25 × 47,75 = 84,2 kg
        var m = MotorMetas.calcular(new MotorMetas.Perfil("feminino", 40, 170, 120, 80, "sedentario"));
        assertEquals(84.2, m.pesoReferenciaKg(), 0.1);
        assertEquals(135, m.proteinaG());       // 1,6 × 84,2 (pelo peso total seriam 192 g)
        assertTrue(m.observacoes().stream().anyMatch(o -> o.contains("peso ajustado")));
    }

    @Test
    void imcAte30UsaPesoReal() {
        var m = MotorMetas.calcular(new MotorMetas.Perfil("masculino", 30, 178, 74, 74, "moderado", "ganhar_massa", true));
        assertEquals(74, m.pesoReferenciaKg(), 0.01);
        assertEquals(148, m.proteinaG());
    }

    @Test
    void quemTreinaTemPeloMenosTresGramasDeCarboidratoPorKg() {
        var m = MotorMetas.calcular(new MotorMetas.Perfil("masculino", 30, 178, 74, 74, "moderado", "ganhar_massa", true));
        assertTrue(m.carboidratoG() >= 3 * 74);
    }

    @Test
    void ajusteDoAcompanhamentoEntraNaMeta() {
        var base = MotorMetas.calcular(new MotorMetas.Perfil("feminino", 38, 168, 78.5, 70, "leve", "perder_peso", false));
        var ajustada = MotorMetas.calcular(new MotorMetas.Perfil("feminino", 38, 168, 78.5, 70, "leve", "perder_peso", false, -150));
        assertEquals(base.kcal() - 150, ajustada.kcal());
    }

    @Test
    void perdaRapidaAumentaCalorias() {
        // 80 → 76,5 kg em 20 dias ≈ 1,5% por semana
        var r = Acompanhamento.avaliar("perda", List.of(m(20, 80.0, null), m(0, 76.5, null)), HOJE);
        assertEquals(150, r.ajusteKcal());
        assertFalse(r.alertas().isEmpty());
    }

    @Test
    void pesoParadoNaPerdaReduzCalorias() {
        var r = Acompanhamento.avaliar("perda", List.of(m(20, 80.0, null), m(10, 80.2, null), m(0, 80.0, null)), HOJE);
        assertEquals(-150, r.ajusteKcal());
    }

    @Test
    void perdaNoRitmoNaoMexe() {
        // 80 → 78,8 kg em 20 dias ≈ 0,5% por semana
        var r = Acompanhamento.avaliar("perda", List.of(m(20, 80.0, null), m(0, 78.8, null)), HOJE);
        assertEquals(0, r.ajusteKcal());
    }

    @Test
    void recomposicaoComCinturaCaindoEstaNoRumo() {
        var r = Acompanhamento.avaliar("recomposicao", List.of(m(20, 74.0, 86.0), m(0, 74.2, 84.5)), HOJE);
        assertEquals(0, r.ajusteKcal());
        assertTrue(r.alertas().get(0).contains("no rumo"));
    }

    @Test
    void recomposicaoComPesoECinturaSubindoReduz() {
        var r = Acompanhamento.avaliar("recomposicao", List.of(m(20, 74.0, 84.0), m(0, 75.0, 85.5)), HOJE);
        assertEquals(-100, r.ajusteKcal());
    }

    @Test
    void ganhoLentoAumentaCalorias() {
        var r = Acompanhamento.avaliar("ganho", List.of(m(20, 60.0, null), m(0, 60.0, null)), HOJE);
        assertEquals(150, r.ajusteKcal());
    }

    @Test
    void poucasMedicoesNaoGeramAjuste() {
        assertEquals(0, Acompanhamento.avaliar("perda", List.of(m(5, 80.0, null), m(0, 70.0, null)), HOJE).ajusteKcal());
        assertEquals(0, Acompanhamento.avaliar("perda", List.of(m(0, 80.0, null)), HOJE).ajusteKcal());
    }

    @Test
    void ritmoAguardaDuasSemanasDeRegistros() {
        // como na tela: 18/12 a 25/12 = 7 dias
        var r = Acompanhamento.ritmo("perda", List.of(m(7, 91.8, null), m(0, 91.2, null)), HOJE);
        assertEquals("aguardando", r.situacao());
        assertTrue(r.mensagem().startsWith("Faltam 7 dias"));
    }

    @Test
    void ritmoDentroDoEsperadoEForaDoEsperado() {
        var ok = Acompanhamento.ritmo("perda", List.of(m(14, 92.0, null), m(0, 91.2, null)), HOJE);
        assertEquals("ok", ok.situacao());
        assertTrue(ok.mensagem().contains("-0,4 kg por semana"));
        var parado = Acompanhamento.ritmo("perda", List.of(m(14, 92.0, null), m(0, 92.1, null)), HOJE);
        assertEquals("atencao", parado.situacao());
        assertTrue(parado.mensagem().contains("-150 kcal"));
    }

    @Test
    void almocoEJantarRecebemProteinaMinima() {
        var metas = MotorMetas.calcular(new MotorMetas.Perfil("masculino", 30, 178, 74, 74, "moderado", "ganhar_massa", true));
        assertEquals(22.2, GeradorPlano.proteinaMinima("principal", metas), 0.1);
        assertEquals(15, GeradorPlano.proteinaMinima("cafe", metas));
    }
}
