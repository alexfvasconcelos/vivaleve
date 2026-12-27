package com.vivaleve.nutricao;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vivaleve.compartilhado.crypto.AesGcmCipher;
import com.vivaleve.compartilhado.web.ApiExceptionHandler.RegraNegocioException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Diário alimentar, métricas diárias e progresso (CHG-022). Conteúdo cifrado por registro; nutrição
// calculada no servidor e congelada no momento do registro.
@Service
public class DiarioService {
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    static final Set<String> REFEICOES = Set.of("cafe", "lanche_manha", "almoco", "lanche", "jantar", "outro");
    // Sem opção de culpa (linguagem de acolhimento).
    static final Set<String> SENTIMENTOS = Set.of("satisfeito", "com_fome", "cheio_demais", "bem_disposto");

    private final JdbcTemplate jdbc;
    private final AesGcmCipher cifra;
    private final ObjectMapper json;
    private final Clock relogio;
    private final PlanoService planos;

    public DiarioService(JdbcTemplate jdbc, AesGcmCipher cifra, ObjectMapper json, Clock relogio, PlanoService planos) {
        this.jdbc = jdbc;
        this.cifra = cifra;
        this.json = json;
        this.relogio = relogio;
        this.planos = planos;
    }

    public record RefeicaoRequest(String data, String refeicao, String origem, Integer alimento, Double gramas,
                                  String sentimento) {}

    public record MetricasRequest(String data, Integer aguaMl, Double sonoHoras, Integer passos) {}

    public record CorpoRequest(String data, Double pesoKg, Double cinturaCm, Double quadrilCm, Double toraxCm,
                               Double bracoCm, Double coxaCm) {}

    // ---------- diário ----------

    @Transactional
    public Map<String, Object> dia(Long usuarioId, String dataTexto) {
        LocalDate data = data(dataTexto);
        Map<String, Object> plano = planos.planoDoDia(usuarioId, data);
        List<Map<String, Object>> refeicoes = new ArrayList<>();
        Map<String, Object> metricas = new LinkedHashMap<>();
        double kcal = 0, proteina = 0, gordura = 0, carboidrato = 0;
        for (Map<String, Object> r : registros(usuarioId, data, data)) {
            @SuppressWarnings("unchecked")
            Map<String, Object> dados = (Map<String, Object>) r.get("dados");
            switch ((String) r.get("tipo")) {
                case "refeicao" -> {
                    Map<String, Object> m = new LinkedHashMap<>(dados);
                    m.put("id", r.get("id"));
                    refeicoes.add(m);
                    kcal += num(dados.get("kcal"));
                    proteina += num(dados.get("proteina"));
                    gordura += num(dados.get("gordura"));
                    carboidrato += num(dados.get("carboidrato"));
                }
                case "agua" -> metricas.put("aguaMl", dados.get("ml"));
                case "sono" -> metricas.put("sonoHoras", dados.get("horas"));
                case "passos" -> metricas.put("passos", dados.get("quantidade"));
                default -> { }
            }
        }
        Map<String, Object> saida = new LinkedHashMap<>();
        saida.put("data", data.toString());
        saida.put("hoje", hoje().toString());
        saida.put("metas", plano.get("metas"));
        saida.put("diaPlano", plano.get("dia"));
        saida.put("refeicoesPlano", plano.get("itens"));
        saida.put("registros", refeicoes);
        saida.put("totais", Map.of("kcal", Math.round(kcal), "proteina", Math.round(proteina),
                "gordura", Math.round(gordura), "carboidrato", Math.round(carboidrato)));
        saida.put("metricas", metricas);
        return saida;
    }

