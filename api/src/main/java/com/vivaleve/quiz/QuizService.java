package com.vivaleve.quiz;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.vivaleve.compartilhado.crypto.AesGcmCipher;
import com.vivaleve.compartilhado.crypto.TokenDigester;
import com.vivaleve.compartilhado.web.ApiExceptionHandler.RegraNegocioException;
import com.vivaleve.identidade.servico.ConsentimentoService;
import com.vivaleve.identidade.servico.TokenDerivacaoService;
import com.vivaleve.identidade.servico.ValidacaoIdentidade;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Quiz público (06 §9). Sem conta: a sessão é identificada por um token em cookie próprio.
@Service
public class QuizService {
    static final String CONSENTIMENTO_SAUDE = "dados_saude";
    static final int IDADE_MINIMA = 18;
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final String CIFRA_CONTEXTO = "quiz_resposta";

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final AesGcmCipher cifra;
    private final TokenDigester digester;
    private final TokenDerivacaoService derivacao;
    private final ConsentimentoService consentimentos;
    private final Clock relogio;
    private final Duration retencao;

    public QuizService(JdbcTemplate jdbc, ObjectMapper json, AesGcmCipher cifra, TokenDigester digester,
                       TokenDerivacaoService derivacao, ConsentimentoService consentimentos, Clock relogio,
                       @Value("${vivaleve.quiz.retencao-dias:7}") int retencaoDias) {
        this.jdbc = jdbc;
        this.json = json;
        this.cifra = cifra;
        this.digester = digester;
        this.derivacao = derivacao;
        this.consentimentos = consentimentos;
        this.relogio = relogio;
        this.retencao = Duration.ofDays(retencaoDias);
    }

    public record Opcao(String codigo, String texto, boolean exclusiva) {}

    public record Pergunta(long id, String codigo, String bloco, String texto, String ajuda, String tipo,
                           boolean obrigatoria, boolean dadoSaude, BigDecimal minimo, BigDecimal maximo,
                           String unidade, String condicaoPergunta, String condicaoOperador,
                           String condicaoValor, List<Opcao> opcoes) {}

    public record Estrutura(long versaoId, int versao, List<Pergunta> perguntas) {}

    record Sessao(long id, String publicId, long versaoId, String estado, String consentimentoPublicId) {}

    // ---------- estrutura ----------

    @Transactional(readOnly = true)
    public Estrutura estrutura() {
        Map<String, Object> versao = jdbc.queryForMap(
                "SELECT id, versao FROM quiz_versao WHERE codigo = 'principal' ORDER BY versao DESC LIMIT 1");
        long versaoId = ((Number) versao.get("id")).longValue();
        return new Estrutura(versaoId, ((Number) versao.get("versao")).intValue(), perguntas(versaoId));
    }

