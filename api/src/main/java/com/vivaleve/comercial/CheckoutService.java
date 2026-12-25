package com.vivaleve.comercial;

import com.vivaleve.compartilhado.crypto.AesGcmCipher;
import com.vivaleve.compartilhado.crypto.TokenDigester;
import com.vivaleve.compartilhado.web.ApiExceptionHandler.RegraNegocioException;
import com.vivaleve.identidade.servico.Autorizacoes;
import com.vivaleve.identidade.servico.ConsentimentoService;
import com.vivaleve.quiz.QuizService;
import com.vivaleve.identidade.servico.ContaService;
import com.vivaleve.identidade.servico.TokenDerivacaoService;
import com.vivaleve.identidade.servico.ValidacaoIdentidade;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Checkout e ciclo da primeira cobrança (CHG-013). Preço sempre do banco (plano_comercial);
// processamento de confirmação idempotente e sem regressão de estado.
@Service
public class CheckoutService {
    private static final Logger log = LoggerFactory.getLogger(CheckoutService.class);
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final Duration INTERVALO_CONSULTA = Duration.ofSeconds(5);
    private static final Set<String> CONFIRMADOS = Set.of("RECEIVED", "CONFIRMED", "RECEIVED_IN_CASH");
    private static final Set<String> ESTORNADOS = Set.of("REFUNDED", "REFUND_REQUESTED", "REFUND_IN_PROGRESS",
            "CHARGEBACK_REQUESTED", "CHARGEBACK_DISPUTE", "AWAITING_CHARGEBACK_REVERSAL");

    private final JdbcTemplate jdbc;
    private final AsaasCliente asaas;
    private final AesGcmCipher cifra;
    private final TokenDigester digester;
    private final TokenDerivacaoService derivacao;
    private final ContaService contas;
    private final Clock relogio;
    private final QuizService quiz;
    private final ConsentimentoService consentimentos;
    private final boolean exibirLinkAtivacao;

    public CheckoutService(JdbcTemplate jdbc, AsaasCliente asaas, AesGcmCipher cifra, TokenDigester digester,
                           TokenDerivacaoService derivacao, ContaService contas, Clock relogio,
                           QuizService quiz, ConsentimentoService consentimentos,
                           @Value("${vivaleve.checkout.exibir-link-ativacao:false}") boolean exibirLinkAtivacao,
                           Environment ambiente) {
        this.jdbc = jdbc;
        this.asaas = asaas;
        this.cifra = cifra;
        this.digester = digester;
        this.derivacao = derivacao;
        this.contas = contas;
        this.relogio = relogio;
        this.quiz = quiz;
        this.consentimentos = consentimentos;
        this.exibirLinkAtivacao = exibirLinkAtivacao;
        // Sem SMTP em desenvolvimento, o link de ativação é mostrado na tela; nunca em hml/prod.
        if (exibirLinkAtivacao && ambiente.acceptsProfiles(Profiles.of("prod", "hml"))) {
            throw new IllegalStateException("Exibir link de ativacao e proibido em prod/hml");
        }
    }

    record Plano(String codigo, int versao, String nome, int meses, int precoCentavos) {}

    // ---------- checkout ----------

