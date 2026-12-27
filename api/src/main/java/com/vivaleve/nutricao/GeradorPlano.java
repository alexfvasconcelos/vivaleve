package com.vivaleve.nutricao;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Montagem determinística do plano semanal (06 §10.7): escolha de receita e porção por refeição,
// com busca local para aproximar o dia das metas. Mesmos dados → mesmo plano.
// Alergia é exclusão absoluta; tipo de alimentação nunca é relaxado; tempo e habilidade podem ser.
public final class GeradorPlano {
    static final double PORCAO_MIN = 0.5;
    static final double PORCAO_MAX = 2.0;
    static final int MAX_USOS_SEMANA = 2;
    static final int DIAS = 7;

    private GeradorPlano() {}

    public record Receita(String codigo, String nome, Set<String> refeicoes, int tempoMin, String dificuldade,
                          boolean carne, boolean peixe, boolean vegana, Set<String> alergenos,
                          double kcal, double proteina, double gordura, double carboidrato, double fibra, double sodio) {}

    public record Restricoes(Set<String> alergenos, String tipoAlimentacao, int tempoMaxMin, boolean somenteBasico) {}

    public record Refeicao(String codigo, String nome, String tipoReceita, double percentual) {}

    public record Item(String refeicao, String nomeRefeicao, String receita, String nomeReceita, double porcao,
                       double kcal, double proteina, double gordura, double carboidrato, double fibra, double sodio) {}

    public record Dia(int dia, List<Item> itens) {
        double soma(java.util.function.ToDoubleFunction<Item> f) {
            return itens.stream().mapToDouble(f).sum();
        }
    }

    public record Resultado(List<Dia> dias, List<String> observacoes) {}

    // Distribuição de kcal por número de refeições (proposta, parâmetro a validar).
    public static List<Refeicao> refeicoes(int quantidade) {
        return switch (quantidade) {
            case 2 -> List.of(new Refeicao("almoco", "Almoço", "principal", 0.50),
                    new Refeicao("jantar", "Jantar", "principal", 0.50));
            case 3 -> List.of(new Refeicao("cafe", "Café da manhã", "cafe", 0.25),
                    new Refeicao("almoco", "Almoço", "principal", 0.40),
                    new Refeicao("jantar", "Jantar", "principal", 0.35));
            case 5 -> List.of(new Refeicao("cafe", "Café da manhã", "cafe", 0.20),
                    new Refeicao("lanche_manha", "Lanche da manhã", "lanche", 0.10),
                    new Refeicao("almoco", "Almoço", "principal", 0.35),
                    new Refeicao("lanche", "Lanche da tarde", "lanche", 0.10),
                    new Refeicao("jantar", "Jantar", "principal", 0.25));
            default -> List.of(new Refeicao("cafe", "Café da manhã", "cafe", 0.25),
                    new Refeicao("almoco", "Almoço", "principal", 0.35),
                    new Refeicao("lanche", "Lanche da tarde", "lanche", 0.10),
                    new Refeicao("jantar", "Jantar", "principal", 0.30));
        };
    }

    public static Resultado gerar(MotorMetas.Metas metas, int quantidadeRefeicoes, List<Receita> receitas,
                                  Restricoes restricoes, long semente) {
        return gerar(metas, quantidadeRefeicoes, receitas, restricoes, semente, Set.of());
    }

    // evitar: receitas da semana anterior, penalizadas para dar variedade ao longo das semanas.
    public static Resultado gerar(MotorMetas.Metas metas, int quantidadeRefeicoes, List<Receita> receitas,
                                  Restricoes restricoes, long semente, Set<String> evitar) {
        return gerar(metas, quantidadeRefeicoes, receitas, restricoes, semente, evitar, Map.of());
    }

    // Refeições de pré e pós-treino de quem faz academia (refeição → "pre" | "pos").
    public static Map<String, String> refeicoesTreino(String horario, int quantidadeRefeicoes) {
        Set<String> tem = new java.util.HashSet<>();
        refeicoes(quantidadeRefeicoes).forEach(r -> tem.add(r.codigo()));
        Map<String, String> m = new HashMap<>();
        java.util.function.BiConsumer<String, String> por = (codigo, tipo) -> {
            if (tem.contains(codigo) && !m.containsKey(codigo)) {
                m.put(codigo, tipo);
            }
        };
        switch (horario == null ? "" : horario) {
            case "manha" -> { por.accept("cafe", "pre"); por.accept(tem.contains("lanche_manha") ? "lanche_manha" : "almoco", "pos"); }
            case "inicio_tarde" -> { por.accept("almoco", "pre"); por.accept(tem.contains("lanche") ? "lanche" : "jantar", "pos"); }
            case "fim_tarde" -> { por.accept(tem.contains("lanche") ? "lanche" : "almoco", "pre"); por.accept("jantar", "pos"); }
            default -> { }
        }
        return m;
    }