    private List<Pergunta> perguntas(long versaoId) {
        Map<Long, List<Opcao>> opcoes = new LinkedHashMap<>();
        jdbc.query("""
                SELECT o.quiz_pergunta_id, o.codigo, o.texto, o.exclusiva FROM quiz_opcao o
                JOIN quiz_pergunta p ON p.id = o.quiz_pergunta_id
                WHERE p.quiz_versao_id = ? ORDER BY o.quiz_pergunta_id, o.ordem
                """, rs -> {
            opcoes.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>())
                    .add(new Opcao(rs.getString(2), rs.getString(3), rs.getBoolean(4)));
        }, versaoId);
        return jdbc.query("""
                SELECT id, codigo, bloco, texto, ajuda, tipo, obrigatoria, dado_saude, minimo, maximo, unidade,
                       condicao_pergunta, condicao_operador, condicao_valor
                FROM quiz_pergunta WHERE quiz_versao_id = ? ORDER BY ordem
                """, (rs, i) -> new Pergunta(rs.getLong("id"), rs.getString("codigo"), rs.getString("bloco"),
                rs.getString("texto"), rs.getString("ajuda"), rs.getString("tipo"), rs.getBoolean("obrigatoria"),
                rs.getBoolean("dado_saude"), rs.getBigDecimal("minimo"), rs.getBigDecimal("maximo"),
                rs.getString("unidade"), rs.getString("condicao_pergunta"), rs.getString("condicao_operador"),
                rs.getString("condicao_valor"), opcoes.getOrDefault(rs.getLong("id"), List.of())), versaoId);
    }

    // ---------- sessão ----------

    @Transactional
    public String criarSessao() {
        String token = digester.gerarToken();
        Instant agora = relogio.instant();
        jdbc.update("""
                INSERT INTO quiz_sessao (public_id, token_hash, quiz_versao_id, estado, criado_em, atualizado_em, expira_em)
                VALUES (?, ?, ?, 'em_andamento', ?, ?, ?)
                """, UUID.randomUUID().toString(), digester.hash(token), estrutura().versaoId(),
                Timestamp.from(agora), Timestamp.from(agora), Timestamp.from(agora.plus(retencao)));
        contar("quiz_iniciado");
        jdbc.update("""
                INSERT INTO quiz_navegacao (quiz_sessao_id, etapa, exibida, visualizada_em, ultima_em)
                SELECT id, 'inicio', TRUE, ?, ? FROM quiz_sessao WHERE token_hash = ?
                """, Timestamp.from(agora), Timestamp.from(agora), digester.hash(token));
        return token;
    }

    Sessao sessao(String token) {
        if (token == null || token.isBlank()) {
            throw semSessao();
        }
        List<Sessao> achadas = jdbc.query("""
                SELECT id, public_id, quiz_versao_id, estado, consentimento_saude_public_id
                FROM quiz_sessao WHERE token_hash = ? AND expira_em > ?
                """, (rs, i) -> new Sessao(rs.getLong(1), rs.getString(2), rs.getLong(3), rs.getString(4),
                rs.getString(5)), digester.hash(token), Timestamp.from(relogio.instant()));
        if (achadas.isEmpty()) {
            throw semSessao();
        }
        return achadas.get(0);
    }

    // Estado atual: respostas, próxima etapa e IMC (quando altura e peso existem).
    @Transactional(readOnly = true)
    public Map<String, Object> estado(String token) {
        Sessao s = sessao(token);
        List<Pergunta> perguntas = perguntas(s.versaoId());
        Map<String, JsonNode> respostas = respostas(s);
        Map<String, Object> saida = new LinkedHashMap<>();
        saida.put("estado", s.estado());
        saida.put("sessaoPublicId", s.publicId());
        saida.put("consentimentoSaude", s.consentimentoPublicId() != null);
        Map<String, Object> valores = new LinkedHashMap<>();
        respostas.forEach((codigo, valor) -> valores.put(codigo, json.convertValue(valor, Object.class)));
        saida.put("respostas", valores);
        saida.put("proxima", proxima(s, perguntas, respostas));
        BigDecimal imc = imc(respostas);
        if (imc != null) {
            saida.put("imc", imc);
        }
        saida.put("leadRegistrado", Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT COUNT(*) > 0 FROM quiz_lead WHERE quiz_sessao_id = ?", Boolean.class, s.id())));
        return saida;
    }

    // Próxima etapa: primeira pergunta visível sem resposta; antes da 1ª de saúde, o consentimento.
    private String proxima(Sessao s, List<Pergunta> perguntas, Map<String, JsonNode> respostas) {
        if (!"em_andamento".equals(s.estado())) {
            return "fim";
        }
        for (Pergunta p : perguntas) {
            if (!visivel(p, respostas) || respostas.containsKey(p.codigo())) {
                continue;
            }
            if (p.dadoSaude() && s.consentimentoPublicId() == null) {
                return "consentimento_saude";
            }
            return p.codigo();
        }
        return "email";
    }

    private boolean visivel(Pergunta p, Map<String, JsonNode> respostas) {
        if (p.condicaoPergunta() == null) {
            return true;
        }
        JsonNode valor = respostas.get(p.condicaoPergunta());
        if (valor == null) {
            return false;
        }
        boolean contem = valor.isArray()
                ? valorEmLista((ArrayNode) valor, p.condicaoValor())
                : p.condicaoValor().equals(valor.asText());
        return "diferente".equals(p.condicaoOperador()) != contem;
    }

    private boolean valorEmLista(ArrayNode lista, String valor) {
        for (JsonNode item : lista) {
            if (valor.equals(item.asText())) {
                return true;
            }
        }
        return false;
    }

    // ---------- respostas ----------

    // Retorna "menor" quando a data de nascimento indica menos de 18 anos: a sessão é apagada.
    @Transactional
    public String responder(String token, String codigo, JsonNode valor) {
        Sessao s = sessao(token);
        exigirEmAndamento(s);
        Pergunta p = perguntas(s.versaoId()).stream().filter(x -> x.codigo().equals(codigo)).findFirst()
                .orElseThrow(() -> invalido("Pergunta inexistente"));
        if (p.dadoSaude() && s.consentimentoPublicId() == null) {
            throw new RegraNegocioException("CONSENTIMENTO_NECESSARIO",
                    "Consentimento para dados de saude necessario", HttpStatus.CONFLICT);
        }
        JsonNode normalizado = validar(p, valor);
        if ("peso_desejado".equals(codigo)) {
            Map<String, JsonNode> respostas = respostas(s);
            JsonNode ativ = respostas.get("atividade_fisica");
            JsonNode obj = ativ == null ? null
                    : respostas.get("academia".equals(ativ.asText()) ? "objetivo_academia" : "objetivo_geral");
            JsonNode atual = respostas.get("peso_atual");
            if (obj != null && atual != null) {
                conferirMetaPeso(obj.asText(), atual.asDouble(), normalizado.asDouble());
            }
        }
        if ("data_nascimento".equals(codigo) && idade(LocalDate.parse(normalizado.asText())) < IDADE_MINIMA) {
            apagar(s.id());
            contar("encerrado_menor_idade");
            return "menor";
        }
        byte[] cifrado = cifra.cifrar(escrever(normalizado), CIFRA_CONTEXTO, s.publicId() + ":" + codigo);
        Timestamp agora = Timestamp.from(relogio.instant());
        int linhas = jdbc.update("""
                INSERT INTO quiz_resposta (quiz_sessao_id, quiz_pergunta_id, valor_cifrado, atualizado_em)
                VALUES (?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE valor_cifrado = VALUES(valor_cifrado), atualizado_em = VALUES(atualizado_em)
                """, s.id(), p.id(), cifrado, agora);
        if (linhas == 1) {
            // 1 = primeira resposta desta pergunta na sessão (2 = alteração): conta uma vez por sessão.
            contar("etapa:" + codigo);
        }
        jdbc.update("UPDATE quiz_sessao SET atualizado_em = ? WHERE id = ?", agora, s.id());
        registrarRespostaNavegacao(s.id(), codigo);
        return "ok";
    }

    // Peso desejado coerente com o objetivo escolhido (CHG-040). Tolerância de 3 kg para manter/recomposição.
    public static void conferirMetaPeso(String objetivo, double atual, double desejado) {
        String erro = switch (objetivo == null ? "" : objetivo) {
            case "perder_peso" -> desejado >= atual ? "Para perder peso, o peso desejado deve ser menor que o atual." : null;
            case "definir" -> desejado > atual ? "Para definir, o peso desejado deve ser igual ou menor que o atual." : null;
            case "ganhar_peso" -> desejado <= atual ? "Para ganhar peso, o peso desejado deve ser maior que o atual." : null;
            case "manter", "ganhar_massa" -> Math.abs(desejado - atual) > 3
                    ? "Para o seu objetivo, o peso desejado deve ficar perto do atual (até 3 kg de diferença)." : null;
            default -> null;
        };
        if (erro != null) {
            throw new RegraNegocioException("META_INCOERENTE", erro + " Ajuste o peso ou volte e mude o objetivo.",
                    HttpStatus.BAD_REQUEST);
        }
    }

    JsonNode validar(Pergunta p, JsonNode valor) {
        if (valor == null || valor.isNull()) {
            if (p.obrigatoria()) {
                throw invalido("Resposta obrigatoria");
            }
            return json.nullNode();
        }
        Set<String> validas = new HashSet<>();
        Set<String> exclusivas = new HashSet<>();
        for (Opcao o : p.opcoes()) {
            validas.add(o.codigo());
            if (o.exclusiva()) {
                exclusivas.add(o.codigo());
            }
        }
        switch (p.tipo()) {
            case "unica" -> {
                if (!valor.isTextual() || !validas.contains(valor.asText())) {
                    throw invalido("Opcao invalida");
                }
                return valor;
            }
            case "multipla" -> {
                if (!valor.isArray() || valor.isEmpty() || valor.size() > validas.size()) {
                    throw invalido("Selecione ao menos uma opcao");
                }
                Set<String> escolhidas = new HashSet<>();
                for (JsonNode item : valor) {
                    if (!item.isTextual() || !validas.contains(item.asText()) || !escolhidas.add(item.asText())) {
                        throw invalido("Opcao invalida");
                    }
                }
                if (escolhidas.size() > 1 && escolhidas.stream().anyMatch(exclusivas::contains)) {
                    throw invalido("Opcao exclusiva nao pode ser combinada");
                }
                return valor;
            }
            case "escala", "numero" -> {
                if (!valor.isNumber() || ("escala".equals(p.tipo()) && !valor.isIntegralNumber())) {
                    throw invalido("Numero invalido");
                }
                BigDecimal numero = valor.decimalValue();
                if ((p.minimo() != null && numero.compareTo(p.minimo()) < 0)
                        || (p.maximo() != null && numero.compareTo(p.maximo()) > 0)) {
                    throw invalido("Valor fora da faixa permitida");
                }
                return json.getNodeFactory().numberNode(numero.setScale(1, RoundingMode.HALF_UP).stripTrailingZeros());
            }
            case "data" -> {
                LocalDate data;
                try {
                    data = LocalDate.parse(valor.asText());
                } catch (DateTimeParseException ex) {
                    throw invalido("Data invalida");
                }
                LocalDate hoje = LocalDate.now(relogio.withZone(FUSO));
                boolean nascimento = "data_nascimento".equals(p.codigo());
                if (nascimento && (data.isAfter(hoje) || data.isBefore(hoje.minusYears(120)))) {
                    throw invalido("Data de nascimento invalida");
                }
                if (!nascimento && (data.isBefore(hoje) || data.isAfter(hoje.plusYears(3)))) {
                    throw invalido("Data invalida");
                }
                return json.getNodeFactory().textNode(data.toString());
            }
            default -> throw invalido("Tipo de pergunta desconhecido");
        }
    }

    int idade(LocalDate nascimento) {
        return Period.between(nascimento, LocalDate.now(relogio.withZone(FUSO))).getYears();
    }

    // ---------- consentimento, e-mail, conclusão ----------

    @Transactional
    public void consentimentoSaude(String token, boolean aceito, String ip) {
        Sessao s = sessao(token);
        exigirEmAndamento(s);
        var texto = consentimentos.versaoAtual(CONSENTIMENTO_SAUDE);
        var evento = consentimentos.registrar(texto.getId(), aceito, null, s.publicId(), ip, "app");
        registrarRespostaNavegacao(s.id(), "consentimento_saude");
        if (aceito) {
            jdbc.update("UPDATE quiz_sessao SET consentimento_saude_public_id = ?, atualizado_em = ? WHERE id = ?",
                    evento.getPublicId(), Timestamp.from(relogio.instant()), s.id());
            contar("consentimento_saude:aceito");
        } else {
            // Sem consentimento: encerra e descarta as respostas gerais (06 §9.3).
            jdbc.update("DELETE FROM quiz_resposta WHERE quiz_sessao_id = ?", s.id());
            contar("consentimento_saude:recusado");
            jdbc.update("UPDATE quiz_sessao SET estado = 'encerrada_sem_consentimento', atualizado_em = ? WHERE id = ?",
                    Timestamp.from(relogio.instant()), s.id());
        }
    }

    @Transactional
    public void registrarEmail(String token, String email, boolean aceitaMarketing) {
        Sessao s = sessao(token);
        exigirEmAndamento(s);
        String normalizado = ValidacaoIdentidade.normalizarEmail(email);
        jdbc.update("""
                INSERT INTO quiz_lead (quiz_sessao_id, email_cifrado, email_indice, aceita_marketing, criado_em)
                VALUES (?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE email_cifrado = VALUES(email_cifrado), email_indice = VALUES(email_indice),
                  aceita_marketing = VALUES(aceita_marketing)
                """, s.id(), cifra.cifrar(normalizado, "quiz_lead", s.publicId()),
                derivacao.gerar("quiz_lead_email", normalizado, ""), aceitaMarketing,
                Timestamp.from(relogio.instant()));
    }

    @Transactional
    public void concluir(String token) {
        Sessao s = sessao(token);
        exigirEmAndamento(s);
        if (!"email".equals(proxima(s, perguntas(s.versaoId()), respostas(s)))) {
            throw invalido("Ainda ha perguntas sem resposta");
        }
        if (!Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT COUNT(*) > 0 FROM quiz_lead WHERE quiz_sessao_id = ?", Boolean.class, s.id()))) {
            throw invalido("Informe o e-mail");
        }
        contar("quiz_concluido");
        registrarRespostaNavegacao(s.id(), "email");
        jdbc.update("UPDATE quiz_sessao SET estado = 'concluida', atualizado_em = ? WHERE id = ?",
                Timestamp.from(relogio.instant()), s.id());
    }

    // Retenção (06 §9.6-3, CHG-009): tudo do quiz é apagado após o prazo, haja e-mail ou não.
    @Scheduled(fixedDelay = 3_600_000, initialDelay = 60_000)
    public void apagarExpiradas() {
        jdbc.update("DELETE FROM quiz_sessao WHERE expira_em <= ?", Timestamp.from(relogio.instant()));
    }

    // ---------- apoio ----------

    // Eventos técnicos: nunca recebem a opção escolhida, texto digitado, IP ou e-mail.
    @Transactional
    public void registrarNavegacao(String token, String etapa, String tipo) {
        if (!Set.of("visualizacao", "clique").contains(tipo == null ? "" : tipo)
                || etapa == null || etapa.length() > 80) {
            throw invalido("Evento de navegacao invalido");
        }
        Sessao s = sessao(token);
        String atual = String.valueOf(estado(token).get("proxima"));
        boolean incentivo = Set.of("incentivo:sexo_calculo", "incentivo:refeicoes_dia", "incentivo:altura").contains(etapa)
                && etapa.equals("incentivo:" + atual);
        boolean respondida = Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT COUNT(*) > 0 FROM quiz_resposta r JOIN quiz_pergunta p ON p.id = r.quiz_pergunta_id
                WHERE r.quiz_sessao_id = ? AND p.codigo = ?
                """, Boolean.class, s.id(), etapa));
        boolean oferta = "oferta".equals(etapa) && "concluida".equals(s.estado());
        if (!etapa.equals(atual) && !incentivo && !respondida && !oferta) {
            throw invalido("Etapa de navegacao invalida para esta sessao");
        }
        Timestamp agora = Timestamp.from(relogio.instant());
        jdbc.update("""
                INSERT INTO quiz_navegacao (quiz_sessao_id, etapa, exibida, visualizada_em, ultima_em, cliques)
                VALUES (?, ?, TRUE, ?, ?, ?)
                ON DUPLICATE KEY UPDATE exibida = TRUE,
                  ultima_em = IF(respondida_em IS NULL, VALUES(ultima_em), ultima_em),
                  cliques = LEAST(cliques + VALUES(cliques), 1000)
                """, s.id(), etapa, agora, agora, "clique".equals(tipo) ? 1 : 0);
        jdbc.update("UPDATE quiz_sessao SET atualizado_em = ? WHERE id = ?", agora, s.id());
    }

    private void registrarRespostaNavegacao(long sessaoId, String etapa) {
        Timestamp agora = Timestamp.from(relogio.instant());
        jdbc.update("""
                INSERT INTO quiz_navegacao (quiz_sessao_id, etapa, visualizada_em, ultima_em, respondida_em)
                VALUES (?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE ultima_em = VALUES(ultima_em),
                  respondida_em = COALESCE(respondida_em, VALUES(respondida_em))
                """, sessaoId, etapa, agora, agora, agora);
    }

    // Janela móvel das sessões retidas. Abandono é uma inferência reversível por inatividade.
    @Transactional(readOnly = true)
    public Map<String, Object> navegacao() {
        Timestamp desde = Timestamp.from(relogio.instant().minus(Duration.ofDays(7)));
        Timestamp inativa = Timestamp.from(relogio.instant().minus(Duration.ofMinutes(30)));
        List<Map<String, Object>> sessoes = jdbc.queryForList("""
                SELECT s.id, s.estado, s.atualizado_em,
                  (SELECT n.etapa FROM quiz_navegacao n WHERE n.quiz_sessao_id = s.id
                   ORDER BY n.ultima_em DESC, n.etapa DESC LIMIT 1) AS ultima_etapa
                FROM quiz_sessao s WHERE s.criado_em >= ?
                  AND EXISTS (SELECT 1 FROM quiz_navegacao n WHERE n.quiz_sessao_id = s.id)
                """, desde);
        Map<String, Long> paradas = new LinkedHashMap<>();
        long concluidas = 0, abandonadas = 0, ativas = 0, encerradas = 0;
        for (Map<String, Object> s : sessoes) {
            String estado = String.valueOf(s.get("estado"));
            if ("concluida".equals(estado)) concluidas++;
            else if (!"em_andamento".equals(estado)) encerradas++;
            else if (!((Timestamp) s.get("atualizado_em")).after(inativa)) {
                abandonadas++;
                paradas.merge(String.valueOf(s.get("ultima_etapa")), 1L, Long::sum);
            } else ativas++;
        }
        Map<String, String> nomes = new LinkedHashMap<>();
        nomes.put("inicio", "Início do quiz");
        for (Pergunta p : estrutura().perguntas()) {
            if (Set.of("sexo_calculo", "refeicoes_dia", "altura").contains(p.codigo()))
                nomes.put("incentivo:" + p.codigo(), "Transição: " + p.bloco());
            nomes.put(p.codigo(), p.texto());
        }
        nomes.put("consentimento_saude", "Consentimento de saúde");
        nomes.put("email", "Informar e-mail");
        nomes.put("oferta", "Oferta após concluir");
        List<Map<String, Object>> etapas = jdbc.queryForList("""
                SELECT n.etapa, SUM(n.exibida) AS visualizacoes, SUM(n.cliques > 0) AS com_clique,
                  SUM(n.respondida_em IS NOT NULL) AS respostas,
                  AVG(CASE WHEN n.exibida AND n.respondida_em > n.visualizada_em
                    THEN TIMESTAMPDIFF(SECOND, n.visualizada_em, n.respondida_em) END) AS segundos_medios
                FROM quiz_navegacao n JOIN quiz_sessao s ON s.id = n.quiz_sessao_id
                WHERE s.criado_em >= ? GROUP BY n.etapa
                """, desde);
        Map<String, Map<String, Object>> porEtapa = new LinkedHashMap<>();
        for (Map<String, Object> e : etapas) porEtapa.put(String.valueOf(e.get("etapa")), e);
        List<Map<String, Object>> linhas = new ArrayList<>();
        // Inclui códigos de versões antigas sem misturá-los com as perguntas novas.
        for (String codigo : porEtapa.keySet()) nomes.putIfAbsent(codigo, "Etapa anterior: " + codigo);
        nomes.forEach((codigo, descricao) -> {
            Map<String, Object> linha = new LinkedHashMap<>();
            linha.putAll(porEtapa.getOrDefault(codigo, Map.of("visualizacoes", 0, "com_clique", 0, "respostas", 0)));
            linha.put("etapa", codigo);
            linha.put("descricao", descricao);
            linha.put("abandonos", paradas.getOrDefault(codigo, 0L));
            linhas.add(linha);
        });
        return Map.of("iniciadas", sessoes.size(), "concluidas", concluidas, "abandonadas", abandonadas,
                "ativas", ativas, "encerradas", encerradas, "inatividadeMinutos", 30, "etapas", linhas);
    }

    // ---------- validação reutilizada pela edição do perfil (CHG-027) ----------

    // Valida um valor com as mesmas regras da pergunta do quiz (opções, faixas, tipo).
    public JsonNode validarResposta(long versaoId, String codigo, JsonNode valor) {
        Pergunta p = perguntas(versaoId).stream().filter(x -> x.codigo().equals(codigo)).findFirst()
                .orElseThrow(() -> invalido("Campo inexistente: " + codigo));
        return validar(p, valor);
    }

    // Opções das perguntas editáveis, para montar o formulário do perfil.
    public Map<String, Object> opcoes(long versaoId, List<String> codigos) {
        Map<String, Object> saida = new LinkedHashMap<>();
        for (Pergunta p : perguntas(versaoId)) {
            if (codigos.contains(p.codigo())) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("texto", p.texto());
                m.put("tipo", p.tipo());
                m.put("minimo", p.minimo());
                m.put("maximo", p.maximo());
                m.put("unidade", p.unidade());
                m.put("opcoes", p.opcoes());
                saida.put(p.codigo(), m);
            }
        }
        return saida;
    }

    // ---------- integração com o checkout (CHG-018) ----------

    // Sessão concluída deste navegador, se houver (para ligar à assinatura).
    @Transactional(readOnly = true)
    public String sessaoConcluida(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        List<String> ids = jdbc.queryForList("SELECT public_id FROM quiz_sessao WHERE token_hash = ? AND estado = 'concluida' "
                + "AND expira_em > ?", String.class, digester.hash(token), Timestamp.from(relogio.instant()));
        return ids.isEmpty() ? null : ids.get(0);
    }

    // Pagamento pendente (boleto leva até 3 dias): garante mais um prazo de retenção a partir de agora.
    @Transactional
    public void prorrogar(String publicId) {
        Timestamp limite = Timestamp.from(relogio.instant().plus(retencao));
        jdbc.update("UPDATE quiz_sessao SET expira_em = GREATEST(expira_em, ?) WHERE public_id = ?", limite, publicId);
    }

    public record Transferencia(long versaoId, String respostasJson, String consentimentoPublicId) {}

    // Lê as respostas para guardar no perfil de quem assinou; null se a sessão já não existe.
    @Transactional(readOnly = true)
    public Transferencia lerParaPerfil(String publicId) {
        List<Sessao> achadas = jdbc.query("""
                SELECT id, public_id, quiz_versao_id, estado, consentimento_saude_public_id
                FROM quiz_sessao WHERE public_id = ?
                """, (rs, i) -> new Sessao(rs.getLong(1), rs.getString(2), rs.getLong(3), rs.getString(4),
                rs.getString(5)), publicId);
        if (achadas.isEmpty()) {
            return null;
        }
        Sessao s = achadas.get(0);
        return new Transferencia(s.versaoId(), escrever(json.valueToTree(respostas(s))), s.consentimentoPublicId());
    }

    // Depois de copiado para o perfil, a sessão anônima não é mais necessária.
    @Transactional
    public void apagarSessao(String publicId) {
        jdbc.update("DELETE FROM quiz_sessao WHERE public_id = ?", publicId);
    }

    private Map<String, JsonNode> respostas(Sessao s) {
        Map<String, JsonNode> mapa = new LinkedHashMap<>();
        jdbc.query("""
                SELECT p.codigo, r.valor_cifrado FROM quiz_resposta r
                JOIN quiz_pergunta p ON p.id = r.quiz_pergunta_id
                WHERE r.quiz_sessao_id = ? ORDER BY p.ordem
                """, rs -> {
            String codigo = rs.getString(1);
            String claro = cifra.decifrar(rs.getBytes(2), CIFRA_CONTEXTO, s.publicId() + ":" + codigo);
            mapa.put(codigo, ler(claro));
        }, s.id());
        return mapa;
    }

    private BigDecimal imc(Map<String, JsonNode> respostas) {
        JsonNode altura = respostas.get("altura");
        JsonNode peso = respostas.get("peso_atual");
        if (altura == null || peso == null) {
            return null;
        }
        BigDecimal metros = altura.decimalValue().divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP);
        return peso.decimalValue().divide(metros.multiply(metros), 1, RoundingMode.HALF_UP);
    }

    // Funil anônimo: só contadores agregados, sem sessão, IP ou resposta (CHG-012).
    void contar(String chave) {
        jdbc.update("INSERT INTO quiz_contador (chave, valor) VALUES (?, 1) ON DUPLICATE KEY UPDATE valor = valor + 1",
                chave);
    }

    // Funil na ordem do quiz: quantas sessões chegaram a responder cada etapa.
    @Transactional(readOnly = true)
    public List<Map<String, Object>> funil() {
        Map<String, Long> contadores = new LinkedHashMap<>();
        jdbc.query("SELECT chave, valor FROM quiz_contador", rs -> {
            contadores.put(rs.getString(1), rs.getLong(2));
        });
        List<Map<String, Object>> linhas = new ArrayList<>();
        linhas.add(linha("quiz_iniciado", "Quiz iniciado", contadores));
        for (Pergunta p : estrutura().perguntas()) {
            if ("altura".equals(p.codigo())) {
                linhas.add(linha("consentimento_saude:aceito", "Consentimento de saúde aceito", contadores));
                linhas.add(linha("consentimento_saude:recusado", "Consentimento de saúde recusado", contadores));
            }
            linhas.add(linha("etapa:" + p.codigo(), p.texto(), contadores));
        }
        linhas.add(linha("encerrado_menor_idade", "Encerrado por idade", contadores));
        linhas.add(linha("quiz_concluido", "E-mail enviado e quiz concluído", contadores));
        for (String evento : List.of("oferta_vista", "assinar_clicado")) {
            linhas.add(linha("oferta:" + evento, evento.equals("oferta_vista") ? "Oferta vista" : "Clicou em Assinar",
                    contadores));
        }
        return linhas;
    }

    private static Map<String, Object> linha(String chave, String descricao, Map<String, Long> contadores) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("chave", chave);
        m.put("descricao", descricao);
        m.put("total", contadores.getOrDefault(chave, 0L));
        return m;
    }

    private void apagar(long sessaoId) {
        jdbc.update("DELETE FROM quiz_sessao WHERE id = ?", sessaoId);
    }

    private void exigirEmAndamento(Sessao s) {
        if (!"em_andamento".equals(s.estado())) {
            throw new RegraNegocioException("QUIZ_ENCERRADO", "Este quiz ja foi encerrado", HttpStatus.CONFLICT);
        }
    }

    private String escrever(JsonNode valor) {
        try {
            return json.writeValueAsString(valor);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Falha ao serializar resposta", ex);
        }
    }

    private JsonNode ler(String texto) {
        try {
            return json.readTree(texto);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Resposta armazenada invalida", ex);
        }
    }

    private static RegraNegocioException semSessao() {
        return new RegraNegocioException("QUIZ_SEM_SESSAO", "Sessao do quiz inexistente ou expirada",
                HttpStatus.NOT_FOUND);
    }

    private static RegraNegocioException invalido(String mensagem) {
        return new RegraNegocioException("RESPOSTA_INVALIDA", mensagem, HttpStatus.BAD_REQUEST);
    }
}
