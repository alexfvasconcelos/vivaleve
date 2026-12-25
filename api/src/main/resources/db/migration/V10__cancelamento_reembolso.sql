-- CHG-027: cancelamento e reembolso (direito de arrependimento de 7 dias).
-- Cancelamento e reembolso são operações distintas, com estados próprios.
ALTER TABLE assinatura DROP CONSTRAINT ck_assinatura_estado;
ALTER TABLE assinatura ADD CONSTRAINT ck_assinatura_estado
    CHECK (estado IN ('aguardando_pagamento', 'ativa', 'cancelada', 'reembolsada', 'falha_checkout'));
ALTER TABLE assinatura ADD COLUMN cancelada_em DATETIME(6) NULL;
-- Cancelada sem reembolso: acesso até o fim do período pago.
ALTER TABLE assinatura ADD COLUMN acesso_ate DATE NULL;
ALTER TABLE assinatura ADD COLUMN motivo_cancelamento VARCHAR(300) NULL;

CREATE TABLE reembolso (
    id BIGINT NOT NULL AUTO_INCREMENT,
    public_id CHAR(36) NOT NULL,
    assinatura_id BIGINT NOT NULL,
    pagamento_id BIGINT NOT NULL,
    valor_centavos INT NOT NULL,
    estado VARCHAR(20) NOT NULL,
    -- Boleto: devolução por Pix; chave cifrada.
    chave_pix_cifrada VARBINARY(512) NULL,
    erro VARCHAR(300) NULL,
    solicitado_em DATETIME(6) NOT NULL,
    concluido_em DATETIME(6) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_reembolso_public UNIQUE (public_id),
    CONSTRAINT uq_reembolso_pagamento UNIQUE (pagamento_id),
    CONSTRAINT ck_reembolso_estado CHECK (estado IN ('solicitado', 'em_processamento', 'concluido', 'falhou')),
    CONSTRAINT fk_reembolso_assinatura FOREIGN KEY (assinatura_id) REFERENCES assinatura (id) ON DELETE RESTRICT,
    CONSTRAINT fk_reembolso_pagamento FOREIGN KEY (pagamento_id) REFERENCES pagamento (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
