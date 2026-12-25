-- Etapa 02: quiz público (06 §9; CHG-004, CHG-005, CHG-009).
-- Estrutura versionada; versão publicada é imutável.

CREATE TABLE quiz_versao (
    id BIGINT NOT NULL AUTO_INCREMENT,
    codigo VARCHAR(40) NOT NULL,
    versao INT NOT NULL,
    publicado_em DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_quiz_versao UNIQUE (codigo, versao),
    CONSTRAINT ck_quiz_versao CHECK (versao > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE quiz_pergunta (
    id BIGINT NOT NULL AUTO_INCREMENT,
    quiz_versao_id BIGINT NOT NULL,
    codigo VARCHAR(60) NOT NULL,
    ordem INT NOT NULL,
    bloco VARCHAR(40) NOT NULL,
    texto VARCHAR(300) NOT NULL,
    ajuda VARCHAR(500) NULL,
    tipo VARCHAR(16) NOT NULL,
    obrigatoria BOOLEAN NOT NULL,
    dado_saude BOOLEAN NOT NULL,
    minimo DECIMAL(8,2) NULL,
    maximo DECIMAL(8,2) NULL,
    unidade VARCHAR(16) NULL,
    condicao_pergunta VARCHAR(60) NULL,
    condicao_operador VARCHAR(10) NULL,
    condicao_valor VARCHAR(60) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_quiz_pergunta_codigo UNIQUE (quiz_versao_id, codigo),
    CONSTRAINT uq_quiz_pergunta_ordem UNIQUE (quiz_versao_id, ordem),
    CONSTRAINT ck_quiz_pergunta_tipo CHECK (tipo IN ('unica', 'multipla', 'escala', 'numero', 'data')),
    CONSTRAINT ck_quiz_pergunta_operador CHECK (condicao_operador IS NULL OR condicao_operador IN ('igual', 'diferente')),
    CONSTRAINT fk_quiz_pergunta_versao FOREIGN KEY (quiz_versao_id) REFERENCES quiz_versao (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE quiz_opcao (
    id BIGINT NOT NULL AUTO_INCREMENT,
    quiz_pergunta_id BIGINT NOT NULL,
    codigo VARCHAR(60) NOT NULL,
    texto VARCHAR(200) NOT NULL,
    ordem INT NOT NULL,
    exclusiva BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (id),
    CONSTRAINT uq_quiz_opcao UNIQUE (quiz_pergunta_id, codigo),
    CONSTRAINT fk_quiz_opcao_pergunta FOREIGN KEY (quiz_pergunta_id) REFERENCES quiz_pergunta (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE quiz_sessao (
    id BIGINT NOT NULL AUTO_INCREMENT,
    public_id CHAR(36) NOT NULL,
    token_hash CHAR(64) NOT NULL,
    quiz_versao_id BIGINT NOT NULL,
    estado VARCHAR(32) NOT NULL,
    consentimento_saude_public_id CHAR(36) NULL,
    criado_em DATETIME(6) NOT NULL,
    atualizado_em DATETIME(6) NOT NULL,
    expira_em DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_quiz_sessao_public UNIQUE (public_id),
    CONSTRAINT uq_quiz_sessao_token UNIQUE (token_hash),
    CONSTRAINT ck_quiz_sessao_estado CHECK (estado IN ('em_andamento', 'concluida', 'encerrada_sem_consentimento')),
    CONSTRAINT fk_quiz_sessao_versao FOREIGN KEY (quiz_versao_id) REFERENCES quiz_versao (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX ix_quiz_sessao_expira ON quiz_sessao (expira_em);

-- Valor sempre cifrado (AES-256-GCM, componente da Etapa 01).
CREATE TABLE quiz_resposta (
    id BIGINT NOT NULL AUTO_INCREMENT,
    quiz_sessao_id BIGINT NOT NULL,
    quiz_pergunta_id BIGINT NOT NULL,
    valor_cifrado VARBINARY(4096) NOT NULL,
    atualizado_em DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_quiz_resposta UNIQUE (quiz_sessao_id, quiz_pergunta_id),
    CONSTRAINT fk_quiz_resposta_sessao FOREIGN KEY (quiz_sessao_id) REFERENCES quiz_sessao (id) ON DELETE CASCADE,
    CONSTRAINT fk_quiz_resposta_pergunta FOREIGN KEY (quiz_pergunta_id) REFERENCES quiz_pergunta (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE quiz_lead (
    id BIGINT NOT NULL AUTO_INCREMENT,
    quiz_sessao_id BIGINT NOT NULL,
    email_cifrado VARBINARY(1024) NOT NULL,
    email_indice CHAR(64) NOT NULL,
    aceita_marketing BOOLEAN NOT NULL,
    criado_em DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_quiz_lead_sessao UNIQUE (quiz_sessao_id),
    CONSTRAINT fk_quiz_lead_sessao FOREIGN KEY (quiz_sessao_id) REFERENCES quiz_sessao (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX ix_quiz_lead_email ON quiz_lead (email_indice);

-- Contadores anônimos (ex.: quizzes encerrados por idade), sem dado pessoal.
CREATE TABLE quiz_contador (
    chave VARCHAR(60) NOT NULL,
    valor BIGINT NOT NULL,
    PRIMARY KEY (chave)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Texto de consentimento de saúde: RASCUNHO, pendente de validação jurídica (06 §9.6-7).
INSERT INTO consentimento_texto (codigo, versao, titulo, conteudo, base_legal, obrigatorio, criado_em)
VALUES ('dados_saude', 1, 'Uso dos seus dados de saúde',
        '[RASCUNHO - pendente de validação jurídica] Para montar seu plano, vamos perguntar sobre altura, peso, peso desejado, sono, consumo de água e hábitos alimentares. Esses são dados de saúde. Eles serão usados somente para calcular suas metas e preparar seu plano, ficam protegidos com criptografia e são apagados em 7 dias se você não contratar. Você pode recusar: nesse caso o quiz é encerrado e as respostas dadas até aqui são apagadas.',
        'LGPD art. 11, I - consentimento específico e destacado', FALSE, UTC_TIMESTAMP(6));

INSERT INTO quiz_versao (codigo, versao, publicado_em) VALUES ('principal', 1, UTC_TIMESTAMP(6));
SET @v = LAST_INSERT_ID();

-- Perguntas. dado_saude = TRUE só aparece após o consentimento de saúde.
INSERT INTO quiz_pergunta (quiz_versao_id, codigo, ordem, bloco, texto, ajuda, tipo, obrigatoria, dado_saude, minimo, maximo, unidade, condicao_pergunta, condicao_operador, condicao_valor) VALUES
(@v, 'data_nascimento', 10, 'Sobre você', 'Qual é a sua data de nascimento?', 'O Vivaleve é destinado a maiores de 18 anos.', 'data', TRUE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL),
(@v, 'sexo_calculo', 20, 'Sobre você', 'Sexo para o cálculo nutricional', 'Usado apenas na fórmula que estima seu gasto de energia.', 'unica', TRUE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL),
(@v, 'objetivos', 30, 'Sobre você', 'O que você quer alcançar?', 'Você pode escolher mais de uma opção.', 'multipla', TRUE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL),
(@v, 'corpo_atual', 40, 'Sobre você', 'Qual opção mais se parece com você hoje?', NULL, 'unica', TRUE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL),
(@v, 'corpo_objetivo', 50, 'Sobre você', 'Qual destas opções representa o seu objetivo?', NULL, 'unica', TRUE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL),
(@v, 'variacao_peso', 60, 'Sobre você', 'Como seu peso costuma variar?', NULL, 'unica', TRUE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL),
(@v, 'fatores_ganho', 70, 'Sobre você', 'Algum destes fatores contribuiu para o ganho de peso?', 'Selecione todas as opções que se aplicam.', 'multipla', TRUE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL),
(@v, 'melhor_forma', 80, 'Sobre você', 'Quando foi a última vez que você esteve na melhor forma da sua vida?', NULL, 'unica', TRUE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL),
(@v, 'refeicoes_dia', 90, 'Hábitos alimentares', 'Quantas refeições você costuma fazer por dia?', NULL, 'unica', TRUE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL),
(@v, 'almoco_jantar', 100, 'Hábitos alimentares', 'O que você costuma comer no almoço ou jantar?', 'Selecione todas as opções que se aplicam.', 'multipla', TRUE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL),
(@v, 'habilidade_culinaria', 110, 'Hábitos alimentares', 'Como você descreveria suas habilidades culinárias?', NULL, 'unica', TRUE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL),
(@v, 'tempo_cozinhar', 120, 'Hábitos alimentares', 'Quanto tempo você costuma ter para cozinhar por dia?', NULL, 'unica', TRUE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL),
(@v, 'habitos_alimentares', 130, 'Hábitos alimentares', 'Como você descreveria seus hábitos alimentares?', NULL, 'unica', TRUE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL),
(@v, 'vontades', 140, 'Hábitos alimentares', 'Quais alimentos você mais sente vontade de comer?', 'Selecione todas as opções que se aplicam.', 'multipla', TRUE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL),
(@v, 'acompanha_calorias', 150, 'Hábitos alimentares', 'Você costuma acompanhar calorias ou macronutrientes?', NULL, 'unica', TRUE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL),
(@v, 'local_refeicoes', 160, 'Hábitos alimentares', 'Onde você costuma fazer suas refeições?', NULL, 'unica', TRUE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL),
(@v, 'afirmacao_dietas', 170, 'Hábitos alimentares', 'O quanto você se identifica com esta frase: "Já tentei várias dietas; no começo funcionavam, mas o peso sempre voltava."', '1 = nada a ver comigo · 5 = tem tudo a ver comigo', 'escala', TRUE, FALSE, 1, 5, NULL, NULL, NULL, NULL),
(@v, 'afirmacao_fome', 180, 'Hábitos alimentares', 'O quanto você se identifica com esta frase: "Achava que emagrecer era só comer menos, mas sempre acabava com fome."', '1 = nada a ver comigo · 5 = tem tudo a ver comigo', 'escala', TRUE, FALSE, 1, 5, NULL, NULL, NULL, NULL),
(@v, 'nivel_atividade', 190, 'Rotina', 'Qual é o seu nível de atividade física?', NULL, 'unica', TRUE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL),
(@v, 'escadas', 200, 'Rotina', 'Como você se sente depois de subir um lance de escadas?', NULL, 'unica', TRUE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL),
(@v, 'rotina_trabalho', 210, 'Rotina', 'Como é a sua rotina de trabalho?', NULL, 'unica', TRUE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL),
(@v, 'dia_tipico', 220, 'Rotina', 'Como você descreveria seu dia típico?', NULL, 'unica', TRUE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL),
(@v, 'energia', 230, 'Rotina', 'Como estão seus níveis de energia durante o dia?', NULL, 'unica', TRUE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL),
(@v, 'tipo_alimentacao', 240, 'Preferências', 'Qual tipo de alimentação você prefere?', NULL, 'unica', TRUE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL),
(@v, 'restricoes', 250, 'Preferências', 'Há alimentos que você evita ou não pode comer?', 'Alergias serão confirmadas com mais detalhes depois da contratação.', 'multipla', TRUE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL),
(@v, 'culinarias', 260, 'Preferências', 'De quais tipos de culinária você gosta?', 'Selecione quantas opções quiser.', 'multipla', TRUE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL),
(@v, 'pratos', 270, 'Preferências', 'Que tipos de prato você gosta de comer?', 'Selecione quantas opções quiser.', 'multipla', TRUE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL),
(@v, 'evento', 280, 'Motivação', 'Você tem um evento importante chegando?', 'Uma data especial pode ser uma ótima motivação.', 'unica', TRUE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL),
(@v, 'data_evento', 290, 'Motivação', 'Quando é o seu evento?', 'Opcional.', 'data', FALSE, FALSE, NULL, NULL, NULL, 'evento', 'diferente', 'nenhum'),
(@v, 'altura', 300, 'Saúde', 'Qual é a sua altura?', 'Em centímetros.', 'numero', TRUE, TRUE, 120, 230, 'cm', NULL, NULL, NULL),
(@v, 'peso_atual', 310, 'Saúde', 'Qual é o seu peso atual?', 'Em quilos.', 'numero', TRUE, TRUE, 30, 300, 'kg', NULL, NULL, NULL),
(@v, 'peso_desejado', 320, 'Saúde', 'Qual é o seu peso desejado?', 'Em quilos.', 'numero', TRUE, TRUE, 30, 300, 'kg', NULL, NULL, NULL),
(@v, 'sono', 330, 'Saúde', 'Quantas horas você costuma dormir por noite?', NULL, 'unica', TRUE, TRUE, NULL, NULL, NULL, NULL, NULL, NULL),
(@v, 'agua', 340, 'Saúde', 'Quanta água você costuma beber por dia?', NULL, 'unica', TRUE, TRUE, NULL, NULL, NULL, NULL, NULL, NULL),
(@v, 'dificuldades', 350, 'Saúde', 'Com quais destes hábitos você mais tem dificuldade?', 'Selecione todas as opções que se aplicam.', 'multipla', TRUE, TRUE, NULL, NULL, NULL, NULL, NULL, NULL);

-- Opções: (codigo da pergunta, codigo, texto, ordem, exclusiva)
CREATE TEMPORARY TABLE tmp_opcao (pergunta VARCHAR(60), codigo VARCHAR(60), texto VARCHAR(200), ordem INT, exclusiva BOOLEAN);
INSERT INTO tmp_opcao VALUES
('sexo_calculo','masculino','Masculino',1,FALSE),('sexo_calculo','feminino','Feminino',2,FALSE),
('objetivos','forma','Ficar em forma',1,FALSE),('objetivos','perder_peso','Perder peso',2,FALSE),('objetivos','habitos','Desenvolver hábitos saudáveis',3,FALSE),('objetivos','bem_estar','Melhorar o bem-estar geral',4,FALSE),
('corpo_atual','mais_magro','Mais magro(a)',1,FALSE),('corpo_atual','medio','Porte médio',2,FALSE),('corpo_atual','acima','Um pouco acima do peso',3,FALSE),('corpo_atual','bem_acima','Bem acima do peso',4,FALSE),
('corpo_objetivo','mais_magro','Mais magro(a)',1,FALSE),('corpo_objetivo','definido','Com definição muscular',2,FALSE),('corpo_objetivo','musculoso','Mais musculoso(a)',3,FALSE),('corpo_objetivo','atletico','Atlético(a)',4,FALSE),
('variacao_peso','ganho_facil','Ganho peso facilmente, mas tenho dificuldade para perder',1,FALSE),('variacao_peso','varia','Ganho e perco peso com facilidade',2,FALSE),('variacao_peso','dificil_ganhar','Tenho dificuldade para ganhar peso ou massa muscular',3,FALSE),
('fatores_ganho','estresse','Estresse no trabalho',1,FALSE),('fatores_ganho','separacao','Divórcio ou separação',2,FALSE),('fatores_ganho','metabolismo','Metabolismo mais lento',3,FALSE),('fatores_ganho','financeiro','Problemas financeiros',4,FALSE),('fatores_ganho','nenhum','Nenhum destes',5,TRUE),
('melhor_forma','menos_1','Menos de um ano atrás',1,FALSE),('melhor_forma','1_2','1 a 2 anos atrás',2,FALSE),('melhor_forma','mais_3','Mais de 3 anos atrás',3,FALSE),('melhor_forma','nunca','Nunca',4,FALSE),
('refeicoes_dia','5','5 refeições',1,FALSE),('refeicoes_dia','4','4 refeições',2,FALSE),('refeicoes_dia','3','3 refeições',3,FALSE),('refeicoes_dia','2','2 refeições',4,FALSE),
('almoco_jantar','sanduiches','Sanduíches e wraps',1,FALSE),('almoco_jantar','fast_food','Fast food',2,FALSE),('almoco_jantar','prato_feito','Prato feito / comida caseira',3,FALSE),('almoco_jantar','varia','Varia de acordo com o dia',4,FALSE),('almoco_jantar','outro','Outro',5,FALSE),
('habilidade_culinaria','iniciante','Iniciante',1,FALSE),('habilidade_culinaria','basico','Básico',2,FALSE),('habilidade_culinaria','intermediario','Intermediário',3,FALSE),('habilidade_culinaria','avancado','Avançado',4,FALSE),
('tempo_cozinhar','menos_30','Menos de 30 minutos',1,FALSE),('tempo_cozinhar','30_60','30 a 60 minutos',2,FALSE),('tempo_cozinhar','mais_60','Mais de 1 hora',3,FALSE),('tempo_cozinhar','sem_tempo','Não tenho tempo para cozinhar',4,FALSE),
('habitos_alimentares','melhorar','Posso melhorar minha alimentação',1,FALSE),('habitos_alimentares','alguns','Tenho alguns hábitos saudáveis',2,FALSE),('habitos_alimentares','saudavel','Geralmente como de forma saudável',3,FALSE),
('vontades','doces','Doces',1,FALSE),('vontades','fast_food','Fast food',2,FALSE),('vontades','refrigerante','Refrigerante',3,FALSE),('vontades','salgados','Salgadinhos',4,FALSE),('vontades','nenhuma','Nenhuma das opções acima',5,TRUE),
('acompanha_calorias','app','Sim, com um aplicativo',1,FALSE),('acompanha_calorias','manual','Faço o controle manualmente',2,FALSE),('acompanha_calorias','tentei','Já tentei, mas é difícil',3,FALSE),('acompanha_calorias','nao','Eu não acompanho',4,FALSE),
('local_refeicoes','casa','Em casa',1,FALSE),('local_refeicoes','restaurantes','Em restaurantes',2,FALSE),('local_refeicoes','trabalho','No trabalho ou na escola',3,FALSE),('local_refeicoes','outro','Outro',4,FALSE),
('nivel_atividade','sedentario','Sedentário (pouco ou nenhum exercício)',1,FALSE),('nivel_atividade','leve','Exercício leve (1 a 3 dias por semana)',2,FALSE),('nivel_atividade','moderado','Exercício moderado (3 a 5 dias por semana)',3,FALSE),('nivel_atividade','intenso','Exercício diário ou trabalho físico',4,FALSE),('nivel_atividade','muito_intenso','Atleta ou trabalho físico muito intenso',5,FALSE),
('escadas','muito','Fico muito ofegante',1,FALSE),('escadas','levemente','Fico levemente ofegante',2,FALSE),('escadas','bem','Fico bem depois de um lance',3,FALSE),('escadas','varios','Consigo subir vários lances',4,FALSE),
('rotina_trabalho','comercial','Horário comercial',1,FALSE),('rotina_trabalho','noturno','Turnos noturnos',2,FALSE),('rotina_trabalho','flexivel','Meus horários são flexíveis',3,FALSE),('rotina_trabalho','nao_trabalho','Aposentado(a) / não trabalho no momento',4,FALSE),
('dia_tipico','sentado','Fico sentado(a) na maior parte do tempo',1,FALSE),('dia_tipico','em_pe','Passo a maior parte do dia em pé',2,FALSE),('dia_tipico','alterna','Alterno entre ficar sentado(a) e me movimentar',3,FALSE),('dia_tipico','varia','Varia de um dia para o outro',4,FALSE),
('energia','cansaco','Sinto cansaço o dia todo',1,FALSE),('energia','pos_almoco','Queda de energia após o almoço',2,FALSE),('energia','antes_refeicoes','Fico sem energia antes das refeições',3,FALSE),('energia','alta','Alta e constante',4,FALSE),
('tipo_alimentacao','tradicional','Tradicional',1,FALSE),('tipo_alimentacao','vegetariana','Vegetariana',2,FALSE),('tipo_alimentacao','vegana','Vegana',3,FALSE),('tipo_alimentacao','pescetariana','Pescetariana',4,FALSE),('tipo_alimentacao','mediterranea','Mediterrânea',5,FALSE),('tipo_alimentacao','low_carb','Low carb',6,FALSE),
('restricoes','gluten','Glúten',1,FALSE),('restricoes','lactose','Lactose / laticínios',2,FALSE),('restricoes','ovos','Ovos',3,FALSE),('restricoes','castanhas','Castanhas e amendoim',4,FALSE),('restricoes','frutos_mar','Frutos do mar',5,FALSE),('restricoes','nenhuma','Nenhuma',6,TRUE),
('culinarias','brasileira','Brasileira',1,FALSE),('culinarias','nordestina','Nordestina',2,FALSE),('culinarias','italiana','Italiana',3,FALSE),('culinarias','japonesa','Japonesa',4,FALSE),('culinarias','mexicana','Mexicana',5,FALSE),('culinarias','arabe','Árabe',6,FALSE),('culinarias','chinesa','Chinesa',7,FALSE),('culinarias','mediterranea','Mediterrânea',8,FALSE),
('pratos','cafe_manha','Cafés da manhã',1,FALSE),('pratos','saladas','Saladas',2,FALSE),('pratos','frango','Frango',3,FALSE),('pratos','carne','Carnes',4,FALSE),('pratos','peixes','Peixes',5,FALSE),('pratos','massas','Massas',6,FALSE),('pratos','sopas','Sopas',7,FALSE),('pratos','lanches','Lanches',8,FALSE),('pratos','sobremesas','Sobremesas',9,FALSE),
('evento','ferias','Férias',1,FALSE),('evento','casamento','Casamento',2,FALSE),('evento','aniversario','Aniversário',3,FALSE),('evento','familia','Evento em família',4,FALSE),('evento','outro','Outro evento',5,FALSE),('evento','nenhum','Nenhum evento por enquanto',6,FALSE),
('sono','menos_5','Menos de 5 horas',1,FALSE),('sono','5_6','5 a 6 horas',2,FALSE),('sono','7_8','7 a 8 horas',3,FALSE),('sono','mais_8','Mais de 8 horas',4,FALSE),
('agua','cafe_cha','Só tomo café ou chá',1,FALSE),('agua','ate_2','Cerca de 2 copos',2,FALSE),('agua','2_6','2 a 6 copos',3,FALSE),('agua','mais_6','Mais de 6 copos',4,FALSE),
('dificuldades','emocao','Comer por emoção',1,FALSE),('dificuldades','tedio','Comer por tédio',2,FALSE),('dificuldades','noite','Beliscar tarde da noite',3,FALSE),('dificuldades','pular','Pular refeições',4,FALSE),('dificuldades','nenhuma','Nenhuma destas',5,TRUE);

INSERT INTO quiz_opcao (quiz_pergunta_id, codigo, texto, ordem, exclusiva)
SELECT p.id, t.codigo, t.texto, t.ordem, t.exclusiva
FROM tmp_opcao t JOIN quiz_pergunta p ON p.codigo = t.pergunta AND p.quiz_versao_id = @v;

DROP TEMPORARY TABLE tmp_opcao;
