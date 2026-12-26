package com.vivaleve.nutricao;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.vivaleve.compartilhado.crypto.AesGcmCipher;
import com.vivaleve.compartilhado.web.ApiExceptionHandler.RegraNegocioException;
import com.vivaleve.identidade.servico.ContaService;
import com.vivaleve.quiz.QuizService;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Edição do perfil pelo assinante (CHG-027). Validação igual à do quiz; mudança que afeta o plano
// (peso, meta, altura, atividade, refeições, dieta, restrições, tempo, habilidade) refaz o plano na hora.
@Service
public class PerfilService {
    static final List<String> EDITAVEIS = List.of("peso_atual", "peso_desejado", "altura", "nivel_atividade",
            "refeicoes_dia", "tipo_alimentacao", "restricoes", "tempo_cozinhar", "habilidade_culinaria",
            "atividade_fisica", "treino_dias", "treino_horario", "faz_cardio", "caminhada_frequencia",
            "objetivo_academia", "objetivo_geral");

    private final JdbcTemplate jdbc;
    private final AesGcmCipher cifra;
    private final ObjectMapper json;
    private final Clock relogio;
    private final QuizService quiz;
    private final PlanoService planos;
    private final ContaService contas;

    public PerfilService(JdbcTemplate jdbc, AesGcmCipher cifra, ObjectMapper json, Clock relogio, QuizService quiz,
                         PlanoService planos, ContaService contas) {
        this.jdbc = jdbc;
        this.cifra = cifra;
        this.json = json;
        this.relogio = relogio;
        this.quiz = quiz;
        this.planos = planos;
        this.contas = contas;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> obter(Long usuarioId) {
        JsonNode r = planos.perfil(usuarioId);
        if (r == null) {
            throw new RegraNegocioException("PERFIL_AUSENTE", "Perfil nutricional não encontrado.", HttpStatus.NOT_FOUND);
        }
        Map<String, Object> valores = new LinkedHashMap<>();
        for (String c : EDITAVEIS) {
            valores.put(c, json.convertValue(r.get(c), Object.class));
        }
        List<String> nomes = jdbc.queryForList("SELECT nome FROM perfil_usuario WHERE usuario_id = ?", String.class, usuarioId);
        Map<String, Object> saida = new LinkedHashMap<>();
        saida.put("nome", nomes.isEmpty() ? null : nomes.get(0));
        saida.put("valores", valores);
        // Campos da versão do quiz respondida; os que só existem na versão atual (ex.: atividade física) vêm dela.
        Map<String, Object> campos = new LinkedHashMap<>(quiz.opcoes(quiz.estrutura().versaoId(), EDITAVEIS));
        campos.putAll(quiz.opcoes(versao(usuarioId), EDITAVEIS));
        saida.put("campos", campos);
        return saida;
    }

    @Transactional
    public Map<String, Object> alterar(Long usuarioId, String nome, Map<String, JsonNode> alteracoes, String ip) {
        JsonNode atual = planos.perfil(usuarioId);
        if (atual == null) {
            throw new RegraNegocioException("PERFIL_AUSENTE", "Perfil nutricional não encontrado.", HttpStatus.NOT_FOUND);
        }
        long versao = versao(usuarioId);
        ObjectNode novo = atual.deepCopy();
        boolean mudouPlano = false;
        for (Map.Entry<String, JsonNode> e : (alteracoes == null ? Map.<String, JsonNode>of() : alteracoes).entrySet()) {
            if (!EDITAVEIS.contains(e.getKey())) {
                throw new RegraNegocioException("CAMPO_NAO_EDITAVEL", "Campo não pode ser alterado: " + e.getKey(),
                        HttpStatus.BAD_REQUEST);
            }
            long v = quiz.opcoes(versao, List.of(e.getKey())).isEmpty() ? quiz.estrutura().versaoId() : versao;
            JsonNode valido = quiz.validarResposta(v, e.getKey(), e.getValue());
            if (!valido.equals(atual.get(e.getKey()))) {
                novo.set(e.getKey(), valido);
                mudouPlano = true;
            }
        }
        if (mudouPlano) {
            String objetivo = PlanoService.objetivo(novo);
            if (objetivo != null) {
                QuizService.conferirMetaPeso(objetivo, novo.path("peso_atual").asDouble(), novo.path("peso_desejado").asDouble());
            }
        }
        if (nome != null && !nome.isBlank()) {
            contas.atualizarPerfil(usuarioId, nome, ip);
        }
        if (mudouPlano) {
            try {
                jdbc.update("UPDATE perfil_nutricional SET respostas_cifradas = ?, origem = 'assinante', atualizado_em = ? "
                                + "WHERE usuario_id = ?", cifra.cifrar(json.writeValueAsString(novo), "perfil_nutricional",
                                "usuario:" + usuarioId), Timestamp.from(relogio.instant()), usuarioId);
            } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
                throw new IllegalStateException("Falha ao serializar perfil", ex);
            }
            planos.gerar(usuarioId);
        }
        Map<String, Object> saida = obter(usuarioId);
        saida.put("planoRefeito", mudouPlano);
        return saida;
    }

    private long versao(Long usuarioId) {
        return jdbc.queryForObject("SELECT quiz_versao_id FROM perfil_nutricional WHERE usuario_id = ?", Long.class, usuarioId);
    }
}
