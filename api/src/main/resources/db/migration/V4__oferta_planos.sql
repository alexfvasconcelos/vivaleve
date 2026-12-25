-- Vitrine de oferta (CHG-010): planos e preços exibidos após o quiz. Sem cobrança nesta etapa.
-- Valores em centavos; alteração de preço = novo registro (versão), nunca UPDATE do valor vigente.
CREATE TABLE plano_comercial (
    id BIGINT NOT NULL AUTO_INCREMENT,
    codigo VARCHAR(40) NOT NULL,
    versao INT NOT NULL,
    nome VARCHAR(80) NOT NULL,
    meses INT NOT NULL,
    preco_centavos INT NOT NULL,
    destaque BOOLEAN NOT NULL DEFAULT FALSE,
    ordem INT NOT NULL,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    criado_em DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_plano_comercial UNIQUE (codigo, versao),
    CONSTRAINT ck_plano_meses CHECK (meses > 0),
    CONSTRAINT ck_plano_preco CHECK (preco_centavos > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO plano_comercial (codigo, versao, nome, meses, preco_centavos, destaque, ordem, ativo, criado_em) VALUES
('mensal', 1, 'Mensal', 1, 3990, FALSE, 1, TRUE, UTC_TIMESTAMP(6)),
('trimestral', 1, 'Trimestral', 3, 9990, TRUE, 2, TRUE, UTC_TIMESTAMP(6)),
('anual', 1, 'Anual', 12, 29990, FALSE, 3, TRUE, UTC_TIMESTAMP(6));
