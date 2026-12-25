-- Etapa 03B/03D (CHG-021): receitas iniciais, alérgenos e plano alimentar gerado.
-- Receitas em RASCUNHO: quantidades por 1 porção, ingredientes da TACO; nutrição calculada pelo sistema
-- a partir dos ingredientes (nunca digitada). Revisão por nutricionista pendente.

CREATE TABLE alimento_alergeno (
    alimento_id BIGINT NOT NULL,
    alergeno VARCHAR(20) NOT NULL,
    PRIMARY KEY (alimento_id, alergeno),
    CONSTRAINT ck_alimento_alergeno CHECK (alergeno IN ('gluten', 'lactose', 'ovos', 'castanhas', 'frutos_mar', 'peixe')),
    CONSTRAINT fk_alimento_alergeno FOREIGN KEY (alimento_id) REFERENCES alimento (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE receita (
    id BIGINT NOT NULL AUTO_INCREMENT,
    codigo VARCHAR(60) NOT NULL,
    nome VARCHAR(120) NOT NULL,
    refeicoes VARCHAR(40) NOT NULL,
    tempo_min INT NOT NULL,
    dificuldade VARCHAR(16) NOT NULL,
    contem_carne BOOLEAN NOT NULL,
    contem_peixe BOOLEAN NOT NULL,
    vegana BOOLEAN NOT NULL,
    modo_preparo TEXT NOT NULL,
    status VARCHAR(16) NOT NULL,
    versao INT NOT NULL DEFAULT 1,
    criado_em DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_receita_codigo UNIQUE (codigo, versao),
    CONSTRAINT ck_receita_dificuldade CHECK (dificuldade IN ('basico', 'intermediario', 'avancado')),
    CONSTRAINT ck_receita_status CHECK (status IN ('rascunho', 'revisada', 'inativa'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE receita_ingrediente (
    id BIGINT NOT NULL AUTO_INCREMENT,
    receita_id BIGINT NOT NULL,
    alimento_id BIGINT NOT NULL,
    quantidade_g DECIMAL(8,2) NOT NULL,
    medida_caseira VARCHAR(80) NOT NULL,
    ordem INT NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT ck_receita_ingrediente_qtd CHECK (quantidade_g > 0),
    CONSTRAINT fk_receita_ingrediente_receita FOREIGN KEY (receita_id) REFERENCES receita (id) ON DELETE RESTRICT,
    CONSTRAINT fk_receita_ingrediente_alimento FOREIGN KEY (alimento_id) REFERENCES alimento (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Plano gerado: snapshot imutável (metas, refeições, nutrientes, validação). Novo plano = nova linha.
CREATE TABLE plano_alimentar (
    id BIGINT NOT NULL AUTO_INCREMENT,
    public_id CHAR(36) NOT NULL,
    usuario_id BIGINT NOT NULL,
    estado VARCHAR(16) NOT NULL,
    versao_regras VARCHAR(40) NOT NULL,
    modo_teste BOOLEAN NOT NULL,
    snapshot_cifrado MEDIUMBLOB NOT NULL,
    gerado_em DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_plano_public UNIQUE (public_id),
    CONSTRAINT ck_plano_estado CHECK (estado IN ('ativo', 'substituido', 'revisao_necessaria')),
    CONSTRAINT fk_plano_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX ix_plano_usuario ON plano_alimentar (usuario_id, estado);

SET @taco = (SELECT id FROM fonte_nutricional WHERE codigo = 'TACO' ORDER BY id LIMIT 1);

-- Alérgenos dos alimentos usados nas receitas (marcação inicial, revisão pendente).
INSERT INTO alimento_alergeno (alimento_id, alergeno)
SELECT a.id, m.alergeno FROM alimento a JOIN (
  SELECT 53 c, 'gluten' alergeno UNION ALL SELECT 52, 'gluten' UNION ALL SELECT 63, 'gluten'
  UNION ALL SELECT 7, 'gluten' UNION ALL SELECT 40, 'gluten' UNION ALL SELECT 136, 'gluten' UNION ALL SELECT 136, 'ovos'
  UNION ALL SELECT 448, 'lactose' UNION ALL SELECT 461, 'lactose' UNION ALL SELECT 463, 'lactose'
  UNION ALL SELECT 456, 'lactose' UNION ALL SELECT 261, 'lactose' UNION ALL SELECT 551, 'lactose'
  UNION ALL SELECT 140, 'lactose' UNION ALL SELECT 140, 'ovos'
  UNION ALL SELECT 488, 'ovos' UNION ALL SELECT 490, 'ovos' UNION ALL SELECT 539, 'ovos'
  UNION ALL SELECT 589, 'castanhas'
  UNION ALL SELECT 277, 'peixe' UNION ALL SELECT 318, 'peixe'
) m ON m.c = a.codigo_fonte WHERE a.fonte_id = @taco;

-- Receitas: refeicoes = cafe | lanche | principal (almoço/jantar), separadas por vírgula.
INSERT INTO receita (codigo, nome, refeicoes, tempo_min, dificuldade, contem_carne, contem_peixe, vegana, modo_preparo, status, criado_em) VALUES
('pao_ovo_cafe', 'Pão francês com ovo cozido e café', 'cafe', 12, 'basico', FALSE, FALSE, FALSE, 'Cozinhe o ovo por 10 minutos em água fervente. Sirva com o pão e o café sem açúcar.', 'rascunho', UTC_TIMESTAMP(6)),
('pao_minas_mamao', 'Pão com queijo minas, mamão e café', 'cafe', 5, 'basico', FALSE, FALSE, FALSE, 'Abra o pão e recheie com o queijo minas. Sirva com o mamão em cubos e o café sem açúcar.', 'rascunho', UTC_TIMESTAMP(6)),
('iogurte_aveia_banana', 'Iogurte natural com aveia e banana', 'cafe,lanche', 3, 'basico', FALSE, FALSE, FALSE, 'Coloque o iogurte em uma tigela, acrescente a banana em rodelas e polvilhe a aveia.', 'rascunho', UTC_TIMESTAMP(6)),
('tapioca_ovo', 'Tapioca com ovo cozido', 'cafe', 12, 'basico', FALSE, FALSE, FALSE, 'Prepare a tapioca na frigideira antiaderente. Recheie com o ovo cozido amassado.', 'rascunho', UTC_TIMESTAMP(6)),
('cuscuz_ovo', 'Cuscuz de milho com ovo e café', 'cafe', 15, 'basico', FALSE, FALSE, FALSE, 'Prepare o cuscuz no vapor. Sirva com o ovo cozido e o café sem açúcar.', 'rascunho', UTC_TIMESTAMP(6)),
('pao_integral_abacate', 'Pão integral com abacate e tomate', 'cafe,lanche', 5, 'basico', FALSE, FALSE, TRUE, 'Amasse o abacate com uma pitada de sal e espalhe no pão. Cubra com rodelas de tomate.', 'rascunho', UTC_TIMESTAMP(6)),
('vitamina_banana_aveia', 'Vitamina de banana com aveia', 'cafe,lanche', 5, 'basico', FALSE, FALSE, FALSE, 'Bata no liquidificador o leite em pó com 200 ml de água, a banana e a aveia.', 'rascunho', UTC_TIMESTAMP(6)),
('maca_castanha', 'Maçã com castanha-do-pará', 'lanche', 2, 'basico', FALSE, FALSE, TRUE, 'Lave a maçã e sirva com as castanhas.', 'rascunho', UTC_TIMESTAMP(6)),
('banana_aveia_mel', 'Banana amassada com aveia e mel', 'cafe,lanche', 3, 'basico', FALSE, FALSE, FALSE, 'Amasse a banana com um garfo, misture a aveia e regue com o mel.', 'rascunho', UTC_TIMESTAMP(6)),
('iogurte_morango', 'Iogurte com morango e mel', 'lanche', 3, 'basico', FALSE, FALSE, FALSE, 'Misture o iogurte com os morangos picados e o mel.', 'rascunho', UTC_TIMESTAMP(6)),
('laranja_torrada_minas', 'Laranja com torrada e queijo minas', 'lanche', 3, 'basico', FALSE, FALSE, FALSE, 'Sirva a laranja descascada com as torradas e o queijo minas.', 'rascunho', UTC_TIMESTAMP(6)),
('pao_de_queijo_cafe', 'Pão de queijo com café', 'lanche', 2, 'basico', FALSE, FALSE, FALSE, 'Aqueça o pão de queijo e sirva com café sem açúcar.', 'rascunho', UTC_TIMESTAMP(6)),
('mamao_aveia', 'Mamão com aveia', 'cafe,lanche', 3, 'basico', FALSE, FALSE, TRUE, 'Corte o mamão e polvilhe a aveia.', 'rascunho', UTC_TIMESTAMP(6)),
('tapioca_minas', 'Tapioca com queijo minas', 'lanche,cafe', 10, 'basico', FALSE, FALSE, FALSE, 'Prepare a tapioca e recheie com o queijo minas.', 'rascunho', UTC_TIMESTAMP(6)),
('sanduiche_atum', 'Sanduíche integral de atum', 'lanche', 5, 'basico', FALSE, TRUE, FALSE, 'Escorra o atum e monte o sanduíche com tomate e alface.', 'rascunho', UTC_TIMESTAMP(6)),
('melancia_castanha', 'Melancia com castanha-do-pará', 'lanche', 2, 'basico', FALSE, FALSE, TRUE, 'Sirva a melancia em cubos com as castanhas.', 'rascunho', UTC_TIMESTAMP(6)),
('arroz_feijao_frango', 'Arroz, feijão, frango grelhado e salada', 'principal', 30, 'basico', TRUE, FALSE, FALSE, 'Grelhe o peito de frango temperado com alho e sal. Sirva com arroz, feijão, alface e tomate.', 'rascunho', UTC_TIMESTAMP(6)),
('arroz_feijao_patinho', 'Arroz, feijão, bife de patinho e salada', 'principal', 30, 'basico', TRUE, FALSE, FALSE, 'Grelhe o bife de patinho. Sirva com arroz, feijão, alface e cenoura ralada.', 'rascunho', UTC_TIMESTAMP(6)),
('integral_preto_frango_brocolis', 'Arroz integral, feijão preto, frango e brócolis', 'principal', 35, 'basico', TRUE, FALSE, FALSE, 'Grelhe o frango e cozinhe o brócolis no vapor por 5 minutos. Sirva com arroz integral e feijão preto.', 'rascunho', UTC_TIMESTAMP(6)),
('sardinha_batata_salada', 'Sardinha assada com batata e salada', 'principal', 35, 'basico', FALSE, TRUE, FALSE, 'Asse a sardinha a 200 °C por 20 minutos. Sirva com batata cozida, tomate e pepino.', 'rascunho', UTC_TIMESTAMP(6)),
('macarrao_carne_moida', 'Macarrão com carne moída e abobrinha', 'principal', 30, 'basico', TRUE, FALSE, FALSE, 'Cozinhe o macarrão. Refogue a carne moída com o extrato de tomate. Sirva com abobrinha refogada.', 'rascunho', UTC_TIMESTAMP(6)),
('batata_doce_frango_couve', 'Batata-doce, frango e couve refogada', 'principal', 35, 'basico', TRUE, FALSE, FALSE, 'Cozinhe a batata-doce, grelhe o frango e refogue a couve fatiada.', 'rascunho', UTC_TIMESTAMP(6)),
('mandioca_patinho_salada', 'Mandioca cozida com patinho e salada', 'principal', 40, 'basico', TRUE, FALSE, FALSE, 'Cozinhe a mandioca até ficar macia. Grelhe o patinho. Sirva com alface e tomate.', 'rascunho', UTC_TIMESTAMP(6)),
('lentilha_arroz_legumes', 'Lentilha com arroz integral e legumes', 'principal', 40, 'basico', FALSE, FALSE, TRUE, 'Cozinhe a lentilha. Sirva com arroz integral, cenoura cozida, abobrinha refogada e alface.', 'rascunho', UTC_TIMESTAMP(6)),
('ovo_arroz_feijao', 'Ovo frito, arroz, feijão e salada', 'principal', 20, 'basico', FALSE, FALSE, FALSE, 'Frite os ovos em frigideira antiaderente. Sirva com arroz, feijão, alface e tomate.', 'rascunho', UTC_TIMESTAMP(6)),
('salada_atum_batata', 'Salada de atum com batata e ovo', 'principal', 25, 'basico', FALSE, TRUE, FALSE, 'Cozinhe a batata e o ovo. Misture com o atum escorrido, tomate e alface.', 'rascunho', UTC_TIMESTAMP(6)),
('cuscuz_sardinha', 'Cuscuz com sardinha assada', 'principal', 30, 'basico', FALSE, TRUE, FALSE, 'Prepare o cuscuz no vapor e sirva com a sardinha assada e tomate.', 'rascunho', UTC_TIMESTAMP(6)),
('tropeiro_arroz_couve', 'Feijão tropeiro com arroz e couve', 'principal', 45, 'intermediario', TRUE, FALSE, FALSE, 'Prepare o feijão tropeiro. Sirva com arroz e couve refogada.', 'rascunho', UTC_TIMESTAMP(6)),
('frango_acafrao_chuchu', 'Frango com açafrão, arroz e chuchu', 'principal', 40, 'intermediario', TRUE, FALSE, FALSE, 'Prepare o frango com açafrão. Sirva com arroz e chuchu cozido.', 'rascunho', UTC_TIMESTAMP(6)),
('vaca_atolada_salada', 'Vaca atolada com salada', 'principal', 60, 'intermediario', TRUE, FALSE, FALSE, 'Prepare a vaca atolada (carne com mandioca). Sirva com alface.', 'rascunho', UTC_TIMESTAMP(6)),
('quibebe_arroz', 'Quibebe com arroz', 'principal', 45, 'intermediario', TRUE, FALSE, FALSE, 'Prepare o quibebe e sirva com arroz.', 'rascunho', UTC_TIMESTAMP(6)),
('legumes_vapor_frango', 'Legumes no vapor, frango e batata-doce', 'principal', 35, 'basico', TRUE, FALSE, FALSE, 'Cozinhe os legumes no vapor, grelhe o frango e cozinhe a batata-doce.', 'rascunho', UTC_TIMESTAMP(6)),
('ovos_espinafre_pao', 'Ovos cozidos com espinafre e pão integral', 'principal,cafe', 15, 'basico', FALSE, FALSE, FALSE, 'Cozinhe os ovos e refogue o espinafre. Sirva com o pão integral.', 'rascunho', UTC_TIMESTAMP(6)),
('prato_vegano', 'Arroz integral, feijão preto, couve e batata-doce', 'principal', 40, 'basico', FALSE, FALSE, TRUE, 'Cozinhe a batata-doce e refogue a couve. Sirva com arroz integral e feijão preto.', 'rascunho', UTC_TIMESTAMP(6)),
('salada_grao_bico', 'Salada de grão-de-bico', 'principal', 60, 'basico', FALSE, FALSE, TRUE, 'Deixe o grão-de-bico de molho por 8 horas e cozinhe até ficar macio. Misture com tomate, pepino e cebola.', 'rascunho', UTC_TIMESTAMP(6)),
('polenta_carne', 'Polenta com carne moída', 'principal', 30, 'basico', TRUE, FALSE, FALSE, 'Aqueça a polenta. Refogue a carne moída com o extrato de tomate e sirva por cima.', 'rascunho', UTC_TIMESTAMP(6)),
('nhoque_carne', 'Nhoque com molho de carne', 'principal', 30, 'intermediario', TRUE, FALSE, FALSE, 'Cozinhe o nhoque. Refogue a carne moída com o extrato de tomate e misture.', 'rascunho', UTC_TIMESTAMP(6)),
('coxa_arroz_feijao_beterraba', 'Coxa de frango, arroz, feijão e beterraba', 'principal', 45, 'basico', TRUE, FALSE, FALSE, 'Cozinhe a coxa de frango sem pele. Sirva com arroz, feijão e beterraba cozida.', 'rascunho', UTC_TIMESTAMP(6)),
('patinho_batata_legumes', 'Patinho grelhado, batata e legumes', 'principal', 35, 'basico', TRUE, FALSE, FALSE, 'Grelhe o patinho. Sirva com batata cozida, cenoura e chuchu cozidos.', 'rascunho', UTC_TIMESTAMP(6)),
('polenta_frango', 'Polenta com frango e salada', 'principal', 30, 'basico', TRUE, FALSE, FALSE, 'Aqueça a polenta e grelhe o frango. Sirva com alface e tomate.', 'rascunho', UTC_TIMESTAMP(6));

CREATE TEMPORARY TABLE tmp_ing (receita VARCHAR(60), alimento INT, gramas DECIMAL(8,2), medida VARCHAR(80), ordem INT);
INSERT INTO tmp_ing VALUES
('pao_ovo_cafe',53,50,'1 pão francês',1),('pao_ovo_cafe',488,50,'1 ovo',2),('pao_ovo_cafe',471,100,'1 xícara de café',3),
('pao_minas_mamao',53,50,'1 pão francês',1),('pao_minas_mamao',461,30,'1 fatia média',2),('pao_minas_mamao',226,150,'1/2 mamão papaia',3),('pao_minas_mamao',471,100,'1 xícara de café',4),
('iogurte_aveia_banana',448,170,'1 pote',1),('iogurte_aveia_banana',7,30,'3 colheres de sopa',2),('iogurte_aveia_banana',182,80,'1 banana',3),
('tapioca_ovo',551,80,'1 tapioca média',1),('tapioca_ovo',488,50,'1 ovo',2),
('cuscuz_ovo',533,150,'1 prato raso',1),('cuscuz_ovo',488,50,'1 ovo',2),('cuscuz_ovo',471,100,'1 xícara de café',3),
('pao_integral_abacate',52,50,'2 fatias',1),('pao_integral_abacate',163,60,'2 colheres de sopa',2),('pao_integral_abacate',157,40,'3 rodelas',3),
('vitamina_banana_aveia',456,20,'2 colheres de sopa',1),('vitamina_banana_aveia',182,80,'1 banana',2),('vitamina_banana_aveia',7,20,'2 colheres de sopa',3),
('maca_castanha',222,130,'1 maçã',1),('maca_castanha',589,15,'3 castanhas',2),
('banana_aveia_mel',182,100,'1 banana grande',1),('banana_aveia_mel',7,20,'2 colheres de sopa',2),('banana_aveia_mel',507,10,'1 colher de chá',3),
('iogurte_morango',448,170,'1 pote',1),('iogurte_morango',239,100,'8 morangos',2),('iogurte_morango',507,10,'1 colher de chá',3),
('laranja_torrada_minas',214,150,'1 laranja',1),('laranja_torrada_minas',63,30,'3 torradas',2),('laranja_torrada_minas',461,20,'1 fatia fina',3),
('pao_de_queijo_cafe',140,60,'3 pães de queijo pequenos',1),('pao_de_queijo_cafe',471,100,'1 xícara de café',2),
('mamao_aveia',226,200,'1/2 mamão papaia grande',1),('mamao_aveia',7,20,'2 colheres de sopa',2),
('tapioca_minas',551,80,'1 tapioca média',1),('tapioca_minas',461,30,'1 fatia média',2),
('sanduiche_atum',52,50,'2 fatias',1),('sanduiche_atum',277,50,'1/2 lata',2),('sanduiche_atum',157,30,'2 rodelas',3),('sanduiche_atum',78,15,'2 folhas',4),
('melancia_castanha',235,250,'1 fatia grande',1),('melancia_castanha',589,10,'2 castanhas',2),
('arroz_feijao_frango',3,120,'4 colheres de sopa',1),('arroz_feijao_frango',561,100,'1 concha',2),('arroz_feijao_frango',410,100,'1 filé médio',3),('arroz_feijao_frango',78,30,'4 folhas',4),('arroz_feijao_frango',157,50,'4 rodelas',5),
('arroz_feijao_patinho',3,120,'4 colheres de sopa',1),('arroz_feijao_patinho',561,100,'1 concha',2),('arroz_feijao_patinho',377,100,'1 bife médio',3),('arroz_feijao_patinho',110,40,'2 colheres de sopa ralada',4),('arroz_feijao_patinho',78,30,'4 folhas',5),
('integral_preto_frango_brocolis',1,120,'4 colheres de sopa',1),('integral_preto_frango_brocolis',567,100,'1 concha',2),('integral_preto_frango_brocolis',410,100,'1 filé médio',3),('integral_preto_frango_brocolis',100,80,'4 ramos',4),
('sardinha_batata_salada',318,100,'2 sardinhas',1),('sardinha_batata_salada',91,150,'1 batata grande',2),('sardinha_batata_salada',157,50,'4 rodelas',3),('sardinha_batata_salada',142,50,'6 rodelas',4),
('macarrao_carne_moida',40,70,'70 g cru (1 prato cozido)',1),('macarrao_carne_moida',326,80,'3 colheres de sopa',2),('macarrao_carne_moida',158,20,'1 colher de sopa',3),('macarrao_carne_moida',72,80,'3 colheres de sopa',4),
('batata_doce_frango_couve',88,150,'1 batata-doce média',1),('batata_doce_frango_couve',410,120,'1 filé grande',2),('batata_doce_frango_couve',116,50,'2 colheres de sopa',3),
('mandioca_patinho_salada',129,150,'3 pedaços médios',1),('mandioca_patinho_salada',377,100,'1 bife médio',2),('mandioca_patinho_salada',78,30,'4 folhas',3),('mandioca_patinho_salada',157,50,'4 rodelas',4),
('lentilha_arroz_legumes',1,120,'4 colheres de sopa',1),('lentilha_arroz_legumes',577,120,'1 concha cheia',2),('lentilha_arroz_legumes',109,60,'3 colheres de sopa',3),('lentilha_arroz_legumes',72,80,'3 colheres de sopa',4),('lentilha_arroz_legumes',78,30,'4 folhas',5),
('ovo_arroz_feijao',490,100,'2 ovos',1),('ovo_arroz_feijao',3,100,'3 colheres de sopa',2),('ovo_arroz_feijao',561,100,'1 concha',3),('ovo_arroz_feijao',78,30,'4 folhas',4),('ovo_arroz_feijao',157,50,'4 rodelas',5),
('salada_atum_batata',277,60,'1/2 lata',1),('salada_atum_batata',91,120,'1 batata média',2),('salada_atum_batata',488,50,'1 ovo',3),('salada_atum_batata',157,60,'5 rodelas',4),('salada_atum_batata',78,40,'5 folhas',5),
('cuscuz_sardinha',533,150,'1 prato raso',1),('cuscuz_sardinha',318,80,'1 sardinha e meia',2),('cuscuz_sardinha',157,50,'4 rodelas',3),
('tropeiro_arroz_couve',539,150,'1 escumadeira cheia',1),('tropeiro_arroz_couve',3,80,'3 colheres de sopa',2),('tropeiro_arroz_couve',116,50,'2 colheres de sopa',3),
('frango_acafrao_chuchu',541,150,'2 pedaços',1),('frango_acafrao_chuchu',3,120,'4 colheres de sopa',2),('frango_acafrao_chuchu',112,80,'3 colheres de sopa',3),
('vaca_atolada_salada',553,250,'1 prato fundo',1),('vaca_atolada_salada',78,30,'4 folhas',2),
('quibebe_arroz',544,200,'1 prato fundo',1),('quibebe_arroz',3,100,'3 colheres de sopa',2),
('legumes_vapor_frango',546,150,'1 pires cheio',1),('legumes_vapor_frango',410,100,'1 filé médio',2),('legumes_vapor_frango',88,100,'1 batata-doce pequena',3),
('ovos_espinafre_pao',488,100,'2 ovos',1),('ovos_espinafre_pao',120,80,'3 colheres de sopa',2),('ovos_espinafre_pao',52,50,'2 fatias',3),
('prato_vegano',1,120,'4 colheres de sopa',1),('prato_vegano',567,120,'1 concha cheia',2),('prato_vegano',116,60,'3 colheres de sopa',3),('prato_vegano',88,120,'1 batata-doce média',4),
('salada_grao_bico',575,60,'60 g cru (1 concha cozida)',1),('salada_grao_bico',157,80,'1 tomate',2),('salada_grao_bico',142,80,'1/2 pepino',3),('salada_grao_bico',107,20,'1 colher de sopa',4),
('polenta_carne',62,180,'2 fatias grossas',1),('polenta_carne',326,80,'3 colheres de sopa',2),('polenta_carne',158,15,'1 colher de sopa',3),
('nhoque_carne',136,200,'1 prato raso',1),('nhoque_carne',326,70,'3 colheres de sopa',2),('nhoque_carne',158,20,'1 colher de sopa',3),
('coxa_arroz_feijao_beterraba',398,120,'2 coxas pequenas',1),('coxa_arroz_feijao_beterraba',3,120,'4 colheres de sopa',2),('coxa_arroz_feijao_beterraba',561,100,'1 concha',3),('coxa_arroz_feijao_beterraba',97,60,'3 colheres de sopa',4),
('patinho_batata_legumes',377,100,'1 bife médio',1),('patinho_batata_legumes',91,150,'1 batata grande',2),('patinho_batata_legumes',109,60,'3 colheres de sopa',3),('patinho_batata_legumes',112,60,'2 colheres de sopa',4),
('polenta_frango',62,180,'2 fatias grossas',1),('polenta_frango',410,100,'1 filé médio',2),('polenta_frango',78,30,'4 folhas',3),('polenta_frango',157,50,'4 rodelas',4);

INSERT INTO receita_ingrediente (receita_id, alimento_id, quantidade_g, medida_caseira, ordem)
SELECT r.id, a.id, t.gramas, t.medida, t.ordem
FROM tmp_ing t
JOIN receita r ON r.codigo = t.receita
JOIN alimento a ON a.codigo_fonte = t.alimento AND a.fonte_id = @taco;

DROP TEMPORARY TABLE tmp_ing;
