-- Etapa 03A (CHG-018): respostas do quiz preservadas na conta de quem assina.
-- Quem não assina continua com o quiz apagado pela retenção de 7 dias.
CREATE TABLE perfil_nutricional (
    id BIGINT NOT NULL AUTO_INCREMENT,
    usuario_id BIGINT NOT NULL,
    quiz_versao_id BIGINT NOT NULL,
    respostas_cifradas VARBINARY(16384) NOT NULL,
    origem VARCHAR(20) NOT NULL,
    criado_em DATETIME(6) NOT NULL,
    atualizado_em DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_perfil_nutricional_usuario UNIQUE (usuario_id),
    CONSTRAINT ck_perfil_nutricional_origem CHECK (origem IN ('quiz', 'assinante')),
    CONSTRAINT fk_perfil_nutricional_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id) ON DELETE RESTRICT,
    CONSTRAINT fk_perfil_nutricional_quiz FOREIGN KEY (quiz_versao_id) REFERENCES quiz_versao (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
