-- CHG-048: navegação sem valores de resposta, IP ou contato.
-- Uma linha por sessão/etapa; apagada junto com a sessão do quiz.
CREATE TABLE quiz_navegacao (
    quiz_sessao_id BIGINT NOT NULL,
    etapa VARCHAR(80) NOT NULL,
    exibida BOOLEAN NOT NULL DEFAULT FALSE,
    visualizada_em DATETIME(6) NOT NULL,
    ultima_em DATETIME(6) NOT NULL,
    respondida_em DATETIME(6) NULL,
    cliques INT NOT NULL DEFAULT 0,
    PRIMARY KEY (quiz_sessao_id, etapa),
    CONSTRAINT fk_quiz_navegacao_sessao FOREIGN KEY (quiz_sessao_id)
        REFERENCES quiz_sessao(id) ON DELETE CASCADE,
    CONSTRAINT ck_quiz_navegacao_cliques CHECK (cliques >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX ix_quiz_navegacao_ultima ON quiz_navegacao (ultima_em);
