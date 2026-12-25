package com.vivaleve.nutricao;

import java.util.ArrayList;
import java.util.List;

// Cálculo de metas (06 §10.5 e §10.6). REGRAS PROPOSTAS, pendentes de validação por nutricionista:
// só podem orientar assinantes em modo de teste até a validação (CHG-021).
public final class MotorMetas {
    public static final String VERSAO_REGRAS = "proposta-2026-12-25";

    private MotorMetas() {}

    public record Perfil(String sexo, int idade, double alturaCm, double pesoKg, double metaKg, String atividade) {}

    public record Metas(double tmb, double gastoDiario, double kcal, double proteinaG, double gorduraG,
                        double carboidratoG, double fibraMinG, double fibraMaxG, double sodioMaxMg,
                        String estrategia, boolean viavel, List<String> observacoes) {}

    static double fatorAtividade(String atividade) {
        return switch (atividade == null ? "" : atividade) {
            case "sedentario" -> 1.2;
            case "leve" -> 1.375;
            case "moderado" -> 1.55;
            case "intenso" -> 1.725;
            case "muito_intenso" -> 1.9;
            default -> 1.2;
        };
    }

    public static Metas calcular(Perfil p) {
        List<String> obs = new ArrayList<>();
        boolean masculino = "masculino".equals(p.sexo());
        // Mifflin-St Jeor
        double tmb = 10 * p.pesoKg() + 6.25 * p.alturaCm() - 5 * p.idade() + (masculino ? 5 : -161);
        double gasto = tmb * fatorAtividade(p.atividade());
        double imc = p.pesoKg() / Math.pow(p.alturaCm() / 100, 2);

        String estrategia;
        double kcal;
        if (p.metaKg() < p.pesoKg() - 0.5) {
            if (imc < 18.5) {
                estrategia = "manutencao";
                kcal = gasto;
                obs.add("IMC abaixo de 18,5: sem déficit calórico (plano de manutenção).");
            } else {
                estrategia = "perda";
                // Déficit: no máximo 20% do gasto e perda de até 1% do peso por semana (7.700 kcal/kg).
                double deficit = Math.min(0.20 * gasto, 0.01 * p.pesoKg() * 7700 / 7);
                kcal = gasto - deficit;
            }
        } else if (p.metaKg() > p.pesoKg() + 0.5) {
            estrategia = "ganho";
            kcal = gasto * 1.10;
        } else {
            estrategia = "manutencao";
            kcal = gasto;
        }
        double piso = Math.max(masculino ? 1500 : 1200, tmb);
        if (kcal < piso) {
            kcal = piso;
            obs.add("Meta elevada ao piso calórico de segurança.");
        }
        kcal = Math.round(kcal / 10.0) * 10;

        double proteinaPorKg = "ganho".equals(estrategia) ? 2.0 : 1.6;
        double proteina = proteinaPorKg * p.pesoKg();
        double gordura = Math.max(0.25 * kcal / 9, 0.6 * p.pesoKg());
        double carboidrato = (kcal - proteina * 4 - gordura * 9) / 4;
        boolean viavel = carboidrato >= 130;
        if (!viavel) {
            // Não afrouxa travas: tenta proteína no mínimo seguro; se ainda inviável, encaminha.
            proteina = 1.2 * p.pesoKg();
            carboidrato = (kcal - proteina * 4 - gordura * 9) / 4;
            viavel = carboidrato >= 130;
            if (!viavel) {
                obs.add("Não há combinação de macronutrientes dentro das travas: encaminhar ao nutricionista.");
            }
        }
        return new Metas(Math.round(tmb), Math.round(gasto), kcal, Math.round(proteina), Math.round(gordura),
                Math.round(carboidrato), 25, 35, 2000, estrategia, viavel, obs);
    }
}
