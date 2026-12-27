package com.vivaleve.nutricao;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

// Revisão pela tendência das medições (peso e cintura) das últimas 3 semanas. REGRAS PROPOSTAS,
// pendentes de validação por nutricionista: o resultado é um ajuste de calorias para o próximo plano.
public final class Acompanhamento {
    static final int JANELA_DIAS = 21;
    static final int MINIMO_DIAS = 14;
    public static final int REVISAO_DIAS = 21;

    private Acompanhamento() {}

    public record Medida(LocalDate data, Double pesoKg, Double cinturaCm) {}

    public record Revisao(double ajusteKcal, List<String> alertas) {
        static Revisao nenhuma() {
            return new Revisao(0, List.of());
        }
    }

    public static Revisao avaliar(String estrategia, List<Medida> medidas, LocalDate hoje) {
        List<Medida> pesos = medidas.stream()
                .filter(m -> m.pesoKg() != null && !m.data().isBefore(hoje.minusDays(JANELA_DIAS)) && !m.data().isAfter(hoje))
                .sorted(Comparator.comparing(Medida::data)).toList();
        if (pesos.size() < 2) {
            return Revisao.nenhuma();
        }
        Medida primeira = pesos.get(0);
        Medida ultima = pesos.get(pesos.size() - 1);
        long dias = ChronoUnit.DAYS.between(primeira.data(), ultima.data());
        if (dias < MINIMO_DIAS) {
            return Revisao.nenhuma();
        }
        // Variação semanal em % do peso (negativa = perdendo).
        double semanal = (ultima.pesoKg() - primeira.pesoKg()) / primeira.pesoKg() / dias * 7 * 100;
        Double cintura = variacaoCintura(medidas, hoje);
        List<String> alertas = new ArrayList<>();
        double ajuste = 0;
        switch (estrategia) {
            case "perda" -> {
                if (semanal < -1.0) {
                    ajuste = 150;
                    alertas.add(String.format("Perda de %.1f%% do peso por semana, acima de 1%%: calorias aumentadas em 150 kcal para preservar a massa muscular.", -semanal));
                } else if (semanal > -0.1) {
                    ajuste = -150;
                    alertas.add("Peso estável nas últimas semanas: calorias reduzidas em 150 kcal.");
                }
            }
            case "definicao" -> {
                if (semanal < -0.75) {
                    ajuste = 150;
                    alertas.add("Perda rápida para quem está definindo: calorias aumentadas em 150 kcal para preservar a massa muscular.");
                } else if (semanal > 0) {
                    ajuste = -100;
                    alertas.add("Peso subindo durante a definição: calorias reduzidas em 100 kcal.");
                }
            }
            case "recomposicao" -> {
                // Peso estável e cintura caindo = no rumo; cintura subindo junto com o peso = excesso.
                if (semanal > 0.25 && cintura != null && cintura > 0) {
                    ajuste = -100;
                    alertas.add("Peso e cintura subindo: calorias reduzidas em 100 kcal.");
                } else if (semanal < -0.5) {
                    ajuste = 150;
                    alertas.add("Peso caindo durante o ganho de massa: calorias aumentadas em 150 kcal.");
                } else if (cintura != null && cintura < 0) {
                    alertas.add("Cintura diminuindo com o peso estável: ganho de massa no rumo.");
                }
            }
            case "ganho" -> {
                double mensal = semanal * 30 / 7;
                if (mensal < 0.5) {
                    ajuste = 150;
                    alertas.add("Ganho de peso abaixo de 0,5% ao mês: calorias aumentadas em 150 kcal.");
                } else if (mensal > 1.0) {
                    ajuste = -100;
                    alertas.add("Ganho de peso acima de 1% ao mês: calorias reduzidas em 100 kcal para limitar o ganho de gordura.");
                }
            }
            default -> {
                if (semanal > 0.5) {
                    ajuste = -100;
                    alertas.add("Peso subindo na manutenção: calorias reduzidas em 100 kcal.");
                } else if (semanal < -0.5) {
                    ajuste = 100;
                    alertas.add("Peso caindo na manutenção: calorias aumentadas em 100 kcal.");
                }
            }
        }
        return new Revisao(ajuste, alertas);
    }

    // Resumo para a tela de Progresso: ritmo das últimas semanas e o que acontece no próximo plano.
    // situacao: ok | atencao | aguardando.
    public record Ritmo(String situacao, String mensagem) {}

    public static Ritmo ritmo(String estrategia, List<Medida> medidas, LocalDate hoje) {
        List<Medida> pesos = medidas.stream()
                .filter(m -> m.pesoKg() != null && !m.data().isBefore(hoje.minusDays(JANELA_DIAS)) && !m.data().isAfter(hoje))
                .sorted(Comparator.comparing(Medida::data)).toList();
        if (pesos.isEmpty()) {
            return new Ritmo("aguardando", "Registre seu peso pelo menos uma vez por semana para acompanharmos o ritmo.");
        }
        long dias = ChronoUnit.DAYS.between(pesos.get(0).data(), pesos.get(pesos.size() - 1).data());
        if (pesos.size() < 2 || dias < MINIMO_DIAS) {
            long faltam = MINIMO_DIAS - dias;
            return new Ritmo("aguardando", "Faltam " + faltam + (faltam == 1 ? " dia" : " dias")
                    + " de registros para avaliar o ritmo (precisamos de 2 semanas para separar a variação do dia a dia da tendência real).");
        }
        double kgSemana = (pesos.get(pesos.size() - 1).pesoKg() - pesos.get(0).pesoKg()) / dias * 7;
        String texto = String.format("Ritmo das últimas semanas: %s%.1f kg por semana", kgSemana > 0 ? "+" : "", kgSemana)
                .replace('.', ',');
        Revisao r = avaliar(estrategia, medidas, hoje);
        if (r.ajusteKcal() != 0) {
            return new Ritmo("atencao", String.format("%s, fora do esperado para o seu objetivo. Ao gerar o próximo plano, as calorias serão ajustadas em %+d kcal.",
                    texto, Math.round(r.ajusteKcal())));
        }
        return new Ritmo("ok", texto + (r.alertas().isEmpty() ? ", dentro do esperado para o seu objetivo." : ". " + r.alertas().get(0)));
    }

    // Diferença da cintura entre a primeira e a última medição da janela (null sem duas medições).
    static Double variacaoCintura(List<Medida> medidas, LocalDate hoje) {
        List<Medida> c = medidas.stream()
                .filter(m -> m.cinturaCm() != null && !m.data().isBefore(hoje.minusDays(JANELA_DIAS)) && !m.data().isAfter(hoje))
                .sorted(Comparator.comparing(Medida::data)).toList();
        return c.size() < 2 ? null : c.get(c.size() - 1).cinturaCm() - c.get(0).cinturaCm();
    }
}
