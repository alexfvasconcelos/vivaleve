package com.vivaleve.nutricao;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MotorPlanoTest {
    @Test
    void metasDeMulherComPerdaDePeso() {
        // 38 anos, 1,68 m, 78,5 kg, atividade leve, meta 70 kg
        var m = MotorMetas.calcular(new MotorMetas.Perfil("feminino", 38, 168, 78.5, 70, "leve"));
        assertEquals(1484, m.tmb());            // 785 + 1050 - 190 - 161
        assertEquals(2041, m.gastoDiario());    // 1484 × 1,375
        assertEquals("perda", m.estrategia());
        assertEquals(1630, m.kcal());           // déficit de 20% (limitado também a 1% do peso/semana)
        assertEquals(126, m.proteinaG());       // 1,6 g/kg
        assertTrue(m.carboidratoG() >= 130);
        assertTrue(m.viavel());
    }

    @Test
    void pisoCaloricoENuncaAbaixoDaTmb() {
        var m = MotorMetas.calcular(new MotorMetas.Perfil("feminino", 60, 150, 50, 40, "sedentario"));
        assertTrue(m.kcal() >= 1200);
        assertTrue(m.kcal() >= m.tmb());
    }

    @Test
    void imcBaixoNaoRecebeDeficit() {
        var m = MotorMetas.calcular(new MotorMetas.Perfil("feminino", 25, 170, 52, 48, "leve"));
        assertEquals("manutencao", m.estrategia());
        assertFalse(m.observacoes().isEmpty());
    }

    @Test
    void ganhoDePesoComSuperavitDeDezPorCento() {
        var m = MotorMetas.calcular(new MotorMetas.Perfil("masculino", 30, 180, 70, 78, "moderado"));
        assertEquals("ganho", m.estrategia());
        assertEquals(Math.round(m.gastoDiario() * 1.10 / 10.0) * 10, m.kcal(), 10);
    }

    @Test
    void academiaGanharMassaMantemCaloriasComProteinaAlta() {
        // 74 kg, treina: recomposição (ganhar músculo e perder gordura mantendo o peso)
        var m = MotorMetas.calcular(new MotorMetas.Perfil("masculino", 35, 175, 74, 74, "moderado", "ganhar_massa", true));
        assertEquals("recomposicao", m.estrategia());
        assertEquals(Math.round(m.gastoDiario() / 10.0) * 10, m.kcal(), 10);
        assertEquals(148, m.proteinaG());       // 2,0 g/kg
    }

    @Test
    void manterSemTreinoTemProteinaPadrao() {
        var m = MotorMetas.calcular(new MotorMetas.Perfil("masculino", 35, 175, 74, 74, "sedentario", "manter", false));
        assertEquals("manutencao", m.estrategia());
        assertEquals(118, m.proteinaG());       // 1,6 g/kg
    }

    @Test
    void definirTemDeficitMenorQuePerderPeso() {
        var definir = MotorMetas.calcular(new MotorMetas.Perfil("masculino", 35, 175, 80, 76, "moderado", "definir", true));
        var perder = MotorMetas.calcular(new MotorMetas.Perfil("masculino", 35, 175, 80, 76, "moderado", "perder_peso", true));
        assertEquals("definicao", definir.estrategia());
        assertTrue(definir.kcal() > perder.kcal());
        assertTrue(definir.kcal() >= definir.gastoDiario() * 0.9 - 10);
    }

    @Test
    void refeicoesDePreEPosTreino() {
        assertEquals(Map.of("lanche", "pre", "jantar", "pos"), GeradorPlano.refeicoesTreino("fim_tarde", 5));
        assertEquals(Map.of("cafe", "pre", "lanche_manha", "pos"), GeradorPlano.refeicoesTreino("manha", 5));
        assertEquals(Map.of("cafe", "pre", "almoco", "pos"), GeradorPlano.refeicoesTreino("manha", 3));
        assertTrue(GeradorPlano.refeicoesTreino("varia", 5).isEmpty());
    }

    private static List<GeradorPlano.Receita> receitas() {
        return receitas(6);
    }

    private static List<GeradorPlano.Receita> receitas(int n) {
        List<GeradorPlano.Receita> lista = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            lista.add(new GeradorPlano.Receita("cafe" + i, "Café " + i, Set.of("cafe"), 10, "basico", false, false, false,
                    i % 2 == 0 ? Set.of("lactose") : Set.of(), 350, 15, 10, 50, 5, 300));
            lista.add(new GeradorPlano.Receita("lanche" + i, "Lanche " + i, Set.of("lanche"), 5, "basico", false, false,
                    true, Set.of(), 180, 5, 6, 28, 4, 50));
            lista.add(new GeradorPlano.Receita("prato" + i, "Prato " + i, Set.of("principal"), 30, "basico", true, false,
                    false, i == 0 ? Set.of("gluten") : Set.of(), 550, 40, 15, 60, 9, 500));
        }
        return lista;
    }

    @Test
    void geradorRespeitaAlergiaRepeticaoEDeterminismo() {
        var metas = MotorMetas.calcular(new MotorMetas.Perfil("feminino", 38, 168, 78.5, 70, "leve"));
        var restricoes = new GeradorPlano.Restricoes(Set.of("lactose", "gluten"), "tradicional", 60, false);
        var plano = GeradorPlano.gerar(metas, 4, receitas(16), restricoes, 42);
        assertEquals(7, plano.dias().size());
        Map<String, Integer> usos = new HashMap<>();
        for (var d : plano.dias()) {
            assertEquals(4, d.itens().size());
            for (var it : d.itens()) {
                assertFalse(Set.of("cafe0", "cafe2", "cafe4", "prato0").contains(it.receita()),
                        "receita com alérgeno restrito: " + it.receita());
                assertTrue(it.porcao() >= 0.5 && it.porcao() <= 2.0);
                usos.merge(it.receita(), 1, Integer::sum);
            }
        }
        usos.values().forEach(n -> assertTrue(n <= 2, "receita repetida mais de 2 vezes na semana"));
        var deNovo = GeradorPlano.gerar(metas, 4, receitas(16), restricoes, 42);
        assertEquals(plano, deNovo);
    }

    @Test
    void poucasOpcoesGeramAvisoEmVezDeFalhar() {
        var metas = MotorMetas.calcular(new MotorMetas.Perfil("feminino", 38, 168, 78.5, 70, "leve"));
        var restricoes = new GeradorPlano.Restricoes(Set.of("lactose", "gluten"), "tradicional", 60, false);
        var plano = GeradorPlano.gerar(metas, 4, receitas(6), restricoes, 42);
        assertEquals(7, plano.dias().size());
        assertTrue(plano.observacoes().stream().anyMatch(o -> o.contains("Repetição")));
    }

    @Test
    void validadorBloqueiaAlergenoMesmoSeOGeradorFalhar() {
        var metas = MotorMetas.calcular(new MotorMetas.Perfil("feminino", 38, 168, 78.5, 70, "leve"));
        var item = new GeradorPlano.Item("cafe", "Café", "cafe0", "Café 0", 1, 350, 15, 10, 50, 5, 300);
        var plano = new GeradorPlano.Resultado(List.of(new GeradorPlano.Dia(1, List.of(item))), List.of());
        var v = ValidadorPlano.validar(plano, metas, 78.5, Set.of("lactose"), Map.of("cafe0", Set.of("lactose")));
        assertFalse(v.aprovado());
    }

    @Test
    void dietaVeganaNuncaRecebeCarne() {
        var metas = MotorMetas.calcular(new MotorMetas.Perfil("masculino", 30, 180, 80, 80, "leve"));
        var restricoes = new GeradorPlano.Restricoes(Set.of(), "vegana", 999, false);
        var plano = GeradorPlano.gerar(metas, 4, receitas(), restricoes, 1);
        plano.dias().forEach(d -> d.itens().forEach(it -> assertFalse(it.receita().startsWith("prato"))));
        assertFalse(plano.observacoes().isEmpty());
    }
}