    @Transactional
    public Map<String, Object> registrarRefeicao(Long usuarioId, RefeicaoRequest req) {
        if (req == null || !REFEICOES.contains(req.refeicao())) {
            throw invalido("Refeição inválida");
        }
        if (req.sentimento() != null && !req.sentimento().isBlank() && !SENTIMENTOS.contains(req.sentimento())) {
            throw invalido("Opção inválida");
        }
        LocalDate data = data(req.data());
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("refeicao", req.refeicao());
        if ("plano".equals(req.origem())) {
            Object itens = planos.planoDoDia(usuarioId, data).get("itens");
            Map<?, ?> item = ((List<?>) itens).stream().map(o -> (Map<?, ?>) o)
                    .filter(i -> req.refeicao().equals(i.get("refeicao"))).findFirst()
                    .orElseThrow(() -> invalido("Esta refeição não está no plano do dia"));
            dados.put("origem", "plano");
            dados.put("descricao", item.get("nomeReceita"));
            dados.put("quantidade", porcaoTexto(num(item.get("porcao"))));
            for (String campo : List.of("kcal", "proteina", "gordura", "carboidrato", "fibra")) {
                dados.put(campo, Math.round(num(item.get(campo))));
            }
        } else if ("alimento".equals(req.origem())) {
            if (req.alimento() == null || req.gramas() == null || req.gramas() < 1 || req.gramas() > 2000) {
                throw invalido("Informe o alimento e a quantidade (1 a 2.000 g)");
            }
            List<Map<String, Object>> achados = jdbc.queryForList("""
                    SELECT descricao, energia_kcal, proteina_g, lipideos_g, carboidrato_g, fibra_g FROM alimento
                    WHERE codigo_fonte = ? AND macros_completos AND ativo
                    """, req.alimento());
            if (achados.isEmpty()) {
                throw invalido("Alimento não encontrado ou sem dados completos");
            }
            Map<String, Object> a = achados.get(0);
            double f = req.gramas() / 100.0;
            dados.put("origem", "alimento");
            dados.put("alimento", req.alimento());
            dados.put("gramas", Math.round(req.gramas()));
            dados.put("descricao", a.get("descricao"));
            dados.put("quantidade", Math.round(req.gramas()) + " g");
            dados.put("kcal", Math.round(num(a.get("energia_kcal")) * f));
            dados.put("proteina", Math.round(num(a.get("proteina_g")) * f));
            dados.put("gordura", Math.round(num(a.get("lipideos_g")) * f));
            dados.put("carboidrato", Math.round(num(a.get("carboidrato_g")) * f));
            dados.put("fibra", Math.round(num(a.get("fibra_g")) * f));
        } else {
            throw invalido("Origem inválida");
        }
        if (req.sentimento() != null && !req.sentimento().isBlank()) {
            dados.put("sentimento", req.sentimento());
        }
        inserir(usuarioId, "refeicao", data, dados);
        return dia(usuarioId, data.toString());
    }

    public record EdicaoRequest(String refeicao, Double gramas, String sentimento) {}

