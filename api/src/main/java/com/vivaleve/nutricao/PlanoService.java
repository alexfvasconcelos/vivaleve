package com.vivaleve.nutricao;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vivaleve.compartilhado.crypto.AesGcmCipher;
import com.vivaleve.compartilhado.web.ApiExceptionHandler.RegraNegocioException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Plano alimentar de 3 meses (12 semanas), exibido uma semana por vez (CHG-021, CHG-022, CHG-025).
// Regras propostas: modo de teste até a validação por nutricionista; em prod/hml o plano não é gerado
// enquanto vivaleve.plano.regras-validadas=false.
@Service
public class PlanoService {
    static final int SEMANAS = 12;
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final String AVISO_TESTE =
            "Versão de teste: regras e receitas pendentes de validação por nutricionista.";

    private final JdbcTemplate jdbc;
    private final AesGcmCipher cifra;
    private final ObjectMapper json;
    private final Clock relogio;
    private final boolean regrasValidadas;
    private final boolean producao;

    public PlanoService(JdbcTemplate jdbc, AesGcmCipher cifra, ObjectMapper json, Clock relogio,
                        @Value("${vivaleve.plano.regras-validadas:false}") boolean regrasValidadas,
                        Environment ambiente) {
        this.jdbc = jdbc;
        this.cifra = cifra;
        this.json = json;
        this.relogio = relogio;
        this.regrasValidadas = regrasValidadas;
        this.producao = ambiente.acceptsProfiles(Profiles.of("prod", "hml"));
    }

    // ---------- consulta ----------

    // semana = null → semana corrente (pela data de hoje); senão, a semana pedida (1..12).
    @Transactional
    public Map<String, Object> planoAtual(Long usuarioId, Integer semana) {
        List<Map<String, Object>> linhas = jdbc.queryForList(
                "SELECT public_id, estado, gerado_em, modo_teste, snapshot_cifrado FROM plano_alimentar "
                        + "WHERE usuario_id = ? AND estado <> 'substituido' ORDER BY id DESC LIMIT 1", usuarioId);
        // Sem plano, ou plano no formato antigo (uma semana, antes do CHG-025): gera o plano de 12 semanas.
        if (linhas.isEmpty() || (!"revisao_necessaria".equals(linhas.get(0).get("estado"))
                && decifrar(linhas.get(0), (String) linhas.get(0).get("public_id")).get("semanas") == null)) {
            gerar(usuarioId);
            linhas = jdbc.queryForList("SELECT public_id, estado, gerado_em, modo_teste, snapshot_cifrado "
                    + "FROM plano_alimentar WHERE usuario_id = ? AND estado <> 'substituido' ORDER BY id DESC LIMIT 1",
                    usuarioId);
        }
        return abrir(linhas.get(0), semana);
    }

    public Map<String, Object> planoAtual(Long usuarioId) {
        return planoAtual(usuarioId, null);
    }

    public Map<String, Object> listaCompras(Long usuarioId, Integer semana) {
        Map<String, Object> plano = planoAtual(usuarioId, semana);
        Map<String, Map<String, Double>> grupos = new TreeMap<>();
        for (Object diaObj : (List<?>) plano.getOrDefault("dias", List.of())) {
            for (Object itemObj : (List<?>) ((Map<?, ?>) diaObj).get("itens")) {
                for (Object ingObj : (List<?>) ((Map<?, ?>) itemObj).get("ingredientes")) {
                    Map<?, ?> ing = (Map<?, ?>) ingObj;
                    grupos.computeIfAbsent((String) ing.get("grupo"), g -> new TreeMap<>())
                            .merge((String) ing.get("alimento"), ((Number) ing.get("gramas")).doubleValue(), Double::sum);
                }
            }
        }
        List<Map<String, Object>> saida = new ArrayList<>();
        grupos.forEach((grupo, itens) -> {
            List<Map<String, Object>> lista = new ArrayList<>();
            itens.forEach((alimento, gramas) -> lista.add(Map.of("alimento", alimento,
                    "gramas", Math.round(gramas / 10.0) * 10)));
            saida.add(Map.of("grupo", grupo, "itens", lista));
        });
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("semana", saida);
        r.put("numeroSemana", plano.get("semanaExibida"));
        r.put("inicioSemana", plano.get("inicioSemana"));
        r.put("fimSemana", plano.get("fimSemana"));
        r.put("aviso", plano.getOrDefault("aviso", ""));
        return r;
    }

    // ---------- geração ----------