    @Transactional
    public Map<String, Object> iniciar(String token, String planoCodigo, String nome, String email, String cpf,
                                       String quizSessaoPublicId) {
        String emailNormalizado = ValidacaoIdentidade.normalizarEmail(email);
        String nomeValido = ValidacaoIdentidade.validarNome(nome);
        String cpfValido = Cpf.validar(cpf);
        Plano plano = plano(planoCodigo);
        String emailIndice = derivacao.gerar("assinatura_email", emailNormalizado, "");
        Integer ativas = jdbc.queryForObject(
                "SELECT COUNT(*) FROM assinatura WHERE email_indice = ? AND estado = 'ativa'", Integer.class,
                emailIndice);
        if (ativas != null && ativas > 0) {
            throw new RegraNegocioException("JA_ASSINANTE", "Este e-mail ja tem uma assinatura ativa. Entre na sua conta.",
                    HttpStatus.CONFLICT);
        }
        String publicId = UUID.randomUUID().toString();
        Instant agora = relogio.instant();
        jdbc.update("""
                INSERT INTO assinatura (public_id, checkout_token_hash, plano_codigo, plano_versao, meses, preco_centavos,
                  estado, nome_cifrado, email_cifrado, email_indice, cpf_cifrado, quiz_sessao_public_id, criado_em, atualizado_em)
                VALUES (?, ?, ?, ?, ?, ?, 'aguardando_pagamento', ?, ?, ?, ?, ?, ?, ?)
                """, publicId, digester.hash(token), plano.codigo(), plano.versao(), plano.meses(), plano.precoCentavos(),
                cifra.cifrar(nomeValido, "assinatura", publicId + ":nome"),
                cifra.cifrar(emailNormalizado, "assinatura", publicId + ":email"), emailIndice,
                cifra.cifrar(cpfValido, "assinatura", publicId + ":cpf"), quizSessaoPublicId,
                Timestamp.from(agora), Timestamp.from(agora));
        long id = jdbc.queryForObject("SELECT id FROM assinatura WHERE public_id = ?", Long.class, publicId);
        historico(id, null, "aguardando_pagamento", "checkout_iniciado");
        if (quizSessaoPublicId != null) {
            quiz.prorrogar(quizSessaoPublicId);
        }

        try {
            String cliente = asaas.criarCliente(nomeValido, cpfValido, emailNormalizado, publicId);
            String assinaturaProvedor = asaas.criarAssinatura(cliente, BigDecimal.valueOf(plano.precoCentavos(), 2),
                    ciclo(plano.meses()), LocalDate.now(relogio.withZone(FUSO)), "Vivaleve - Plano " + plano.nome(),
                    publicId);
            AsaasCliente.Cobranca c = asaas.primeiraCobranca(assinaturaProvedor);
            jdbc.update("UPDATE assinatura SET provedor_cliente_id = ?, provedor_assinatura_id = ? WHERE id = ?",
                    cliente, assinaturaProvedor, id);
            jdbc.update("""
                    INSERT INTO pagamento (assinatura_id, provedor_pagamento_id, valor_centavos, estado, status_provedor,
                      forma, vencimento, link_fatura, consultado_em, criado_em, atualizado_em)
                    VALUES (?, ?, ?, 'pendente', ?, ?, ?, ?, ?, ?, ?)
                    """, id, c.id(), plano.precoCentavos(), c.status(), c.forma(),
                    c.vencimento() == null ? null : java.sql.Date.valueOf(c.vencimento()), c.linkFatura(),
                    Timestamp.from(agora), Timestamp.from(agora), Timestamp.from(agora));
            aplicar(c.id(), c.status(), "consulta", null);
        } catch (AsaasCliente.FalhaProvedor ex) {
            log.warn("Falha no checkout Asaas assinatura={}: {}", publicId, ex.getMessage());
            jdbc.update("UPDATE assinatura SET estado = 'falha_checkout', atualizado_em = ? WHERE id = ?",
                    Timestamp.from(relogio.instant()), id);
            historico(id, "aguardando_pagamento", "falha_checkout", "falha_provedor");
            throw new RegraNegocioException("PAGAMENTO_INDISPONIVEL",
                    "Nao foi possivel iniciar o pagamento agora. Tente novamente em instantes.",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
        return status(token);
    }

    // ---------- status (consulta ativa: não depende só do webhook) ----------

    @Transactional
    public Map<String, Object> status(String token) {
        Map<String, Object> a = assinaturaPorToken(token);
        long id = ((Number) a.get("id")).longValue();
        List<Map<String, Object>> pagamentos = jdbc.queryForList(
                "SELECT provedor_pagamento_id, estado, link_fatura, valor_centavos, vencimento, consultado_em "
                        + "FROM pagamento WHERE assinatura_id = ? ORDER BY id DESC LIMIT 1", id);
        Map<String, Object> p = pagamentos.isEmpty() ? null : pagamentos.get(0);
        if (p != null && "pendente".equals(p.get("estado")) && asaas.configurado()) {
            Timestamp consultado = (Timestamp) p.get("consultado_em");
            if (consultado == null || consultado.toInstant().plus(INTERVALO_CONSULTA).isBefore(relogio.instant())) {
                String cobranca = (String) p.get("provedor_pagamento_id");
                try {
                    aplicar(cobranca, asaas.consultarCobranca(cobranca).status(), "consulta", null);
                } catch (AsaasCliente.FalhaProvedor ex) {
                    log.warn("Consulta ao Asaas falhou cobranca={}: {}", cobranca, ex.getMessage());
                }
                jdbc.update("UPDATE pagamento SET consultado_em = ? WHERE provedor_pagamento_id = ?",
                        Timestamp.from(relogio.instant()), cobranca);
                a = assinaturaPorToken(token);
                p = jdbc.queryForList("SELECT provedor_pagamento_id, estado, link_fatura, valor_centavos, vencimento "
                        + "FROM pagamento WHERE assinatura_id = ? ORDER BY id DESC LIMIT 1", id).get(0);
            }
        }
        Map<String, Object> saida = new LinkedHashMap<>();
        saida.put("assinatura", a.get("public_id"));
        saida.put("estado", a.get("estado"));
        saida.put("plano", a.get("plano_codigo"));
        saida.put("precoCentavos", a.get("preco_centavos"));
        saida.put("meses", a.get("meses"));
        saida.put("simulado", asaas.simulado());
        if (p != null) {
            saida.put("pagamento", p.get("estado"));
            saida.put("linkPagamento", p.get("link_fatura"));
            saida.put("vencimento", p.get("vencimento") == null ? null : p.get("vencimento").toString());
        }
        if ("ativa".equals(a.get("estado")) && exibirLinkAtivacao && a.get("token_ativacao_dev") != null) {
            saida.put("linkAtivacaoDev", "/ativar?token=" + a.get("token_ativacao_dev"));
        }
        return saida;
    }

    // Só com pagamento simulado (dev): confirma a primeira cobrança pelo mesmo caminho do webhook/consulta.
    @Transactional
    public Map<String, Object> simularConfirmacao(String token) {
        if (!asaas.simulado()) {
            throw new RegraNegocioException("NAO_DISPONIVEL", "Recurso indisponivel", HttpStatus.NOT_FOUND);
        }
        long id = ((Number) assinaturaPorToken(token).get("id")).longValue();
        List<String> cobrancas = jdbc.queryForList(
                "SELECT provedor_pagamento_id FROM pagamento WHERE assinatura_id = ? ORDER BY id DESC LIMIT 1",
                String.class, id);
        if (!cobrancas.isEmpty()) {
            aplicar(cobrancas.get(0), "CONFIRMED", "consulta", null);
        }
        return status(token);
    }

    // ---------- processamento idempotente (consulta e webhook) ----------

    // Mapeia o status do Asaas para o estado interno e aplica sem regressão:
    // pagamento confirmado nunca volta a pendente/vencido por evento atrasado.
    @Transactional
    public void aplicar(String cobrancaId, String statusProvedor, String origem, String eventoId) {
        List<Map<String, Object>> achados = jdbc.queryForList(
                "SELECT p.id, p.estado, p.assinatura_id FROM pagamento p WHERE p.provedor_pagamento_id = ? FOR UPDATE",
                cobrancaId);
        if (achados.isEmpty()) {
            log.warn("Evento para cobranca desconhecida origem={} cobranca={}", origem, cobrancaId);
            return;
        }
        Map<String, Object> p = achados.get(0);
        String atual = (String) p.get("estado");
        String novo = estadoInterno(statusProvedor);
        long assinaturaId = ((Number) p.get("assinatura_id")).longValue();
        boolean regressao = "confirmado".equals(atual) && ("pendente".equals(novo) || "vencido".equals(novo));
        if (novo == null || regressao || novo.equals(atual)) {
            jdbc.update("UPDATE pagamento SET status_provedor = ?, atualizado_em = ? WHERE id = ?",
                    statusProvedor, Timestamp.from(relogio.instant()), p.get("id"));
            return;
        }
        jdbc.update("UPDATE pagamento SET estado = ?, status_provedor = ?, atualizado_em = ?, "
                        + "confirmado_em = IF(? = 'confirmado', ?, confirmado_em) WHERE id = ?",
                novo, statusProvedor, Timestamp.from(relogio.instant()), novo,
                Timestamp.from(relogio.instant()), p.get("id"));
        if ("confirmado".equals(novo)) {
            ativar(assinaturaId);
        } else if ("estornado".equals(novo)) {
            // Estorno/chargeback: registrado; política de acesso fica para a etapa de reembolso (pendente).
            log.warn("Pagamento estornado ou em disputa assinatura_id={} status={}", assinaturaId, statusProvedor);
        }
    }

    private void ativar(long assinaturaId) {
        Map<String, Object> a = jdbc.queryForMap(
                "SELECT public_id, estado, usuario_id, nome_cifrado, email_cifrado, quiz_sessao_public_id "
                        + "FROM assinatura WHERE id = ? FOR UPDATE",
                assinaturaId);
        if ("ativa".equals(a.get("estado"))) {
            return;
        }
        String publicId = (String) a.get("public_id");
        String nome = cifra.decifrar((byte[]) a.get("nome_cifrado"), "assinatura", publicId + ":nome");
        String email = cifra.decifrar((byte[]) a.get("email_cifrado"), "assinatura", publicId + ":email");
        // Idempotente: e-mail já existente reutiliza a conta (ContaService.criarContaInterna).
        ContaService.ContaCriada conta = contas.criarContaInterna(email, nome, Autorizacoes.MEMBRO, null, null);
        Long usuarioId = jdbc.queryForObject("SELECT id FROM usuario WHERE public_id = ?", Long.class, conta.publicId());
        Instant agora = relogio.instant();
        jdbc.update("UPDATE assinatura SET estado = 'ativa', usuario_id = ?, ativada_em = ?, atualizado_em = ? WHERE id = ?",
                usuarioId, Timestamp.from(agora), Timestamp.from(agora), assinaturaId);
        historico(assinaturaId, (String) a.get("estado"), "ativa", "pagamento_confirmado");
        preservarQuiz(usuarioId, (String) a.get("quiz_sessao_public_id"));
        if (exibirLinkAtivacao && conta.tokenAtivacao() != null) {
            tokensAtivacaoDev.put(publicId, conta.tokenAtivacao());
        }
    }

    // Quem assinou tem as respostas do quiz guardadas no perfil (cifradas) e o consentimento de saúde
    // vinculado à conta; só então a sessão anônima é apagada. Quem não assina segue a retenção de 7 dias.
    private void preservarQuiz(Long usuarioId, String quizPublicId) {
        if (quizPublicId == null) {
            return;
        }
        QuizService.Transferencia t = quiz.lerParaPerfil(quizPublicId);
        if (t == null) {
            log.warn("Sessao do quiz ja expirada ao ativar assinatura usuario={}", usuarioId);
            return;
        }
        Timestamp agora = Timestamp.from(relogio.instant());
        jdbc.update("""
                INSERT INTO perfil_nutricional (usuario_id, quiz_versao_id, respostas_cifradas, origem, criado_em, atualizado_em)
                VALUES (?, ?, ?, 'quiz', ?, ?)
                ON DUPLICATE KEY UPDATE quiz_versao_id = VALUES(quiz_versao_id), respostas_cifradas = VALUES(respostas_cifradas),
                  origem = 'quiz', atualizado_em = VALUES(atualizado_em)
                """, usuarioId, t.versaoId(), cifra.cifrar(t.respostasJson(), "perfil_nutricional", "usuario:" + usuarioId),
                agora, agora);
        // Verificação prévia: uma exceção dentro de vincularAnonimo marcaria esta transação para rollback.
        Integer vinculavel = t.consentimentoPublicId() == null ? 0 : jdbc.queryForObject("""
                SELECT COUNT(*) FROM consentimento c
                WHERE c.public_id = ? AND c.usuario_id IS NULL AND c.sessao_anonima_id_hash IS NOT NULL
                  AND NOT EXISTS (SELECT 1 FROM consentimento_vinculo v WHERE v.consentimento_id = c.id)
                """, Integer.class, t.consentimentoPublicId());
        if (vinculavel != null && vinculavel > 0) {
            consentimentos.vincularAnonimo(t.consentimentoPublicId(), usuarioId, null);
        }
        quiz.apagarSessao(quizPublicId);
    }

    // Só desenvolvimento (sem SMTP): token mantido em memória, nunca no banco.
    private final Map<String, String> tokensAtivacaoDev = new java.util.concurrent.ConcurrentHashMap<>();

    // ---------- apoio ----------

    static String estadoInterno(String statusProvedor) {
        if (statusProvedor == null) {
            return null;
        }
        if (CONFIRMADOS.contains(statusProvedor)) {
            return "confirmado";
        }
        if (ESTORNADOS.contains(statusProvedor)) {
            return "estornado";
        }
        return switch (statusProvedor) {
            case "PENDING", "AWAITING_RISK_ANALYSIS" -> "pendente";
            case "OVERDUE" -> "vencido";
            case "DELETED" -> "cancelado";
            default -> null;
        };
    }

    static String ciclo(int meses) {
        return switch (meses) {
            case 1 -> "MONTHLY";
            case 3 -> "QUARTERLY";
            case 6 -> "SEMIANNUALLY";
            case 12 -> "YEARLY";
            default -> throw new IllegalArgumentException("Periodicidade sem ciclo no provedor: " + meses);
        };
    }

    private Plano plano(String codigo) {
        List<Plano> planos = jdbc.query("""
                SELECT codigo, versao, nome, meses, preco_centavos FROM plano_comercial
                WHERE codigo = ? AND ativo ORDER BY versao DESC LIMIT 1
                """, (rs, i) -> new Plano(rs.getString(1), rs.getInt(2), rs.getString(3), rs.getInt(4), rs.getInt(5)),
                codigo);
        if (planos.isEmpty()) {
            throw new RegraNegocioException("PLANO_INVALIDO", "Plano invalido", HttpStatus.BAD_REQUEST);
        }
        return planos.get(0);
    }

    private Map<String, Object> assinaturaPorToken(String token) {
        if (token == null || token.isBlank()) {
            throw semCheckout();
        }
        List<Map<String, Object>> a = jdbc.queryForList(
                "SELECT id, public_id, estado, plano_codigo, preco_centavos, meses FROM assinatura "
                        + "WHERE checkout_token_hash = ?", digester.hash(token));
        if (a.isEmpty()) {
            throw semCheckout();
        }
        Map<String, Object> linha = new LinkedHashMap<>(a.get(0));
        linha.put("token_ativacao_dev", tokensAtivacaoDev.get((String) linha.get("public_id")));
        return linha;
    }

    private void historico(long assinaturaId, String anterior, String novo, String motivo) {
        jdbc.update("INSERT INTO historico_assinatura (assinatura_id, estado_anterior, estado_novo, motivo, ocorrido_em) "
                + "VALUES (?, ?, ?, ?, ?)", assinaturaId, anterior, novo, motivo, Timestamp.from(relogio.instant()));
    }

    private static RegraNegocioException semCheckout() {
        return new RegraNegocioException("CHECKOUT_INEXISTENTE", "Checkout nao encontrado", HttpStatus.NOT_FOUND);
    }
}