    // Edita um registro: refeição e sentimento sempre; quantidade só em alimento avulso (recalcula a nutrição).
    @Transactional
    @SuppressWarnings("unchecked")
    public Map<String, Object> editar(Long usuarioId, String publicId, EdicaoRequest req) {
        List<Map<String, Object>> linhas = jdbc.queryForList(
                "SELECT data, dados_cifrados FROM registro_saude WHERE public_id = ? AND usuario_id = ? AND tipo = 'refeicao'",
                publicId, usuarioId);
        if (linhas.isEmpty()) {
            throw new RegraNegocioException("REGISTRO_INEXISTENTE", "Registro não encontrado", HttpStatus.NOT_FOUND);
        }
        Map<String, Object> dados;
        try {
            dados = json.readValue(cifra.decifrar((byte[]) linhas.get(0).get("dados_cifrados"), "registro_saude", publicId),
                    LinkedHashMap.class);
        } catch (Exception ex) {
            throw new IllegalStateException("Registro ilegivel", ex);
        }
        if (req == null) {
            throw invalido("Dados inválidos");
        }
        if (req.refeicao() != null) {
            if (!REFEICOES.contains(req.refeicao())) throw invalido("Refeição inválida");
            dados.put("refeicao", req.refeicao());
        }
        if (req.sentimento() != null) {
            if (req.sentimento().isBlank()) dados.remove("sentimento");
            else if (!SENTIMENTOS.contains(req.sentimento())) throw invalido("Opção inválida");
            else dados.put("sentimento", req.sentimento());
        }
        if (req.gramas() != null) {
            if (!"alimento".equals(dados.get("origem")) || dados.get("alimento") == null) {
                throw invalido("A quantidade só pode ser alterada em alimentos registrados avulsos. Remova e registre de novo.");
            }
            if (req.gramas() < 1 || req.gramas() > 2000) throw invalido("Quantidade de 1 a 2.000 g");
            Map<String, Object> a = jdbc.queryForMap("SELECT energia_kcal, proteina_g, lipideos_g, carboidrato_g, fibra_g "
                    + "FROM alimento WHERE codigo_fonte = ? AND macros_completos", ((Number) dados.get("alimento")).intValue());
            double f = req.gramas() / 100.0;
            dados.put("gramas", Math.round(req.gramas()));
            dados.put("quantidade", Math.round(req.gramas()) + " g");
            dados.put("kcal", Math.round(num(a.get("energia_kcal")) * f));
            dados.put("proteina", Math.round(num(a.get("proteina_g")) * f));
            dados.put("gordura", Math.round(num(a.get("lipideos_g")) * f));
            dados.put("carboidrato", Math.round(num(a.get("carboidrato_g")) * f));
            dados.put("fibra", Math.round(num(a.get("fibra_g")) * f));
        }
        try {
            jdbc.update("UPDATE registro_saude SET dados_cifrados = ?, atualizado_em = ? WHERE public_id = ?",
                    cifra.cifrar(json.writeValueAsString(dados), "registro_saude", publicId),
                    Timestamp.from(relogio.instant()), publicId);
        } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
            throw new IllegalStateException("Falha ao serializar registro", ex);
        }
        return dia(usuarioId, ((Date) linhas.get(0).get("data")).toLocalDate().toString());
    }

    @Transactional
    public Map<String, Object> remover(Long usuarioId, String publicId) {
        List<Date> datas = jdbc.queryForList("SELECT data FROM registro_saude WHERE public_id = ? AND usuario_id = ?",
                Date.class, publicId, usuarioId);
        if (datas.isEmpty()) {
            throw new RegraNegocioException("REGISTRO_INEXISTENTE", "Registro não encontrado", HttpStatus.NOT_FOUND);
        }
        jdbc.update("DELETE FROM registro_saude WHERE public_id = ? AND usuario_id = ?", publicId, usuarioId);
        return dia(usuarioId, datas.get(0).toLocalDate().toString());
    }

    @Transactional
    public Map<String, Object> salvarMetricas(Long usuarioId, MetricasRequest req) {
        if (req == null) {
            throw invalido("Dados inválidos");
        }
        LocalDate data = data(req.data());
        // O formulário envia os três campos: valor = grava/altera; vazio (null) = remove o registro do dia.
        if (req.aguaMl() != null) faixa(req.aguaMl(), 0, 10000, "Água");
        if (req.sonoHoras() != null) faixa(req.sonoHoras(), 0, 24, "Sono");
        if (req.passos() != null) faixa(req.passos(), 0, 100000, "Passos");
        gravarOuRemover(usuarioId, "agua", data, req.aguaMl() == null ? null : Map.of("ml", req.aguaMl()));
        gravarOuRemover(usuarioId, "sono", data, req.sonoHoras() == null ? null : Map.of("horas", req.sonoHoras()));
        gravarOuRemover(usuarioId, "passos", data, req.passos() == null ? null : Map.of("quantidade", req.passos()));
        return dia(usuarioId, data.toString());
    }

    // ---------- progresso ----------

    @Transactional
    public Map<String, Object> progresso(Long usuarioId) {
        JsonNode perfil = planos.perfil(usuarioId);
        double altura = perfil == null ? 0 : perfil.path("altura").asDouble();
        List<Map<String, Object>> pontos = new ArrayList<>();
        for (Map<String, Object> r : registros(usuarioId, hoje().minusYears(5), hoje())) {
            if (!"corpo".equals(r.get("tipo"))) {
                continue;
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> dados = (Map<String, Object>) r.get("dados");
            Map<String, Object> p = new LinkedHashMap<>(dados);
            p.put("data", r.get("data"));
            if (altura > 0 && dados.get("pesoKg") != null) {
                p.put("imc", BigDecimal.valueOf(num(dados.get("pesoKg")) / Math.pow(altura / 100, 2))
                        .setScale(1, RoundingMode.HALF_UP));
            }
            pontos.add(p);
        }
        Map<String, Object> saida = new LinkedHashMap<>();
        saida.put("pontos", pontos);
        if (perfil != null) {
            saida.put("pesoInicialKg", perfil.path("peso_atual").asDouble());
            saida.put("metaKg", perfil.path("peso_desejado").asDouble());
            saida.put("alturaCm", altura);
        }
        saida.put("hoje", hoje().toString());
        saida.put("dias", ultimosDias(usuarioId, 7));
        Object metas = planos.planoDoDia(usuarioId, hoje()).get("metas");
        if (metas instanceof Map<?, ?> m && m.get("kcal") != null) {
            saida.put("metaKcal", m.get("kcal"));
            if (m.get("estrategia") != null) {
                saida.put("ritmo", Acompanhamento.ritmo((String) m.get("estrategia"), planos.medidas(usuarioId), hoje()));
            }
        }
        double pesoAtual = pontos.isEmpty() ? (perfil == null ? 0 : perfil.path("peso_atual").asDouble())
                : num(pontos.get(pontos.size() - 1).get("pesoKg"));
        if (pesoAtual > 0) {
            // Regra proposta (pendente de validação): 35 ml por kg.
            saida.put("metaAguaMl", Math.round(pesoAtual * 35 / 50.0) * 50);
        }
        return saida;
    }

    // Totais por dia (calorias registradas, água, sono e passos) dos últimos n dias, do mais antigo ao mais novo.
    private List<Map<String, Object>> ultimosDias(Long usuarioId, int n) {
        LocalDate fim = hoje();
        LocalDate inicio = fim.minusDays(n - 1L);
        Map<String, Map<String, Object>> porDia = new LinkedHashMap<>();
        for (LocalDate d = inicio; !d.isAfter(fim); d = d.plusDays(1)) {
            Map<String, Object> dia = new LinkedHashMap<>();
            dia.put("data", d.toString());
            dia.put("kcal", 0L);
            porDia.put(d.toString(), dia);
        }
        for (Map<String, Object> r : registros(usuarioId, inicio, fim)) {
            Map<String, Object> dia = porDia.get((String) r.get("data"));
            @SuppressWarnings("unchecked")
            Map<String, Object> dados = (Map<String, Object>) r.get("dados");
            switch ((String) r.get("tipo")) {
                case "refeicao" -> dia.put("kcal", ((Number) dia.get("kcal")).longValue() + Math.round(num(dados.get("kcal"))));
                case "agua" -> dia.put("aguaMl", dados.get("ml"));
                case "sono" -> dia.put("sonoHoras", dados.get("horas"));
                case "passos" -> dia.put("passos", dados.get("quantidade"));
                default -> { }
            }
        }
        return new ArrayList<>(porDia.values());
    }

    @Transactional
    public Map<String, Object> registrarCorpo(Long usuarioId, CorpoRequest req) {
        if (req == null || req.pesoKg() == null) {
            throw invalido("Informe o peso");
        }
        faixa(req.pesoKg(), 30, 300, "Peso");
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("pesoKg", BigDecimal.valueOf(req.pesoKg()).setScale(1, RoundingMode.HALF_UP));
        if (req.cinturaCm() != null) {
            faixa(req.cinturaCm(), 40, 250, "Cintura");
            dados.put("cinturaCm", BigDecimal.valueOf(req.cinturaCm()).setScale(1, RoundingMode.HALF_UP));
        }
        if (req.quadrilCm() != null) {
            faixa(req.quadrilCm(), 40, 250, "Quadril");
            dados.put("quadrilCm", BigDecimal.valueOf(req.quadrilCm()).setScale(1, RoundingMode.HALF_UP));
        }
        if (req.toraxCm() != null) {
            faixa(req.toraxCm(), 50, 200, "Tórax");
            dados.put("toraxCm", BigDecimal.valueOf(req.toraxCm()).setScale(1, RoundingMode.HALF_UP));
        }
        if (req.bracoCm() != null) {
            faixa(req.bracoCm(), 15, 80, "Braço");
            dados.put("bracoCm", BigDecimal.valueOf(req.bracoCm()).setScale(1, RoundingMode.HALF_UP));
        }
        if (req.coxaCm() != null) {
            faixa(req.coxaCm(), 25, 120, "Coxa");
            dados.put("coxaCm", BigDecimal.valueOf(req.coxaCm()).setScale(1, RoundingMode.HALF_UP));
        }
        substituir(usuarioId, "corpo", data(req.data()), dados);
        return progresso(usuarioId);
    }

    // Remove a medição corporal de uma data (registro feito por engano).
    @Transactional
    public Map<String, Object> removerCorpo(Long usuarioId, String dataTexto) {
        LocalDate data = data(dataTexto);
        int removidos = jdbc.update("DELETE FROM registro_saude WHERE usuario_id = ? AND tipo = 'corpo' AND data = ?",
                usuarioId, Date.valueOf(data));
        if (removidos == 0) {
            throw new RegraNegocioException("REGISTRO_INEXISTENTE", "Registro não encontrado", HttpStatus.NOT_FOUND);
        }
        return progresso(usuarioId);
    }

    // ---------- busca de alimentos (TACO) ----------

    public List<Map<String, Object>> buscarAlimentos(String termo) {
        if (termo == null || termo.trim().length() < 2) {
            return List.of();
        }
        String filtro = "%" + termo.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        return jdbc.queryForList("""
                SELECT codigo_fonte AS codigo, descricao, ROUND(energia_kcal) AS kcal100g FROM alimento
                WHERE descricao LIKE ? AND macros_completos AND ativo ORDER BY LENGTH(descricao), descricao LIMIT 20
                """, filtro);
    }

    // ---------- apoio ----------

    private List<Map<String, Object>> registros(Long usuarioId, LocalDate de, LocalDate ate) {
        List<Map<String, Object>> saida = new ArrayList<>();
        jdbc.query("""
                SELECT public_id, tipo, data, dados_cifrados FROM registro_saude
                WHERE usuario_id = ? AND data BETWEEN ? AND ? ORDER BY data, id
                """, rs -> {
            String publicId = rs.getString(1);
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("id", publicId);
            r.put("tipo", rs.getString(2));
            r.put("data", rs.getDate(3).toLocalDate().toString());
            try {
                r.put("dados", json.readValue(cifra.decifrar(rs.getBytes(4), "registro_saude", publicId), LinkedHashMap.class));
            } catch (Exception ex) {
                throw new IllegalStateException("Registro ilegivel", ex);
            }
            saida.add(r);
        }, usuarioId, Date.valueOf(de), Date.valueOf(ate));
        return saida;
    }

    private void inserir(Long usuarioId, String tipo, LocalDate data, Map<String, ?> dados) {
        String publicId = UUID.randomUUID().toString();
        Timestamp agora = Timestamp.from(relogio.instant());
        try {
            jdbc.update("INSERT INTO registro_saude (public_id, usuario_id, tipo, data, dados_cifrados, criado_em, atualizado_em) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?)", publicId, usuarioId, tipo, Date.valueOf(data),
                    cifra.cifrar(json.writeValueAsString(dados), "registro_saude", publicId), agora, agora);
        } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
            throw new IllegalStateException("Falha ao serializar registro", ex);
        }
    }

    private void gravarOuRemover(Long usuarioId, String tipo, LocalDate data, Map<String, ?> dados) {
        if (dados == null) {
            jdbc.update("DELETE FROM registro_saude WHERE usuario_id = ? AND tipo = ? AND data = ?", usuarioId, tipo,
                    Date.valueOf(data));
        } else {
            substituir(usuarioId, tipo, data, dados);
        }
    }

    // Métricas e medidas: um registro por tipo e dia.
    private void substituir(Long usuarioId, String tipo, LocalDate data, Map<String, ?> dados) {
        jdbc.update("DELETE FROM registro_saude WHERE usuario_id = ? AND tipo = ? AND data = ?", usuarioId, tipo,
                Date.valueOf(data));
        inserir(usuarioId, tipo, data, dados);
    }

    private LocalDate data(String texto) {
        LocalDate data;
        try {
            data = texto == null || texto.isBlank() ? hoje() : LocalDate.parse(texto);
        } catch (Exception ex) {
            throw invalido("Data inválida");
        }
        if (data.isAfter(hoje()) || data.isBefore(hoje().minusYears(1))) {
            throw invalido("A data deve estar entre hoje e um ano atrás");
        }
        return data;
    }

    private LocalDate hoje() {
        return LocalDate.now(relogio.withZone(FUSO));
    }

    private static void faixa(double valor, double min, double max, String nome) {
        if (valor < min || valor > max) {
            throw invalido(nome + " fora da faixa permitida");
        }
    }

    private static double num(Object o) {
        return o == null ? 0 : ((Number) o).doubleValue();
    }

    private static String porcaoTexto(double p) {
        return p == 1 ? "1 porção" : String.valueOf(p).replace('.', ',').replace(",0", "") + " porções";
    }

    private static RegraNegocioException invalido(String mensagem) {
        return new RegraNegocioException("DADOS_INVALIDOS", mensagem, HttpStatus.BAD_REQUEST);
    }
}