    @Transactional
    public Map<String, Object> gerar(Long usuarioId) {
        if (producao && !regrasValidadas) {
            throw new RegraNegocioException("PLANO_EM_VALIDACAO",
                    "O plano alimentar estará disponível após a validação das regras por nutricionista.",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
        JsonNode r = perfil(usuarioId);
        if (r == null) {
            throw new RegraNegocioException("PERFIL_AUSENTE",
                    "Precisamos das suas respostas do quiz para montar o plano.", HttpStatus.CONFLICT);
        }
        LocalDate hoje = hoje();
        boolean academia = "academia".equals(r.path("atividade_fisica").asText());
        int idade = Period.between(LocalDate.parse(r.path("data_nascimento").asText()), hoje).getYears();
        // Metas pelo último peso registrado no Progresso (o do quiz só vale até a primeira pesagem).
        List<Acompanhamento.Medida> medidas = medidas(usuarioId);
        double peso = medidas.stream().filter(m -> m.pesoKg() != null).reduce((a, b) -> b)
                .map(Acompanhamento.Medida::pesoKg).orElse(r.path("peso_atual").asDouble());
        MotorMetas.Perfil base = new MotorMetas.Perfil(r.path("sexo_calculo").asText(), idade,
                r.path("altura").asDouble(), peso, r.path("peso_desejado").asDouble(),
                nivelAtividade(r), objetivo(r), academia);
        Acompanhamento.Revisao revisao = Acompanhamento.avaliar(MotorMetas.calcular(base).estrategia(), medidas, hoje);
        MotorMetas.Perfil perfil = new MotorMetas.Perfil(base.sexo(), idade, base.alturaCm(), peso, base.metaKg(),
                base.atividade(), base.objetivo(), academia, revisao.ajusteKcal());
        MotorMetas.Metas metas = MotorMetas.calcular(perfil);
        int refeicoes = Integer.parseInt(r.path("refeicoes_dia").asText("4"));
        Map<String, String> treino = academia
                ? GeradorPlano.refeicoesTreino(r.path("treino_horario").asText(), refeicoes) : Map.of();
        GeradorPlano.Restricoes restricoes = restricoes(r);
        Map<String, Map<String, Object>> detalhes = new HashMap<>();
        List<GeradorPlano.Receita> receitas = receitas(detalhes);
        Map<String, Set<String>> alergenos = new HashMap<>();
        receitas.forEach(x -> alergenos.put(x.codigo(), x.alergenos()));

        // 12 semanas: semente diferente por semana e penalidade para as receitas da semana anterior.
        List<Map<String, Object>> semanas = new ArrayList<>();
        Set<String> observacoes = new java.util.LinkedHashSet<>(revisao.alertas());
        Set<String> anterior = Set.of();
        boolean aprovado = true;
        for (int s = 1; s <= SEMANAS; s++) {
            GeradorPlano.Resultado resultado = GeradorPlano.gerar(metas, refeicoes, receitas, restricoes,
                    usuarioId * 7919L + s * 104729L, anterior, treino);
            ValidadorPlano.Resultado validacao = ValidadorPlano.validar(resultado, metas, metas.pesoReferenciaKg(),
                    restricoes.alergenos(), alergenos);
            aprovado &= validacao.aprovado();
            observacoes.addAll(resultado.observacoes());
            Map<String, Object> semana = new LinkedHashMap<>();
            semana.put("semana", s);
            semana.put("validacao", validacao);
            semana.put("dias", dias(resultado, detalhes));
            semanas.add(semana);
            Set<String> usadas = new HashSet<>();
            resultado.dias().forEach(d -> d.itens().forEach(it -> usadas.add(it.receita())));
            anterior = usadas;
        }

        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("versaoRegras", MotorMetas.VERSAO_REGRAS);
        snapshot.put("inicio", hoje.toString());
        snapshot.put("totalSemanas", SEMANAS);
        snapshot.put("aviso", regrasValidadas ? "" : AVISO_TESTE);
        snapshot.put("metas", metas);
        snapshot.put("observacoes", new ArrayList<>(observacoes));
        snapshot.put("semanas", semanas);
        return salvar(usuarioId, snapshot, aprovado ? "ativo" : "revisao_necessaria");
    }

    private List<Map<String, Object>> dias(GeradorPlano.Resultado resultado, Map<String, Map<String, Object>> detalhes) {
        List<Map<String, Object>> dias = new ArrayList<>();
        for (GeradorPlano.Dia d : resultado.dias()) {
            List<Map<String, Object>> itens = new ArrayList<>();
            for (GeradorPlano.Item it : d.itens()) {
                itens.add(itemMapa(it, detalhes.get(it.receita())));
            }
            Map<String, Object> dia = new LinkedHashMap<>();
            dia.put("dia", d.dia());
            dia.put("itens", itens);
            totalizar(dia);
            dias.add(dia);
        }
        return dias;
    }

    @SuppressWarnings("unchecked")
    private static void totalizar(Map<String, Object> dia) {
        List<Map<String, Object>> itens = (List<Map<String, Object>>) dia.get("itens");
        for (String campo : List.of("kcal", "proteina", "gordura", "carboidrato", "fibra", "sodio")) {
            dia.put(campo, itens.stream().mapToLong(x -> x.get(campo) == null ? 0
                    : ((Number) x.get(campo)).longValue()).sum());
        }
    }

    private static Map<String, Object> itemMapa(GeradorPlano.Item it, Map<String, Object> det) {
        List<Map<String, Object>> ingredientes = new ArrayList<>();
        long totalG = 0;
        for (Object o : (List<?>) det.get("ingredientes")) {
            Map<?, ?> ing = (Map<?, ?>) o;
            long gramas = Math.round(((Number) ing.get("gramas")).doubleValue() * it.porcao());
            totalG += gramas;
            Map<String, Object> copia = new LinkedHashMap<>();
            copia.put("alimento", ing.get("alimento"));
            copia.put("grupo", ing.get("grupo"));
            copia.put("gramas", gramas);
            // Bebidas (café, chá, sucos) são indicadas em ml, considerando 1 g ≈ 1 ml.
            copia.put("unidade", String.valueOf(ing.get("grupo")).startsWith("Bebidas") ? "ml" : "g");
            copia.put("medida", ing.get("medida"));
            ingredientes.add(copia);
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("refeicao", it.refeicao());
        m.put("nomeRefeicao", it.nomeRefeicao());
        m.put("receita", it.receita());
        m.put("nomeReceita", it.nomeReceita());
        m.put("porcao", it.porcao());
        m.put("totalG", totalG);
        m.put("kcal", Math.round(it.kcal()));
        m.put("proteina", Math.round(it.proteina()));
        m.put("gordura", Math.round(it.gordura()));
        m.put("carboidrato", Math.round(it.carboidrato()));
        m.put("fibra", Math.round(it.fibra()));
        m.put("sodio", Math.round(it.sodio()));
        m.put("tempoMin", det.get("tempoMin"));
        m.put("modoPreparo", det.get("modoPreparo"));
        m.put("ingredientes", ingredientes);
        return m;
    }

    // ---------- troca de refeição ----------

    // Até 3 alternativas compatíveis. A nota considera o dia inteiro depois da troca (calorias e
    // macronutrientes), não só as calorias da refeição — evita desequilibrar proteína e gordura.
    @Transactional
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> alternativas(Long usuarioId, int semana, int dia, String refeicao) {
        Map<String, Object> snapshot = ativo(usuarioId).snapshot();
        Map<String, Object> semanaMapa = semana(snapshot, semana);
        Map<String, Object> diaMapa = dia(semanaMapa, dia);
        Map<String, Object> item = item(diaMapa, refeicao);
        JsonNode perfil = perfil(usuarioId);
        GeradorPlano.Restricoes restricoes = restricoes(perfil);
        int quantidade = Integer.parseInt(perfil.path("refeicoes_dia").asText("4"));
        String tipo = GeradorPlano.refeicoes(quantidade).stream().filter(r -> r.codigo().equals(refeicao))
                .map(GeradorPlano.Refeicao::tipoReceita).findFirst().orElse("principal");
        List<GeradorPlano.Receita> candidatas = GeradorPlano.candidatasPara(tipo, receitas(new HashMap<>()),
                restricoes, new ArrayList<>());

        Map<String, Integer> usos = new HashMap<>();
        Set<String> mesmoDia = new HashSet<>();
        Set<String> vizinhos = new HashSet<>();
        for (Map<String, Object> d : (List<Map<String, Object>>) semanaMapa.get("dias")) {
            int n = ((Number) d.get("dia")).intValue();
            for (Map<String, Object> it : (List<Map<String, Object>>) d.get("itens")) {
                String codigo = (String) it.get("receita");
                usos.merge(codigo, 1, Integer::sum);
                if (n == dia) mesmoDia.add(codigo);
                if (Math.abs(n - dia) == 1 && refeicao.equals(it.get("refeicao"))) vizinhos.add(codigo);
            }
        }
        Map<String, Object> metas = (Map<String, Object>) snapshot.get("metas");
        double mk = num(metas.get("kcal")), mp = num(metas.get("proteinaG")), mg = num(metas.get("gorduraG")),
                mc = num(metas.get("carboidratoG"));
        // Totais do dia sem a refeição que será trocada.
        double bk = num(diaMapa.get("kcal")) - num(item.get("kcal"));
        double bp = num(diaMapa.get("proteina")) - num(item.get("proteina"));
        double bg = num(diaMapa.get("gordura")) - num(item.get("gordura"));
        double bc = num(diaMapa.get("carboidrato")) - num(item.get("carboidrato"));

        record Opcao(GeradorPlano.Receita receita, double porcao, double nota) {}
        List<Opcao> opcoes = new ArrayList<>();
        for (GeradorPlano.Receita c : candidatas) {
            if (mesmoDia.contains(c.codigo()) || vizinhos.contains(c.codigo())
                    || usos.getOrDefault(c.codigo(), 0) >= GeradorPlano.MAX_USOS_SEMANA) {
                continue;
            }
            Opcao melhor = null;
            for (double p = GeradorPlano.PORCAO_MIN; p <= GeradorPlano.PORCAO_MAX + 1e-9; p += 0.25) {
                double nota = 2 * Math.abs(bk + c.kcal() * p - mk) / mk + Math.abs(bp + c.proteina() * p - mp) / mp
                        + Math.abs(bg + c.gordura() * p - mg) / mg + Math.abs(bc + c.carboidrato() * p - mc) / mc;
                if (melhor == null || nota < melhor.nota()) melhor = new Opcao(c, p, nota);
            }
            opcoes.add(melhor);
        }
        opcoes.sort((a, b) -> Double.compare(a.nota(), b.nota()));
        List<Map<String, Object>> saida = new ArrayList<>();
        for (Opcao o : opcoes.subList(0, Math.min(3, opcoes.size()))) {
            GeradorPlano.Receita c = o.receita();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("receita", c.codigo());
            m.put("nomeReceita", c.nome());
            m.put("porcao", o.porcao());
            m.put("kcal", Math.round(c.kcal() * o.porcao()));
            m.put("proteina", Math.round(c.proteina() * o.porcao()));
            m.put("carboidrato", Math.round(c.carboidrato() * o.porcao()));
            m.put("gordura", Math.round(c.gordura() * o.porcao()));
            m.put("tempoMin", c.tempoMin());
            saida.add(m);
        }
        return saida;
    }

    // A troca gera uma nova versão do plano; a anterior fica como "substituido" (histórico preservado).
    @Transactional
    @SuppressWarnings("unchecked")
    public Map<String, Object> trocar(Long usuarioId, int semana, int dia, String refeicao, String receita) {
        Map<String, Object> escolhida = receita == null ? null : alternativas(usuarioId, semana, dia, refeicao).stream()
                .filter(a -> receita.equals(a.get("receita"))).findFirst().orElse(null);
        if (escolhida == null) {
            throw new RegraNegocioException("TROCA_INVALIDA", "Esta receita não pode substituir a refeição.",
                    HttpStatus.BAD_REQUEST);
        }
        Map<String, Object> snapshot = copiar(ativo(usuarioId).snapshot());
        Map<String, Map<String, Object>> detalhes = new HashMap<>();
        GeradorPlano.Receita nova = receitas(detalhes).stream().filter(r -> r.codigo().equals(receita))
                .findFirst().orElseThrow();
        Map<String, Object> semanaMapa = semana(snapshot, semana);
        Map<String, Object> diaMapa = dia(semanaMapa, dia);
        List<Map<String, Object>> itens = (List<Map<String, Object>>) diaMapa.get("itens");
        Map<String, Object> antigo = item(diaMapa, refeicao);
        double p = num(escolhida.get("porcao"));
        GeradorPlano.Item it = new GeradorPlano.Item(refeicao, (String) antigo.get("nomeRefeicao"), nova.codigo(),
                nova.nome(), p, nova.kcal() * p, nova.proteina() * p, nova.gordura() * p, nova.carboidrato() * p,
                nova.fibra() * p, nova.sodio() * p);
        itens.set(itens.indexOf(antigo), itemMapa(it, detalhes.get(nova.codigo())));
        totalizar(diaMapa);

        Map<String, Object> metas = (Map<String, Object>) snapshot.get("metas");
        Map<String, Object> validacao = (Map<String, Object>) semanaMapa.get("validacao");
        List<String> alertas = new ArrayList<>(((List<String>) validacao.get("alertas")).stream()
                .filter(a -> !a.startsWith("Dia " + dia + ":")).toList());
        alertas.addAll(alertasDia(dia, diaMapa, metas, perfil(usuarioId).path("peso_atual").asDouble()));
        validacao.put("alertas", alertas);
        List<Object> trocas = new ArrayList<>((List<Object>) snapshot.getOrDefault("trocas", List.of()));
        trocas.add(Map.of("semana", semana, "dia", dia, "refeicao", refeicao, "de", antigo.get("receita"),
                "para", receita, "em", relogio.instant().toString()));
        snapshot.put("trocas", trocas);
        salvar(usuarioId, snapshot, "ativo");
        return planoAtual(usuarioId, semana);
    }

    private static List<String> alertasDia(int dia, Map<String, Object> d, Map<String, Object> metas, double peso) {
        List<String> alertas = new ArrayList<>();
        double kcal = num(d.get("kcal"));
        double meta = num(metas.get("kcal"));
        double desvio = (kcal - meta) / meta;
        if (Math.abs(desvio) > 0.10) {
            alertas.add(String.format("Dia %d: %.0f kcal (%+.0f%% da meta).", dia, kcal, desvio * 100));
        }
        if (num(d.get("proteina")) < 1.2 * peso) {
            alertas.add(String.format("Dia %d: proteína %s g, abaixo de 1,2 g/kg.", dia, d.get("proteina")));
        }
        if (num(d.get("fibra")) < num(metas.get("fibraMinG"))) {
            alertas.add(String.format("Dia %d: fibra %s g, abaixo de 25 g.", dia, d.get("fibra")));
        }
        if (num(d.get("sodio")) > num(metas.get("sodioMaxMg"))) {
            alertas.add(String.format("Dia %d: sódio %s mg, acima de 2.000 mg.", dia, d.get("sodio")));
        }
        return alertas;
    }

    // ---------- plano de uma data (usado pelo diário e pelo painel) ----------

    @Transactional
    @SuppressWarnings("unchecked")
    public Map<String, Object> planoDoDia(Long usuarioId, LocalDate data) {
        Map<String, Object> plano;
        try {
            plano = planoAtual(usuarioId, null);
        } catch (RegraNegocioException ex) {
            return Map.of("itens", List.of());
        }
        Map<String, Object> saida = new LinkedHashMap<>();
        saida.put("metas", plano.get("metas"));
        LocalDate inicio = LocalDate.parse((String) plano.get("inicio"));
        long diferenca = ChronoUnit.DAYS.between(inicio, data);
        int total = ((Number) plano.get("totalSemanas")).intValue();
        if (diferenca < 0 || diferenca >= total * 7L || "revisao_necessaria".equals(plano.get("estado"))) {
            saida.put("itens", List.of());
            return saida;
        }
        int semana = (int) (diferenca / 7) + 1;
        int dia = (int) (diferenca % 7) + 1;
        Map<String, Object> semanaPlano = semana == ((Number) plano.get("semanaExibida")).intValue()
                ? plano : planoAtual(usuarioId, semana);
        Map<String, Object> d = ((List<Map<String, Object>>) semanaPlano.get("dias")).stream()
                .filter(x -> ((Number) x.get("dia")).intValue() == dia).findFirst().orElse(Map.of("itens", List.of()));
        saida.put("semana", semana);
        saida.put("dia", dia);
        saida.put("itens", d.get("itens"));
        return saida;
    }

    // ---------- apoio ----------

    // Monta a resposta para uma semana: dias com datas, alertas da semana e o "próximo plano".
    @SuppressWarnings("unchecked")
    private Map<String, Object> abrir(Map<String, Object> linha, Integer semanaPedida) {
        String publicId = (String) linha.get("public_id");
        Map<String, Object> snapshot = decifrar(linha, publicId);
        List<Map<String, Object>> semanas = (List<Map<String, Object>>) snapshot.get("semanas");
        if (semanas == null) {
            // Planos antigos (antes do CHG-025): uma única semana.
            Map<String, Object> unica = new LinkedHashMap<>();
            unica.put("semana", 1);
            unica.put("validacao", snapshot.get("validacao"));
            unica.put("dias", snapshot.get("dias"));
            semanas = List.of(unica);
            snapshot.put("totalSemanas", 1);
        }
        LocalDate inicio = LocalDate.parse((String) snapshot.getOrDefault("inicio", hoje().toString()));
        int total = semanas.size();
        long passados = ChronoUnit.DAYS.between(inicio, hoje());
        int corrente = (int) Math.max(1, Math.min(total, passados / 7 + 1));
        int exibida = semanaPedida == null ? corrente : Math.max(1, Math.min(total, semanaPedida));
        Map<String, Object> semana = semanas.get(exibida - 1);
        LocalDate inicioSemana = inicio.plusWeeks(exibida - 1L);

        List<Map<String, Object>> dias = new ArrayList<>();
        for (Map<String, Object> d : (List<Map<String, Object>>) semana.get("dias")) {
            Map<String, Object> copia = new LinkedHashMap<>(d);
            copia.put("data", inicioSemana.plusDays(((Number) d.get("dia")).longValue() - 1).toString());
            dias.add(copia);
        }

        Map<String, Object> saida = new LinkedHashMap<>();
        saida.put("plano", publicId);
        saida.put("estado", linha.get("estado"));
        saida.put("geradoEm", ((Timestamp) linha.get("gerado_em")).toInstant().toString());
        saida.put("aviso", snapshot.getOrDefault("aviso", ""));
        saida.put("versaoRegras", snapshot.get("versaoRegras"));
        saida.put("metas", snapshot.get("metas"));
        saida.put("observacoes", snapshot.getOrDefault("observacoes", List.of()));
        // A cada 3 semanas, convida a registrar peso e cintura e gerar um novo plano (ajuste pelas medições).
        saida.put("revisar", ChronoUnit.DAYS.between(inicio, hoje()) >= Acompanhamento.REVISAO_DIAS);
        saida.put("inicio", inicio.toString());
        saida.put("fimPlano", inicio.plusWeeks(total).minusDays(1).toString());
        saida.put("totalSemanas", total);
        saida.put("semanaCorrente", corrente);
        saida.put("semanaExibida", exibida);
        saida.put("inicioSemana", inicioSemana.toString());
        saida.put("fimSemana", inicioSemana.plusDays(6).toString());
        saida.put("validacao", semana.get("validacao"));
        saida.put("dias", "revisao_necessaria".equals(linha.get("estado")) ? List.of() : dias);
        saida.put("hoje", hoje().toString());
        if (exibida < total) {
            Map<String, Object> proxima = new LinkedHashMap<>();
            proxima.put("semana", exibida + 1);
            proxima.put("inicio", inicioSemana.plusWeeks(1).toString());
            proxima.put("fim", inicioSemana.plusWeeks(1).plusDays(6).toString());
            saida.put("proxima", proxima);
        }
        return saida;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> decifrar(Map<String, Object> linha, String publicId) {
        try {
            return json.readValue(cifra.decifrar((byte[]) linha.get("snapshot_cifrado"), "plano_alimentar", publicId),
                    LinkedHashMap.class);
        } catch (Exception ex) {
            throw new IllegalStateException("Plano armazenado ilegivel", ex);
        }
    }

    private record Ativo(String publicId, Map<String, Object> snapshot) {}

    @SuppressWarnings("unchecked")
    private Ativo ativo(Long usuarioId) {
        planoAtual(usuarioId, null);
        List<Map<String, Object>> linhas = jdbc.queryForList("SELECT public_id, estado, snapshot_cifrado "
                + "FROM plano_alimentar WHERE usuario_id = ? AND estado = 'ativo' ORDER BY id DESC LIMIT 1", usuarioId);
        if (linhas.isEmpty()) {
            throw new RegraNegocioException("PLANO_EM_REVISAO", "Seu plano está em revisão.", HttpStatus.CONFLICT);
        }
        String publicId = (String) linhas.get(0).get("public_id");
        Map<String, Object> snapshot = decifrar(linhas.get(0), publicId);
        if (snapshot.get("semanas") == null) {
            throw new RegraNegocioException("PLANO_ANTIGO", "Gere um novo plano para usar esta função.",
                    HttpStatus.CONFLICT);
        }
        return new Ativo(publicId, snapshot);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> semana(Map<String, Object> snapshot, int semana) {
        List<Map<String, Object>> semanas = (List<Map<String, Object>>) snapshot.get("semanas");
        if (semana < 1 || semana > semanas.size()) {
            throw new RegraNegocioException("SEMANA_INEXISTENTE", "Semana não encontrada.", HttpStatus.NOT_FOUND);
        }
        return semanas.get(semana - 1);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> dia(Map<String, Object> semana, int dia) {
        return ((List<Map<String, Object>>) semana.get("dias")).stream()
                .filter(d -> ((Number) d.get("dia")).intValue() == dia).findFirst()
                .orElseThrow(() -> new RegraNegocioException("DIA_INEXISTENTE", "Dia não encontrado.", HttpStatus.NOT_FOUND));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> item(Map<String, Object> dia, String refeicao) {
        return ((List<Map<String, Object>>) dia.get("itens")).stream()
                .filter(i -> refeicao.equals(i.get("refeicao"))).findFirst()
                .orElseThrow(() -> new RegraNegocioException("REFEICAO_INEXISTENTE", "Refeição não encontrada no plano.",
                        HttpStatus.NOT_FOUND));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> copiar(Map<String, Object> original) {
        try {
            return json.readValue(json.writeValueAsString(original), LinkedHashMap.class);
        } catch (Exception ex) {
            throw new IllegalStateException("Falha ao copiar plano", ex);
        }
    }

    private Map<String, Object> salvar(Long usuarioId, Map<String, Object> snapshot, String estado) {
        jdbc.update("UPDATE plano_alimentar SET estado = 'substituido' WHERE usuario_id = ? AND estado <> 'substituido'",
                usuarioId);
        String publicId = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO plano_alimentar (public_id, usuario_id, estado, versao_regras, modo_teste, "
                        + "snapshot_cifrado, gerado_em) VALUES (?, ?, ?, ?, ?, ?, ?)",
                publicId, usuarioId, estado, MotorMetas.VERSAO_REGRAS, !regrasValidadas,
                cifra.cifrar(escrever(snapshot), "plano_alimentar", publicId), Timestamp.from(relogio.instant()));
        return abrir(jdbc.queryForMap("SELECT public_id, estado, gerado_em, modo_teste, snapshot_cifrado "
                + "FROM plano_alimentar WHERE public_id = ?", publicId), null);
    }

    // Medições corporais (peso e cintura) registradas no Progresso, da mais antiga à mais recente.
    List<Acompanhamento.Medida> medidas(Long usuarioId) {
        List<Acompanhamento.Medida> saida = new ArrayList<>();
        jdbc.query("""
                SELECT public_id, data, dados_cifrados FROM registro_saude
                WHERE usuario_id = ? AND tipo = 'corpo' ORDER BY data, id
                """, rs -> {
            try {
                JsonNode d = json.readTree(cifra.decifrar(rs.getBytes(3), "registro_saude", rs.getString(1)));
                saida.add(new Acompanhamento.Medida(rs.getDate(2).toLocalDate(),
                        d.hasNonNull("pesoKg") ? d.get("pesoKg").asDouble() : null,
                        d.hasNonNull("cinturaCm") ? d.get("cinturaCm").asDouble() : null));
            } catch (Exception ex) {
                throw new IllegalStateException("Registro ilegivel", ex);
            }
        }, usuarioId);
        return saida;
    }

    // Nutrição por porção calculada dos ingredientes da TACO; só receitas com todos os ingredientes completos.
    private List<GeradorPlano.Receita> receitas(Map<String, Map<String, Object>> detalhes) {
        Map<String, List<Map<String, Object>>> ingredientes = new HashMap<>();
        jdbc.query("""
                SELECT r.codigo, a.descricao, g.nome, ri.quantidade_g, ri.medida_caseira
                FROM receita_ingrediente ri JOIN receita r ON r.id = ri.receita_id
                JOIN alimento a ON a.id = ri.alimento_id JOIN grupo_alimento g ON g.id = a.grupo_id
                ORDER BY r.codigo, ri.ordem
                """, rs -> {
            ingredientes.computeIfAbsent(rs.getString(1), k -> new ArrayList<>()).add(Map.of(
                    "alimento", rs.getString(2), "grupo", rs.getString(3),
                    "gramas", rs.getBigDecimal(4).doubleValue(), "medida", rs.getString(5)));
        });
        return jdbc.query("""
                SELECT r.codigo, r.nome, r.refeicoes, r.tempo_min, r.dificuldade, r.contem_carne, r.contem_peixe,
                       r.vegana, r.modo_preparo,
                       SUM(a.energia_kcal * ri.quantidade_g / 100) kcal, SUM(a.proteina_g * ri.quantidade_g / 100) prot,
                       SUM(a.lipideos_g * ri.quantidade_g / 100) gord, SUM(a.carboidrato_g * ri.quantidade_g / 100) carb,
                       SUM(a.fibra_g * ri.quantidade_g / 100) fibra, SUM(a.sodio_mg * ri.quantidade_g / 100) sodio,
                       (SELECT GROUP_CONCAT(DISTINCT aa.alergeno) FROM receita_ingrediente x
                          JOIN alimento_alergeno aa ON aa.alimento_id = x.alimento_id WHERE x.receita_id = r.id) alergenos
                FROM receita r JOIN receita_ingrediente ri ON ri.receita_id = r.id JOIN alimento a ON a.id = ri.alimento_id
                WHERE r.status <> 'inativa'
                GROUP BY r.id HAVING MIN(a.macros_completos) = 1
                """, (rs, i) -> {
            String codigo = rs.getString("codigo");
            String al = rs.getString("alergenos");
            Map<String, Object> det = new HashMap<>();
            det.put("tempoMin", rs.getInt("tempo_min"));
            det.put("modoPreparo", rs.getString("modo_preparo"));
            det.put("ingredientes", ingredientes.getOrDefault(codigo, List.of()));
            detalhes.put(codigo, det);
            return new GeradorPlano.Receita(codigo, rs.getString("nome"), Set.of(rs.getString("refeicoes").split(",")),
                    rs.getInt("tempo_min"), rs.getString("dificuldade"), rs.getBoolean("contem_carne"),
                    rs.getBoolean("contem_peixe"), rs.getBoolean("vegana"),
                    al == null ? Set.of() : Set.of(al.split(",")), rs.getDouble("kcal"), rs.getDouble("prot"),
                    rs.getDouble("gord"), rs.getDouble("carb"), rs.getDouble("fibra"), rs.getDouble("sodio"));
        });
    }

    static GeradorPlano.Restricoes restricoes(JsonNode r) {
        Set<String> alergenos = new HashSet<>();
        r.path("restricoes").forEach(v -> {
            switch (v.asText()) {
                case "gluten" -> alergenos.add("gluten");
                case "lactose" -> alergenos.add("lactose");
                case "ovos" -> alergenos.add("ovos");
                case "castanhas" -> alergenos.add("castanhas");
                // Conservador: "frutos do mar" exclui também peixes.
                case "frutos_mar" -> {
                    alergenos.add("frutos_mar");
                    alergenos.add("peixe");
                }
                default -> { }
            }
        });
        int tempo = switch (r.path("tempo_cozinhar").asText()) {
            case "menos_30" -> 30;
            case "30_60" -> 60;
            case "sem_tempo" -> 15;
            default -> 999;
        };
        return new GeradorPlano.Restricoes(alergenos, r.path("tipo_alimentacao").asText(), tempo,
                "iniciante".equals(r.path("habilidade_culinaria").asText()));
    }

    // Objetivo do quiz v2 (por caminho); null nos perfis do quiz v1, que decidem pela meta de peso.
    static String objetivo(JsonNode r) {
        if (!r.has("atividade_fisica")) {
            return null;
        }
        String o = r.path("academia".equals(r.path("atividade_fisica").asText()) ? "objetivo_academia" : "objetivo_geral").asText("");
        return o.isEmpty() ? null : o;
    }

    // Nível de atividade (PROPOSTO, a validar): academia pelos dias de treino (+1 nível com cardio),
    // caminhada pela frequência; quem não treina, pelo esforço do dia a dia; quiz v1 pela resposta direta.
    static String nivelAtividade(JsonNode r) {
        List<String> niveis = List.of("sedentario", "leve", "moderado", "intenso", "muito_intenso");
        return switch (r.path("atividade_fisica").asText("")) {
            case "academia" -> {
                int n = switch (r.path("treino_dias").asText("")) {
                    case "6_7" -> 3;
                    case "4_5" -> 2;
                    default -> 1;
                };
                yield niveis.get(Math.min(4, n + ("sim".equals(r.path("faz_cardio").asText()) ? 1 : 0)));
            }
            case "caminhada" -> "5_mais".equals(r.path("caminhada_frequencia").asText()) ? "moderado" : "leve";
            default -> r.path("nivel_atividade").asText("sedentario");
        };
    }

    public JsonNode perfil(Long usuarioId) {
        List<byte[]> linhas = jdbc.queryForList("SELECT respostas_cifradas FROM perfil_nutricional WHERE usuario_id = ?",
                byte[].class, usuarioId);
        if (linhas.isEmpty()) {
            return null;
        }
        try {
            return json.readTree(cifra.decifrar(linhas.get(0), "perfil_nutricional", "usuario:" + usuarioId));
        } catch (Exception ex) {
            return null;
        }
    }

    private LocalDate hoje() {
        return LocalDate.now(relogio.withZone(FUSO));
    }

    private static double num(Object o) {
        return o == null ? 0 : ((Number) o).doubleValue();
    }

    private String escrever(Object valor) {
        try {
            return json.writeValueAsString(valor);
        } catch (Exception ex) {
            throw new IllegalStateException("Falha ao serializar plano", ex);
        }
    }
}