    // treino: na refeição de pós-treino favorece receitas com mais proteína; no pré-treino, mais carboidrato.
    public static Resultado gerar(MotorMetas.Metas metas, int quantidadeRefeicoes, List<Receita> receitas,
                                  Restricoes restricoes, long semente, Set<String> evitar, Map<String, String> treino) {
        List<String> obs = new ArrayList<>();
        List<Refeicao> grade = refeicoes(quantidadeRefeicoes).stream()
                .map(r -> treino.containsKey(r.codigo())
                        ? new Refeicao(r.codigo(), r.nome() + ("pre".equals(treino.get(r.codigo())) ? " · pré-treino" : " · pós-treino"),
                                r.tipoReceita(), r.percentual())
                        : r)
                .toList();
        Map<String, List<Receita>> candidatas = new HashMap<>();
        for (Refeicao r : grade) {
            candidatas.computeIfAbsent(r.tipoReceita(), tipo -> candidatasPara(tipo, receitas, restricoes, obs));
        }
        Map<String, Integer> usos = new HashMap<>();
        List<Dia> dias = new ArrayList<>();
        Map<String, String> diaAnterior = new HashMap<>();
        for (int d = 0; d < DIAS; d++) {
            List<Item> itens = new ArrayList<>();
            for (int i = 0; i < grade.size(); i++) {
                Refeicao r = grade.get(i);
                List<Receita> lista = candidatas.get(r.tipoReceita());
                if (lista.isEmpty()) {
                    continue;
                }
                double alvo = metas.kcal() * r.percentual();
                int deslocamento = (int) Math.floorMod(semente + d * 31L + i * 7L, lista.size());
                Receita melhor = null;
                double melhorNota = Double.MAX_VALUE;
                for (int k = 0; k < lista.size(); k++) {
                    Receita c = lista.get((k + deslocamento) % lista.size());
                    if (!permitida(c, r, usos, diaAnterior, itens)) {
                        continue;
                    }
                    double p = porcao(alvo, c.kcal());
                    double nota = Math.abs(c.kcal() * p - alvo) / alvo + 0.03 * usos.getOrDefault(c.codigo(), 0)
                            + (evitar.contains(c.codigo()) ? 0.08 : 0) + 0.001 * k
                            - bonusTreino(treino.get(r.codigo()), c)
                            + faltaProteina(r, c, p, metas) - bonusFibra(r, c, p, metas);
                    if (nota < melhorNota) {
                        melhorNota = nota;
                        melhor = c;
                    }
                }
                if (melhor == null) {
                    melhor = lista.get(deslocamento);
                    obs.add("Repetição de receita acima do limite no dia " + (d + 1) + " (poucas opções compatíveis).");
                }
                itens.add(item(r, melhor, porcao(alvo, melhor.kcal())));
                usos.merge(melhor.codigo(), 1, Integer::sum);
            }
            Dia dia = melhorarDia(new Dia(d + 1, itens), grade, candidatas, metas, usos, diaAnterior);
            for (Item it : dia.itens()) {
                diaAnterior.put(it.refeicao(), it.receita());
            }
            dias.add(dia);
        }
        return new Resultado(dias, new ArrayList<>(new LinkedHashSet<>(obs)));
    }

    static List<Receita> candidatasPara(String tipo, List<Receita> receitas, Restricoes r, List<String> obs) {
        List<Receita> base = receitas.stream()
                .filter(x -> x.refeicoes().contains(tipo))
                .filter(x -> x.alergenos().stream().noneMatch(r.alergenos()::contains))
                .filter(x -> compativelComDieta(x, r.tipoAlimentacao()))
                .sorted(Comparator.comparing(Receita::codigo))
                .toList();
        List<Receita> preferidas = base.stream()
                .filter(x -> x.tempoMin() <= r.tempoMaxMin())
                .filter(x -> !r.somenteBasico() || "basico".equals(x.dificuldade()))
                .toList();
        if (preferidas.size() >= 3) {
            return preferidas;
        }
        if (!base.isEmpty()) {
            obs.add("Poucas receitas no seu tempo de preparo para " + nomeTipo(tipo)
                    + ": incluímos algumas mais demoradas.");
        } else {
            obs.add("Nenhuma receita compatível com suas restrições para " + nomeTipo(tipo) + ".");
        }
        return base;
    }

    static boolean compativelComDieta(Receita x, String tipo) {
        return switch (tipo == null ? "" : tipo) {
            case "vegetariana" -> !x.carne() && !x.peixe();
            case "vegana" -> x.vegana();
            case "pescetariana" -> !x.carne();
            default -> true;
        };
    }

    private static String nomeTipo(String tipo) {
        return switch (tipo) {
            case "cafe" -> "o café da manhã";
            case "lanche" -> "os lanches";
            default -> "almoço e jantar";
        };
    }

    private static boolean permitida(Receita c, Refeicao r, Map<String, Integer> usos, Map<String, String> anterior,
                                     List<Item> mesmoDia) {
        return usos.getOrDefault(c.codigo(), 0) < MAX_USOS_SEMANA
                && !c.codigo().equals(anterior.get(r.codigo()))
                && mesmoDia.stream().noneMatch(it -> it.receita().equals(c.codigo()));
    }

