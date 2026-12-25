CREATE TABLE usuario (
    id BIGINT NOT NULL AUTO_INCREMENT,
    public_id CHAR(36) NOT NULL,
    email VARCHAR(254) NOT NULL,
    senha_hash VARCHAR(255) NOT NULL,
    estado VARCHAR(32) NOT NULL,
    tentativas_falha INT NOT NULL DEFAULT 0,
    bloqueado_ate DATETIME(6) NULL,
    criado_em DATETIME(6) NOT NULL,
    atualizado_em DATETIME(6) NOT NULL,
    ativado_em DATETIME(6) NULL,
    bloqueado_em DATETIME(6) NULL,
    encerrado_em DATETIME(6) NULL,
    versao BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uq_usuario_public_id UNIQUE (public_id),
    CONSTRAINT uq_usuario_email UNIQUE (email),
    CONSTRAINT ck_usuario_estado CHECK (estado IN ('pendente_ativacao', 'ativa', 'bloqueada', 'encerrada')),
    CONSTRAINT ck_usuario_tentativas CHECK (tentativas_falha >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE usuario_papel (
    id BIGINT NOT NULL AUTO_INCREMENT,
    usuario_id BIGINT NOT NULL,
    papel VARCHAR(32) NOT NULL,
    atribuido_por_usuario_id BIGINT NULL,
    atribuido_em DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_usuario_papel UNIQUE (usuario_id, papel),
    CONSTRAINT ck_usuario_papel_valor CHECK (papel IN ('membro', 'nutricionista', 'admin')),
    CONSTRAINT fk_usuario_papel_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id) ON DELETE RESTRICT,
    CONSTRAINT fk_usuario_papel_atribuidor FOREIGN KEY (atribuido_por_usuario_id) REFERENCES usuario (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE perfil_usuario (
    id BIGINT NOT NULL AUTO_INCREMENT,
    usuario_id BIGINT NOT NULL,
    nome VARCHAR(120) NOT NULL,
    criado_em DATETIME(6) NOT NULL,
    atualizado_em DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_perfil_usuario UNIQUE (usuario_id),
    CONSTRAINT fk_perfil_usuario_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE token_conta (
    id BIGINT NOT NULL AUTO_INCREMENT,
    public_id CHAR(36) NOT NULL,
    usuario_id BIGINT NOT NULL,
    tipo VARCHAR(40) NOT NULL,
    token_hash CHAR(64) NOT NULL,
    criado_em DATETIME(6) NOT NULL,
    expira_em DATETIME(6) NOT NULL,
    usado_em DATETIME(6) NULL,
    ip_hash CHAR(64) NULL,
    user_agent_hash CHAR(64) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_token_conta_public_id UNIQUE (public_id),
    CONSTRAINT uq_token_conta_hash UNIQUE (token_hash),
    CONSTRAINT ck_token_conta_tipo CHECK (tipo IN ('ativacao', 'recuperacao_senha')),
    CONSTRAINT ck_token_conta_expiracao CHECK (expira_em > criado_em),
    CONSTRAINT fk_token_conta_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_token_conta_usuario_tipo ON token_conta (usuario_id, tipo, criado_em DESC);

CREATE TABLE convite_equipe (
    id BIGINT NOT NULL AUTO_INCREMENT,
    public_id CHAR(36) NOT NULL,
    email VARCHAR(254) NOT NULL,
    papel VARCHAR(32) NOT NULL,
    token_hash CHAR(64) NOT NULL,
    convidado_por_usuario_id BIGINT NOT NULL,
    criado_em DATETIME(6) NOT NULL,
    expira_em DATETIME(6) NOT NULL,
    aceito_em DATETIME(6) NULL,
    revogado_em DATETIME(6) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_convite_public_id UNIQUE (public_id),
    CONSTRAINT uq_convite_token_hash UNIQUE (token_hash),
    CONSTRAINT ck_convite_papel CHECK (papel IN ('nutricionista', 'admin')),
    CONSTRAINT ck_convite_expiracao CHECK (expira_em > criado_em),
    CONSTRAINT fk_convite_convidador FOREIGN KEY (convidado_por_usuario_id) REFERENCES usuario (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_convite_email ON convite_equipe (email, criado_em DESC);

CREATE TABLE dispositivo_usuario (
    id BIGINT NOT NULL AUTO_INCREMENT,
    usuario_id BIGINT NOT NULL,
    rotulo VARCHAR(120) NOT NULL,
    fingerprint_hash CHAR(64) NOT NULL,
    criado_em DATETIME(6) NOT NULL,
    visto_por_ultimo_em DATETIME(6) NOT NULL,
    revogado_em DATETIME(6) NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_dispositivo_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_dispositivo_usuario ON dispositivo_usuario (usuario_id, fingerprint_hash);

CREATE TABLE usuario_totp (
    id BIGINT NOT NULL AUTO_INCREMENT,
    usuario_id BIGINT NOT NULL,
    segredo_cifrado VARBINARY(512) NOT NULL,
    chave_versao VARCHAR(64) NOT NULL,
    ultimo_passo BIGINT NULL,
    criado_em DATETIME(6) NOT NULL,
    ativado_em DATETIME(6) NULL,
    revogado_em DATETIME(6) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_usuario_totp_usuario UNIQUE (usuario_id),
    CONSTRAINT fk_usuario_totp_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE codigo_recuperacao_2fa (
    id BIGINT NOT NULL AUTO_INCREMENT,
    usuario_id BIGINT NOT NULL,
    codigo_hash CHAR(64) NOT NULL,
    criado_em DATETIME(6) NOT NULL,
    usado_em DATETIME(6) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_codigo_recuperacao_hash UNIQUE (codigo_hash),
    CONSTRAINT fk_codigo_recuperacao_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE sessao_usuario (
    id BIGINT NOT NULL AUTO_INCREMENT,
    usuario_id BIGINT NOT NULL,
    dispositivo_id BIGINT NULL,
    contexto VARCHAR(20) NOT NULL,
    sessao_id_hash CHAR(64) NOT NULL,
    fator2_concluido BOOLEAN NOT NULL DEFAULT FALSE,
    criado_em DATETIME(6) NOT NULL,
    expira_em DATETIME(6) NOT NULL,
    revogada_em DATETIME(6) NULL,
    ip_hash CHAR(64) NULL,
    user_agent_hash CHAR(64) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_sessao_id_hash UNIQUE (sessao_id_hash),
    CONSTRAINT ck_sessao_contexto CHECK (contexto IN ('app', 'painel')),
    CONSTRAINT fk_sessao_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id) ON DELETE RESTRICT,
    CONSTRAINT fk_sessao_dispositivo FOREIGN KEY (dispositivo_id) REFERENCES dispositivo_usuario (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_sessao_usuario_contexto ON sessao_usuario (usuario_id, contexto, revogada_em);

CREATE TABLE auditoria_evento (
    id BIGINT NOT NULL AUTO_INCREMENT,
    ocorrido_em DATETIME(6) NOT NULL,
    tipo VARCHAR(100) NOT NULL,
    resultado VARCHAR(24) NOT NULL,
    contexto VARCHAR(24) NULL,
    ator_usuario_id BIGINT NULL,
    sujeito_usuario_id BIGINT NULL,
    ip_hash CHAR(64) NULL,
    detalhes JSON NULL,
    PRIMARY KEY (id),
    CONSTRAINT ck_auditoria_resultado CHECK (resultado IN ('sucesso', 'falha', 'bloqueado')),
    CONSTRAINT ck_auditoria_sujeito CHECK (ator_usuario_id IS NOT NULL OR sujeito_usuario_id IS NOT NULL),
    CONSTRAINT fk_auditoria_ator FOREIGN KEY (ator_usuario_id) REFERENCES usuario (id) ON DELETE RESTRICT,
    CONSTRAINT fk_auditoria_sujeito FOREIGN KEY (sujeito_usuario_id) REFERENCES usuario (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_auditoria_ocorrido ON auditoria_evento (ocorrido_em DESC);
CREATE INDEX idx_auditoria_sujeito ON auditoria_evento (sujeito_usuario_id, ocorrido_em DESC);

CREATE TABLE consentimento_texto (
    id BIGINT NOT NULL AUTO_INCREMENT,
    codigo VARCHAR(80) NOT NULL,
    versao INT NOT NULL,
    titulo VARCHAR(160) NOT NULL,
    conteudo TEXT NOT NULL,
    base_legal VARCHAR(120) NOT NULL,
    obrigatorio BOOLEAN NOT NULL,
    criado_em DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_consentimento_texto UNIQUE (codigo, versao),
    CONSTRAINT ck_consentimento_versao CHECK (versao > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE consentimento (
    id BIGINT NOT NULL AUTO_INCREMENT,
    public_id CHAR(36) NOT NULL,
    usuario_id BIGINT NULL,
    sessao_anonima_id_hash CHAR(64) NULL,
    consentimento_texto_id BIGINT NOT NULL,
    aceito BOOLEAN NOT NULL,
    registrado_em DATETIME(6) NOT NULL,
    ip_hash CHAR(64) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_consentimento_public_id UNIQUE (public_id),
    CONSTRAINT ck_consentimento_sujeito CHECK (
        (usuario_id IS NOT NULL AND sessao_anonima_id_hash IS NULL)
        OR (usuario_id IS NULL AND sessao_anonima_id_hash IS NOT NULL)
    ),
    CONSTRAINT fk_consentimento_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id) ON DELETE RESTRICT,
    CONSTRAINT fk_consentimento_texto FOREIGN KEY (consentimento_texto_id) REFERENCES consentimento_texto (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_consentimento_usuario ON consentimento (usuario_id, consentimento_texto_id, registrado_em DESC);

CREATE TABLE consentimento_vinculo (
    id BIGINT NOT NULL AUTO_INCREMENT,
    consentimento_id BIGINT NOT NULL,
    usuario_id BIGINT NOT NULL,
    vinculado_em DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_consentimento_vinculo UNIQUE (consentimento_id),
    CONSTRAINT fk_vinculo_consentimento FOREIGN KEY (consentimento_id) REFERENCES consentimento (id) ON DELETE RESTRICT,
    CONSTRAINT fk_vinculo_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE outbox_mensagem (
    id BIGINT NOT NULL AUTO_INCREMENT,
    tipo VARCHAR(80) NOT NULL,
    destino VARCHAR(254) NOT NULL,
    payload JSON NOT NULL,
    status VARCHAR(24) NOT NULL,
    tentativas INT NOT NULL DEFAULT 0,
    proxima_tentativa_em DATETIME(6) NOT NULL,
    criado_em DATETIME(6) NOT NULL,
    enviado_em DATETIME(6) NULL,
    ultimo_erro VARCHAR(500) NULL,
    PRIMARY KEY (id),
    CONSTRAINT ck_outbox_status CHECK (status IN ('pendente', 'enviada', 'falha')),
    CONSTRAINT ck_outbox_tentativas CHECK (tentativas >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_outbox_pendente ON outbox_mensagem (status, proxima_tentativa_em);

CREATE TABLE bootstrap_controle (
    id BIGINT NOT NULL,
    executado BOOLEAN NOT NULL,
    executado_em DATETIME(6) NULL,
    ator_usuario_id BIGINT NULL,
    PRIMARY KEY (id),
    CONSTRAINT ck_bootstrap_id CHECK (id = 1),
    CONSTRAINT fk_bootstrap_ator FOREIGN KEY (ator_usuario_id) REFERENCES usuario (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO bootstrap_controle (id, executado) VALUES (1, FALSE);
