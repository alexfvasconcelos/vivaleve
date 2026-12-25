-- Etapa comercial (CHG-013): checkout pelo Asaas, assinatura e pagamentos.
-- O domínio usa estados próprios; os status do Asaas ficam só em status_provedor.

CREATE TABLE assinatura (
    id BIGINT NOT NULL AUTO_INCREMENT,
    public_id CHAR(36) NOT NULL,
    checkout_token_hash CHAR(64) NOT NULL,
    usuario_id BIGINT NULL,
    plano_codigo VARCHAR(40) NOT NULL,
    plano_versao INT NOT NULL,
    meses INT NOT NULL,
    preco_centavos INT NOT NULL,
    estado VARCHAR(32) NOT NULL,
    nome_cifrado VARBINARY(1024) NOT NULL,
    email_cifrado VARBINARY(1024) NOT NULL,
    email_indice CHAR(64) NOT NULL,
    cpf_cifrado VARBINARY(512) NOT NULL,
    provedor_cliente_id VARCHAR(64) NULL,
    provedor_assinatura_id VARCHAR(64) NULL,
    quiz_sessao_public_id CHAR(36) NULL,
    criado_em DATETIME(6) NOT NULL,
    atualizado_em DATETIME(6) NOT NULL,
    ativada_em DATETIME(6) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_assinatura_public UNIQUE (public_id),
    CONSTRAINT uq_assinatura_checkout UNIQUE (checkout_token_hash),
    CONSTRAINT uq_assinatura_provedor UNIQUE (provedor_assinatura_id),
    CONSTRAINT ck_assinatura_estado CHECK (estado IN ('aguardando_pagamento', 'ativa', 'cancelada', 'falha_checkout')),
    CONSTRAINT fk_assinatura_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX ix_assinatura_email ON assinatura (email_indice, estado);

CREATE TABLE pagamento (
    id BIGINT NOT NULL AUTO_INCREMENT,
    assinatura_id BIGINT NOT NULL,
    provedor_pagamento_id VARCHAR(64) NOT NULL,
    valor_centavos INT NOT NULL,
    estado VARCHAR(24) NOT NULL,
    status_provedor VARCHAR(40) NOT NULL,
    forma VARCHAR(24) NULL,
    vencimento DATE NULL,
    link_fatura VARCHAR(500) NULL,
    confirmado_em DATETIME(6) NULL,
    consultado_em DATETIME(6) NULL,
    criado_em DATETIME(6) NOT NULL,
    atualizado_em DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_pagamento_provedor UNIQUE (provedor_pagamento_id),
    CONSTRAINT ck_pagamento_estado CHECK (estado IN ('pendente', 'confirmado', 'vencido', 'estornado', 'cancelado')),
    CONSTRAINT fk_pagamento_assinatura FOREIGN KEY (assinatura_id) REFERENCES assinatura (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Eventos recebidos (webhook) gravados antes de processar; evento repetido é ignorado.
CREATE TABLE pagamento_evento (
    id BIGINT NOT NULL AUTO_INCREMENT,
    origem VARCHAR(16) NOT NULL,
    provedor_evento_id VARCHAR(80) NULL,
    tipo VARCHAR(60) NOT NULL,
    provedor_pagamento_id VARCHAR(64) NULL,
    status_provedor VARCHAR(40) NULL,
    recebido_em DATETIME(6) NOT NULL,
    processado_em DATETIME(6) NULL,
    erro VARCHAR(300) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_pagamento_evento UNIQUE (provedor_evento_id),
    CONSTRAINT ck_pagamento_evento_origem CHECK (origem IN ('webhook', 'consulta'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE historico_assinatura (
    id BIGINT NOT NULL AUTO_INCREMENT,
    assinatura_id BIGINT NOT NULL,
    estado_anterior VARCHAR(32) NULL,
    estado_novo VARCHAR(32) NOT NULL,
    motivo VARCHAR(120) NOT NULL,
    ocorrido_em DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_historico_assinatura FOREIGN KEY (assinatura_id) REFERENCES assinatura (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