    private static double bonusTreino(String tipo, Receita c) {
        if (tipo == null || c.kcal() <= 0) {
            return 0;
        }
        return "pos".equals(tipo) ? 0.30 * (c.proteina() * 4 / c.kcal()) : 0.20 * (c.carboidrato() * 4 / c.kcal());
    }

    // Proteína mínima por refeição (proposta): almoço e jantar 0,3 g/kg de referência, entre 20 e 40 g (ISSN:
    // 20 a 40 g por refeição); café 15 g; lanches 8 g. Penaliza a receita que fica abaixo.
    static double proteinaMinima(String tipoReceita, MotorMetas.Metas metas) {
        return switch (tipoReceita) {
            case "principal" -> Math.max(20, Math.min(40, 0.3 * metas.pesoReferenciaKg()));
            case "cafe" -> 15;
            default -> 8;
        };
    }

    private static double faltaProteina(Refeicao r, Receita c, double p, MotorMetas.Metas metas) {
        double minimo = proteinaMinima(r.tipoReceita(), metas);
        return 0.4 * Math.max(0, minimo - c.proteina() * p) / minimo;
    }

    // Prefere receitas que cumprem a parte da meta de fibra da refeição.
    private static double bonusFibra(Refeicao r, Receita c, double p, MotorMetas.Metas metas) {
        return 0.05 * Math.min(1, c.fibra() * p / (metas.fibraMinG() * r.percentual()));
    }

    static double porcao(double alvoKcal, double kcalReceita) {
        if (kcalReceita <= 0) {
            return 1.0;
        }
        double p = Math.round(alvoKcal / kcalReceita * 4) / 4.0;
        return Math.max(PORCAO_MIN, Math.min(PORCAO_MAX, p));
    }

    private static Item item(Refeicao r, Receita c, double p) {
        return new Item(r.codigo(), r.nome(), c.codigo(), c.nome(), p, c.kcal() * p, c.proteina() * p,
                c.gordura() * p, c.carboidrato() * p, c.fibra() * p, c.sodio() * p);
    }

    // Erro do dia: calorias pesam o dobro dos macronutrientes; sódio acima do teto e fibra abaixo do mínimo
    // também penalizam.
    static double erro(Dia d, MotorMetas.Metas m) {
        double sodioExcesso = Math.max(0, d.soma(Item::sodio) - m.sodioMaxMg()) / m.sodioMaxMg();
        double fibraFalta = Math.max(0, m.fibraMinG() - d.soma(Item::fibra)) / m.fibraMinG();
        return 2 * Math.abs(d.soma(Item::kcal) - m.kcal()) / m.kcal()
                + Math.abs(d.soma(Item::proteina) - m.proteinaG()) / m.proteinaG()
                + Math.abs(d.soma(Item::gordura) - m.gorduraG()) / m.gorduraG()
                + Math.abs(d.soma(Item::carboidrato) - m.carboidratoG()) / m.carboidratoG()
                + 3 * sodioExcesso + 2 * fibraFalta;
    }

    // Busca local: troca porção e receita de cada refeição enquanto o erro do dia diminuir.
    private static Dia melhorarDia(Dia dia, List<Refeicao> grade, Map<String, List<Receita>> candidatas,
                                   MotorMetas.Metas metas, Map<String, Integer> usos, Map<String, String> anterior) {
        List<Item> itens = new ArrayList<>(dia.itens());
        for (int passada = 0; passada < 3; passada++) {
            boolean melhorou = false;
            for (int i = 0; i < itens.size(); i++) {
                Item atual = itens.get(i);
                Refeicao r = grade.stream().filter(x -> x.codigo().equals(atual.refeicao())).findFirst().orElseThrow();
                double erroAtual = erro(new Dia(dia.dia(), itens), metas);
                Item melhor = null;
                for (Receita c : candidatas.get(r.tipoReceita())) {
                    boolean mesma = c.codigo().equals(atual.receita());
                    List<Item> outros = new ArrayList<>(itens);
                    outros.remove(i);
                    if (!mesma && (usos.getOrDefault(c.codigo(), 0) >= MAX_USOS_SEMANA
                            || c.codigo().equals(anterior.get(r.codigo()))
                            || outros.stream().anyMatch(it -> it.receita().equals(c.codigo())))) {
                        continue;
                    }
                    for (double p = PORCAO_MIN; p <= PORCAO_MAX + 1e-9; p += 0.25) {
                        List<Item> teste = new ArrayList<>(itens);
                        teste.set(i, item(r, c, p));
                        double e = erro(new Dia(dia.dia(), teste), metas);
                        if (e < erroAtual - 1e-6) {
                            erroAtual = e;
                            melhor = teste.get(i);
                        }
                    }
                }
                if (melhor != null) {
                    if (!melhor.receita().equals(atual.receita())) {
                        usos.merge(atual.receita(), -1, Integer::sum);
                        usos.merge(melhor.receita(), 1, Integer::sum);
                    }
                    itens.set(i, melhor);
                    melhorou = true;
                }
            }
            if (!melhorou) {
                break;
            }
        }
        return new Dia(dia.dia(), itens);
    }
}
