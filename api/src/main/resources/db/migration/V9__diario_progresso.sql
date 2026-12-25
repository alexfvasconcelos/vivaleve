-- Etapa 03F (CHG-022): diário alimentar, métricas diárias e progresso.
-- Dados de saúde: conteúdo sempre cifrado (AES-256-GCM, AAD por usuário e registro).
-- Só tipo, data e dono ficam em claro para consulta.
CREATE TABLE registro_saude (
    id BIGINT NOT NULL AUTO_INCREMENT,
    public_id CHAR(36) NOT NULL,
    usuario_id BIGINT NOT NULL,
    tipo VARCHAR(16) NOT NULL,
    data DATE NOT NULL,
    dados_cifrados VARBINARY(4096) NOT NULL,
    criado_em DATETIME(6) NOT NULL,
    atualizado_em DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_registro_saude_public UNIQUE (public_id),
    CONSTRAINT ck_registro_saude_tipo CHECK (tipo IN ('refeicao', 'agua', 'sono', 'passos', 'corpo')),
    CONSTRAINT fk_registro_saude_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX ix_registro_saude_usuario_data ON registro_saude (usuario_id, data, tipo);
