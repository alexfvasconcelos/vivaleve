package com.vivaleve.nutricao;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Validação final independente do gerador (06 §10.7). Erro bloqueia o plano (revisão do nutricionista);
// alerta é mostrado com o plano. Limites = travas propostas, pendentes de validação.
public final class ValidadorPlano {
    private ValidadorPlano() {}

    public record Resultado(boolean aprovado, List<String> erros, List<String> alertas) {}

    public static Resultado validar(GeradorPlano.Resultado plano, MotorMetas.Metas metas, double pesoKg,
                                    Set<String> alergenosRestritos, Map<String, Set<String>> alergenosPorReceita) {
        List<String> erros = new ArrayList<>();
        List<String> alertas = new ArrayList<>();
        if (!metas.viavel()) {
            erros.add("Metas inviáveis dentro das travas.");
        }
        for (GeradorPlano.Dia d : plano.dias()) {
            for (GeradorPlano.Item it : d.itens()) {
                Set<String> alergenos = alergenosPorReceita.getOrDefault(it.receita(), Set.of());
                if (alergenos.stream().anyMatch(alergenosRestritos::contains)) {
                    erros.add("Dia " + d.dia() + ": " + it.nomeReceita() + " contém alérgeno restrito.");
                }
            }
            double kcal = d.soma(GeradorPlano.Item::kcal);
            double proteina = d.soma(GeradorPlano.Item::proteina);
            double fibra = d.soma(GeradorPlano.Item::fibra);
            double sodio = d.soma(GeradorPlano.Item::sodio);
            double desvio = (kcal - metas.kcal()) / metas.kcal();
            if (Math.abs(desvio) > 0.10) {
                alertas.add(String.format("Dia %d: %.0f kcal (%+.0f%% da meta).", d.dia(), kcal, desvio * 100));
            }
            if (proteina < 1.2 * pesoKg) {
                alertas.add(String.format("Dia %d: proteína %.0f g, abaixo de 1,2 g/kg.", d.dia(), proteina));
            }
            if (fibra < metas.fibraMinG()) {
                alertas.add(String.format("Dia %d: fibra %.0f g, abaixo de %.0f g.", d.dia(), fibra, metas.fibraMinG()));
            }
            if (sodio > metas.sodioMaxMg()) {
                alertas.add(String.format("Dia %d: sódio %.0f mg, acima de %.0f mg.", d.dia(), sodio, metas.sodioMaxMg()));
            }
        }
        if (plano.dias().stream().anyMatch(d -> d.itens().isEmpty())) {
            erros.add("Há dias sem refeições compatíveis.");
        }
        return new Resultado(erros.isEmpty(), erros, alertas);
    }
}
