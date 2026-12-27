-- CHG-041: revisão nutricional das receitas (proposta, pendente de validação por nutricionista).
--  * Mais proteína no café (2 ovos em vez de 1) e frango com açafrão em porção maior;
--  * azeite nos pratos grelhados e saladas (gordura boa e tempero que faltavam);
--  * quibebe refeito com abóbora e carne moída (o prato pronto da TACO não tem macros completos);
--  * pão de queijo sai (muita gordura, pouca proteína);
--  * modos de preparo detalhados onde estavam genéricos;
--  * 30 receitas novas: peixes, porco, peru, músculo, lagarto, fígado, camarão, ricota, tofu e leguminosas.
-- Planos já gerados não mudam (snapshot); as alterações valem para os próximos planos.

SET @taco = (SELECT id FROM fonte_nutricional WHERE codigo = 'TACO' ORDER BY id LIMIT 1);

-- Alérgenos dos alimentos novos.
INSERT IGNORE INTO alimento_alergeno (alimento_id, alergeno)
SELECT a.id, m.alergeno FROM alimento a JOIN (
  SELECT 449 c, 'lactose' alergeno UNION ALL SELECT 469, 'lactose' UNION ALL SELECT 463, 'lactose'
  UNION ALL SELECT 489, 'ovos' UNION ALL SELECT 486, 'ovos'
  UNION ALL SELECT 301, 'peixe' UNION ALL SELECT 276, 'peixe' UNION ALL SELECT 317, 'peixe'
  UNION ALL SELECT 284, 'frutos_mar' UNION ALL SELECT 597, 'castanhas' UNION ALL SELECT 518, 'gluten'
) m ON m.c = a.codigo_fonte WHERE a.fonte_id = @taco;

-- ---------- Ajustes nas receitas existentes ----------

-- Café com 2 ovos (cerca de 13 g de proteína a mais).
UPDATE receita_ingrediente ri JOIN receita r ON r.id = ri.receita_id
JOIN alimento a ON a.id = ri.alimento_id AND a.codigo_fonte = 488
SET ri.quantidade_g = 100, ri.medida_caseira = '2 ovos'
WHERE r.codigo IN ('pao_ovo_cafe', 'tapioca_ovo', 'cuscuz_ovo');
UPDATE receita SET nome = 'Pão francês com ovos cozidos e café' WHERE codigo = 'pao_ovo_cafe';
UPDATE receita SET nome = 'Cuscuz de milho com ovos e café' WHERE codigo = 'cuscuz_ovo';
UPDATE receita SET nome = 'Tapioca com ovos e tomate',
       modo_preparo = 'Cozinhe os ovos por 10 minutos. Espalhe a goma na frigideira antiaderente e, quando firmar, recheie com os ovos amassados e o tomate picado.'
WHERE codigo = 'tapioca_ovo';

-- Frango com açafrão: porção maior (150 g do prato tinha só 15 g de proteína).
UPDATE receita_ingrediente ri JOIN receita r ON r.id = ri.receita_id
JOIN alimento a ON a.id = ri.alimento_id AND a.codigo_fonte = 541
SET ri.quantidade_g = 220, ri.medida_caseira = '3 pedaços com molho'
WHERE r.codigo = 'frango_acafrao_chuchu';

-- Pão de queijo: 60 g têm 15 g de gordura e 3 g de proteína.
UPDATE receita SET status = 'inativa' WHERE codigo = 'pao_de_queijo_cafe';

-- Quibebe refeito com ingredientes da TACO.
DELETE ri FROM receita_ingrediente ri JOIN receita r ON r.id = ri.receita_id
JOIN alimento a ON a.id = ri.alimento_id AND a.codigo_fonte = 544
WHERE r.codigo = 'quibebe_arroz';
UPDATE receita SET nome = 'Quibebe de abóbora com carne moída e arroz', tempo_min = 35, dificuldade = 'basico',
       modo_preparo = 'Refogue a cebola, junte a carne moída e deixe dourar. Acrescente a abóbora em cubos com meio copo de água e cozinhe até desmanchar. Sirva com o arroz.'
WHERE codigo = 'quibebe_arroz';

-- Preparos que estavam genéricos.
UPDATE receita SET modo_preparo = 'Refogue a cebola e o alho, junte o feijão cozido e escorrido, a farinha de mandioca e a couve. Sirva com o arroz e a couve refogada.' WHERE codigo = 'tropeiro_arroz_couve';
UPDATE receita SET modo_preparo = 'Tempere o frango com alho, sal e açafrão-da-terra. Doure na panela, junte água e cozinhe tampado por 25 minutos. Sirva com arroz e chuchu cozido.' WHERE codigo = 'frango_acafrao_chuchu';
UPDATE receita SET modo_preparo = 'Cozinhe a carne na pressão com alho e cebola por 30 minutos. Junte a mandioca e cozinhe até ficar macia e cremosa. Sirva com as folhas de alface.' WHERE codigo = 'vaca_atolada_salada';

CREATE TEMPORARY TABLE tmp_ing (receita VARCHAR(60), alimento INT, gramas DECIMAL(8,2), medida VARCHAR(80), ordem INT);
INSERT INTO tmp_ing VALUES
('tapioca_ovo',157,40,'3 rodelas picadas',3),
('quibebe_arroz',64,150,'1 xícara em cubos',2),('quibebe_arroz',326,80,'3 colheres de sopa',3),('quibebe_arroz',107,20,'1 colher de sopa picada',4),
-- Azeite no tempero dos grelhados e das saladas.
('arroz_feijao_frango',260,5,'1 colher de chá de azeite',6),
('arroz_feijao_patinho',260,5,'1 colher de chá de azeite',6),
('integral_preto_frango_brocolis',260,5,'1 colher de chá de azeite',5),
('sardinha_batata_salada',260,5,'1 colher de chá de azeite',5),
('mandioca_patinho_salada',260,5,'1 colher de chá de azeite',5),
('polenta_frango',260,5,'1 colher de chá de azeite',5),
('legumes_vapor_frango',260,5,'1 colher de chá de azeite',4),
('salada_grao_bico',260,7,'1 colher de sobremesa de azeite',5),
('lentilha_arroz_legumes',260,5,'1 colher de chá de azeite',6);

INSERT INTO receita_ingrediente (receita_id, alimento_id, quantidade_g, medida_caseira, ordem)
SELECT r.id, a.id, t.gramas, t.medida, t.ordem
FROM tmp_ing t JOIN receita r ON r.codigo = t.receita
JOIN alimento a ON a.codigo_fonte = t.alimento AND a.fonte_id = @taco;
DELETE FROM tmp_ing;

-- ---------- Receitas novas ----------
INSERT INTO receita (codigo, nome, refeicoes, tempo_min, dificuldade, contem_carne, contem_peixe, vegana, modo_preparo, status, criado_em) VALUES
-- Café da manhã
('omelete_espinafre_minas', 'Omelete de espinafre e queijo minas com pão integral', 'cafe,lanche', 10, 'basico', FALSE, FALSE, FALSE, 'Bata os ovos com uma pitada de sal, junte o espinafre picado e o queijo em cubos. Cozinhe em frigideira untada com o azeite, dobrando ao meio. Sirva com o pão e o tomate.', 'rascunho', UTC_TIMESTAMP(6)),
('crepioca_frango', 'Crepioca de frango desfiado', 'cafe,lanche', 12, 'basico', TRUE, FALSE, FALSE, 'Misture o ovo com a goma de tapioca e uma pitada de sal. Despeje na frigideira antiaderente, vire quando firmar e recheie com o frango desfiado e o tomate.', 'rascunho', UTC_TIMESTAMP(6)),
('pao_ricota_tomate', 'Pão integral com ricota temperada e tomate', 'cafe,lanche', 5, 'basico', FALSE, FALSE, FALSE, 'Amasse a ricota com sal, orégano e um fio de azeite. Espalhe no pão e cubra com rodelas de tomate.', 'rascunho', UTC_TIMESTAMP(6)),
('mingau_aveia_banana', 'Mingau de aveia com banana', 'cafe', 8, 'basico', FALSE, FALSE, FALSE, 'Dissolva o leite em pó em 200 ml de água, junte a aveia e cozinhe mexendo por 3 minutos. Sirva com a banana em rodelas e canela a gosto.', 'rascunho', UTC_TIMESTAMP(6)),
('cuscuz_frango', 'Cuscuz nordestino com frango desfiado', 'cafe,principal', 20, 'basico', TRUE, FALSE, FALSE, 'Prepare o cuscuz no vapor. Refogue a cebola e o tomate, junte o frango cozido desfiado e sirva sobre o cuscuz.', 'rascunho', UTC_TIMESTAMP(6)),
('ovos_mexidos_mamao', 'Ovos mexidos com pão integral e mamão', 'cafe', 8, 'basico', FALSE, FALSE, FALSE, 'Mexa os ovos na frigideira com o azeite e uma pitada de sal até firmarem. Sirva com o pão e o mamão.', 'rascunho', UTC_TIMESTAMP(6)),
('iogurte_mamao_nozes', 'Iogurte desnatado com mamão, aveia e nozes', 'cafe,lanche', 3, 'basico', FALSE, FALSE, FALSE, 'Coloque o iogurte na tigela, junte o mamão em cubos, a aveia e as nozes picadas.', 'rascunho', UTC_TIMESTAMP(6)),
('vitamina_morango_proteica', 'Vitamina de morango, banana e aveia', 'cafe,lanche', 5, 'basico', FALSE, FALSE, FALSE, 'Bata no liquidificador o leite em pó com 250 ml de água gelada, os morangos, a banana e a aveia.', 'rascunho', UTC_TIMESTAMP(6)),
-- Lanches
('sanduiche_frango_ricota', 'Sanduíche integral de frango com ricota e cenoura', 'lanche', 10, 'basico', TRUE, FALSE, FALSE, 'Misture o frango desfiado com a ricota e a cenoura ralada. Recheie o pão com a pasta e as folhas de alface.', 'rascunho', UTC_TIMESTAMP(6)),
('iogurte_banana_linhaca', 'Iogurte natural com banana e linhaça', 'lanche,cafe', 3, 'basico', FALSE, FALSE, FALSE, 'Coloque o iogurte na tigela, acrescente a banana em rodelas e polvilhe a linhaça.', 'rascunho', UTC_TIMESTAMP(6)),
('ovos_laranja', 'Ovos cozidos com laranja', 'lanche', 12, 'basico', FALSE, FALSE, FALSE, 'Cozinhe os ovos por 10 minutos em água fervente. Sirva com a laranja descascada.', 'rascunho', UTC_TIMESTAMP(6)),
('pera_nozes', 'Pera com nozes', 'lanche', 2, 'basico', FALSE, FALSE, TRUE, 'Lave a pera e sirva com as nozes.', 'rascunho', UTC_TIMESTAMP(6)),
('kiwi_iogurte_aveia', 'Kiwi com iogurte desnatado e aveia', 'lanche', 3, 'basico', FALSE, FALSE, FALSE, 'Pique o kiwi sobre o iogurte e polvilhe a aveia.', 'rascunho', UTC_TIMESTAMP(6)),
-- Almoço e jantar
('merluza_abobora_brocolis', 'Merluza assada com abóbora e brócolis', 'principal', 35, 'basico', FALSE, TRUE, FALSE, 'Tempere a merluza com limão, alho e sal e asse a 200 °C por 20 minutos. Cozinhe a abóbora e o brócolis no vapor e regue com o azeite.', 'rascunho', UTC_TIMESTAMP(6)),
('salmao_arroz_integral_vagem', 'Salmão grelhado com arroz integral, vagem e cenoura', 'principal', 30, 'intermediario', FALSE, TRUE, FALSE, 'Grelhe o salmão temperado com sal e limão, 4 minutos de cada lado. Cozinhe a vagem e a cenoura no vapor. Sirva com o arroz integral.', 'rascunho', UTC_TIMESTAMP(6)),
('abadejo_batata_rucula', 'Abadejo grelhado com batata e salada de rúcula', 'principal', 30, 'basico', FALSE, TRUE, FALSE, 'Grelhe o abadejo temperado com limão e ervas. Sirva com a batata cozida e a salada de rúcula e tomate com o azeite.', 'rascunho', UTC_TIMESTAMP(6)),
('lombo_mandioca_couve', 'Lombo suíno assado com mandioca e couve', 'principal', 60, 'intermediario', TRUE, FALSE, FALSE, 'Tempere o lombo com alho, limão e ervas e asse coberto a 200 °C por 40 minutos, descobrindo no final. Sirva com a mandioca cozida, a couve refogada e gomos de laranja.', 'rascunho', UTC_TIMESTAMP(6)),
('musculo_panela_legumes', 'Carne de panela (músculo) com legumes e arroz', 'principal', 50, 'intermediario', TRUE, FALSE, FALSE, 'Doure o músculo em cubos, cubra com água e cozinhe na pressão por 30 minutos. Junte a batata, a cenoura e o chuchu e cozinhe mais 10 minutos. Sirva com o arroz.', 'rascunho', UTC_TIMESTAMP(6)),
('escondidinho_mandioca_frango', 'Escondidinho de mandioca com frango', 'principal', 45, 'intermediario', TRUE, FALSE, FALSE, 'Amasse a mandioca cozida até virar purê. Refogue o frango desfiado com o extrato de tomate. Monte em camadas, cubra com a mozarela e leve ao forno por 15 minutos.', 'rascunho', UTC_TIMESTAMP(6)),
('estrogonofe_leve_frango', 'Estrogonofe leve de frango com iogurte, arroz e brócolis', 'principal', 30, 'basico', TRUE, FALSE, FALSE, 'Refogue o frango em cubos, junte o extrato de tomate e meio copo de água. Desligue o fogo e misture o iogurte. Sirva com o arroz e o brócolis cozido.', 'rascunho', UTC_TIMESTAMP(6)),
('peru_arroz_lentilha', 'Peru assado com arroz integral, lentilha e salada', 'principal', 40, 'basico', TRUE, FALSE, FALSE, 'Aqueça o peru assado fatiado. Sirva com o arroz integral, a lentilha cozida e a salada de alface e tomate com o azeite.', 'rascunho', UTC_TIMESTAMP(6)),
('sobrecoxa_batata_doce_beterraba', 'Sobrecoxa assada com batata-doce e salada de beterraba', 'principal', 50, 'basico', TRUE, FALSE, FALSE, 'Tempere a sobrecoxa sem pele com alho e páprica e asse a 200 °C por 35 minutos junto com a batata-doce. Sirva com a beterraba ralada e a alface.', 'rascunho', UTC_TIMESTAMP(6)),
('omelete_legumes_arroz_feijao', 'Omelete de legumes com arroz e feijão', 'principal', 20, 'basico', FALSE, FALSE, FALSE, 'Bata os ovos com o pimentão, a cebola e o tomate picados. Cozinhe na frigideira com o azeite. Sirva com o arroz e o feijão.', 'rascunho', UTC_TIMESTAMP(6)),
('lagarto_abobora_agriao', 'Lagarto ao molho com abóbora, arroz e agrião', 'principal', 60, 'intermediario', TRUE, FALSE, FALSE, 'Cozinhe o lagarto na pressão com cebola, alho e tomate por 40 minutos e fatie. Cozinhe a abóbora. Sirva com o arroz e as folhas de agrião.', 'rascunho', UTC_TIMESTAMP(6)),
('figado_acebolado', 'Fígado acebolado com arroz, feijão e salada', 'principal', 20, 'basico', TRUE, FALSE, FALSE, 'Grelhe os bifes de fígado temperados com limão e alho por 3 minutos de cada lado. Doure a cebola em rodelas e coloque por cima. Sirva com arroz, feijão e alface.', 'rascunho', UTC_TIMESTAMP(6)),
('camarao_abobrinha_arroz', 'Camarão refogado com abobrinha e arroz', 'principal', 25, 'intermediario', FALSE, TRUE, FALSE, 'Refogue o alho no azeite, junte o camarão limpo e cozinhe por 3 minutos. Acrescente a abobrinha e o tomate e cozinhe mais 5 minutos. Sirva com o arroz.', 'rascunho', UTC_TIMESTAMP(6)),
('tofu_legumes_arroz_integral', 'Tofu salteado com legumes e arroz integral', 'principal', 25, 'basico', FALSE, FALSE, TRUE, 'Doure o tofu em cubos na frigideira. Junte o brócolis e a cenoura, salteie por 5 minutos com o shoyu e finalize com o gergelim. Sirva com o arroz integral.', 'rascunho', UTC_TIMESTAMP(6)),
('grao_bico_abobora_couve', 'Grão-de-bico com abóbora, couve e arroz integral', 'principal', 60, 'basico', FALSE, FALSE, TRUE, 'Deixe o grão-de-bico de molho por 8 horas e cozinhe na pressão por 20 minutos. Junte a abóbora em cubos e cozinhe até amaciar. Sirva com o arroz integral e a couve refogada.', 'rascunho', UTC_TIMESTAMP(6)),
('salada_completa_frango', 'Salada completa de frango grelhado com milho', 'principal', 20, 'basico', TRUE, FALSE, FALSE, 'Grelhe o frango e corte em tiras. Monte a salada com alface, tomate, pepino, cenoura ralada e milho, e tempere com o azeite, limão e sal.', 'rascunho', UTC_TIMESTAMP(6)),
('coxao_mole_pure_batata', 'Coxão mole cozido com purê de batata e vagem', 'principal', 45, 'basico', TRUE, FALSE, FALSE, 'Cozinhe o coxão mole em cubos com cebola e tomate até ficar macio. Amasse a batata cozida com um pouco da água do cozimento. Sirva com a vagem cozida.', 'rascunho', UTC_TIMESTAMP(6)),
('feijao_fradinho_frango', 'Feijão-fradinho com frango, arroz e couve', 'principal', 40, 'basico', TRUE, FALSE, FALSE, 'Cozinhe o feijão-fradinho. Grelhe o frango. Sirva com o arroz e a couve refogada.', 'rascunho', UTC_TIMESTAMP(6));

INSERT INTO tmp_ing VALUES
('omelete_espinafre_minas',489,100,'2 ovos',1),('omelete_espinafre_minas',119,30,'1 xícara de folhas',2),('omelete_espinafre_minas',461,20,'1 fatia fina',3),('omelete_espinafre_minas',260,3,'1/2 colher de chá de azeite',4),('omelete_espinafre_minas',52,25,'1 fatia',5),('omelete_espinafre_minas',157,40,'3 rodelas',6),
('crepioca_frango',489,50,'1 ovo',1),('crepioca_frango',124,20,'2 colheres de sopa de goma',2),('crepioca_frango',408,50,'2 colheres de sopa desfiado',3),('crepioca_frango',157,30,'2 rodelas picadas',4),
('pao_ricota_tomate',52,50,'2 fatias',1),('pao_ricota_tomate',469,60,'2 colheres de sopa cheias',2),('pao_ricota_tomate',157,40,'3 rodelas',3),('pao_ricota_tomate',260,3,'1 fio de azeite',4),
('mingau_aveia_banana',456,25,'2 colheres e meia de sopa',1),('mingau_aveia_banana',7,30,'3 colheres de sopa',2),('mingau_aveia_banana',182,60,'1 banana pequena',3),
('cuscuz_frango',533,120,'1 prato raso',1),('cuscuz_frango',408,70,'3 colheres de sopa desfiado',2),('cuscuz_frango',157,40,'1/2 tomate',3),('cuscuz_frango',107,15,'1 colher de sopa picada',4),
('ovos_mexidos_mamao',489,100,'2 ovos',1),('ovos_mexidos_mamao',260,3,'1/2 colher de chá de azeite',2),('ovos_mexidos_mamao',52,50,'2 fatias',3),('ovos_mexidos_mamao',226,150,'1/2 mamão papaia',4),
('iogurte_mamao_nozes',449,170,'1 pote',1),('iogurte_mamao_nozes',226,100,'1 xícara em cubos',2),('iogurte_mamao_nozes',7,15,'1 colher e meia de sopa',3),('iogurte_mamao_nozes',597,10,'2 nozes',4),
('vitamina_morango_proteica',456,30,'3 colheres de sopa',1),('vitamina_morango_proteica',239,100,'8 morangos',2),('vitamina_morango_proteica',182,60,'1 banana pequena',3),('vitamina_morango_proteica',7,20,'2 colheres de sopa',4),
('sanduiche_frango_ricota',52,50,'2 fatias',1),('sanduiche_frango_ricota',408,50,'2 colheres de sopa desfiado',2),('sanduiche_frango_ricota',469,30,'1 colher de sopa cheia',3),('sanduiche_frango_ricota',110,20,'1 colher de sopa ralada',4),('sanduiche_frango_ricota',78,10,'2 folhas',5),
('iogurte_banana_linhaca',448,170,'1 pote',1),('iogurte_banana_linhaca',182,80,'1 banana',2),('iogurte_banana_linhaca',594,10,'1 colher de sopa',3),
('ovos_laranja',488,100,'2 ovos',1),('ovos_laranja',214,150,'1 laranja',2),
('pera_nozes',243,130,'1 pera',1),('pera_nozes',597,15,'3 nozes',2),
('kiwi_iogurte_aveia',207,100,'2 kiwis',1),('kiwi_iogurte_aveia',449,170,'1 pote',2),('kiwi_iogurte_aveia',7,15,'1 colher e meia de sopa',3),
('merluza_abobora_brocolis',301,140,'1 filé grande',1),('merluza_abobora_brocolis',64,150,'1 xícara em cubos',2),('merluza_abobora_brocolis',100,80,'4 ramos',3),('merluza_abobora_brocolis',260,5,'1 colher de chá de azeite',4),
('salmao_arroz_integral_vagem',317,100,'1 posta média',1),('salmao_arroz_integral_vagem',1,100,'3 colheres de sopa',2),('salmao_arroz_integral_vagem',162,60,'1/2 xícara',3),('salmao_arroz_integral_vagem',109,50,'2 colheres de sopa',4),
('abadejo_batata_rucula',276,130,'1 filé grande',1),('abadejo_batata_rucula',91,150,'1 batata grande',2),('abadejo_batata_rucula',152,20,'1 punhado',3),('abadejo_batata_rucula',157,50,'4 rodelas',4),('abadejo_batata_rucula',260,5,'1 colher de chá de azeite',5),
('lombo_mandioca_couve',432,100,'2 fatias médias',1),('lombo_mandioca_couve',129,120,'2 pedaços médios',2),('lombo_mandioca_couve',116,50,'2 colheres de sopa',3),('lombo_mandioca_couve',214,80,'1/2 laranja em gomos',4),
('musculo_panela_legumes',371,110,'4 cubos médios',1),('musculo_panela_legumes',91,100,'1 batata média',2),('musculo_panela_legumes',109,60,'3 colheres de sopa',3),('musculo_panela_legumes',112,60,'2 colheres de sopa',4),('musculo_panela_legumes',3,80,'3 colheres de sopa',5),
('escondidinho_mandioca_frango',129,150,'1 xícara de purê',1),('escondidinho_mandioca_frango',408,100,'4 colheres de sopa desfiado',2),('escondidinho_mandioca_frango',158,15,'1 colher de sopa',3),('escondidinho_mandioca_frango',463,15,'1 fatia',4),
('estrogonofe_leve_frango',408,110,'4 colheres de sopa em cubos',1),('estrogonofe_leve_frango',448,60,'3 colheres de sopa',2),('estrogonofe_leve_frango',158,15,'1 colher de sopa',3),('estrogonofe_leve_frango',3,100,'3 colheres de sopa',4),('estrogonofe_leve_frango',100,60,'3 ramos',5),
('peru_arroz_lentilha',425,110,'3 fatias',1),('peru_arroz_lentilha',1,100,'3 colheres de sopa',2),('peru_arroz_lentilha',577,80,'1 concha pequena',3),('peru_arroz_lentilha',78,30,'4 folhas',4),('peru_arroz_lentilha',157,50,'4 rodelas',5),('peru_arroz_lentilha',260,5,'1 colher de chá de azeite',6),
('sobrecoxa_batata_doce_beterraba',413,110,'1 sobrecoxa grande',1),('sobrecoxa_batata_doce_beterraba',88,120,'1 batata-doce média',2),('sobrecoxa_batata_doce_beterraba',98,40,'2 colheres de sopa ralada',3),('sobrecoxa_batata_doce_beterraba',78,30,'4 folhas',4),
('omelete_legumes_arroz_feijao',489,150,'3 ovos',1),('omelete_legumes_arroz_feijao',145,30,'2 colheres de sopa picado',2),('omelete_legumes_arroz_feijao',107,20,'1 colher de sopa picada',3),('omelete_legumes_arroz_feijao',157,30,'2 rodelas picadas',4),('omelete_legumes_arroz_feijao',260,4,'1 colher de chá de azeite',5),('omelete_legumes_arroz_feijao',3,100,'3 colheres de sopa',6),('omelete_legumes_arroz_feijao',561,80,'1 concha pequena',7),
('lagarto_abobora_agriao',363,110,'2 fatias médias',1),('lagarto_abobora_agriao',64,120,'1 xícara em cubos',2),('lagarto_abobora_agriao',3,100,'3 colheres de sopa',3),('lagarto_abobora_agriao',75,30,'1 punhado',4),
('figado_acebolado',356,100,'1 bife médio',1),('figado_acebolado',107,40,'1/2 cebola',2),('figado_acebolado',3,100,'3 colheres de sopa',3),('figado_acebolado',561,100,'1 concha',4),('figado_acebolado',78,30,'4 folhas',5),
('camarao_abobrinha_arroz',284,120,'10 camarões grandes',1),('camarao_abobrinha_arroz',72,100,'4 colheres de sopa',2),('camarao_abobrinha_arroz',157,40,'1/2 tomate',3),('camarao_abobrinha_arroz',260,5,'1 colher de chá de azeite',4),('camarao_abobrinha_arroz',3,100,'3 colheres de sopa',5),
('tofu_legumes_arroz_integral',584,150,'1 xícara em cubos',1),('tofu_legumes_arroz_integral',100,80,'4 ramos',2),('tofu_legumes_arroz_integral',110,50,'1/2 cenoura',3),('tofu_legumes_arroz_integral',518,5,'1 colher de chá de shoyu',4),('tofu_legumes_arroz_integral',593,5,'1 colher de chá de gergelim',5),('tofu_legumes_arroz_integral',1,120,'4 colheres de sopa',6),
('grao_bico_abobora_couve',575,60,'60 g cru (1 concha cozida)',1),('grao_bico_abobora_couve',64,100,'1 xícara pequena em cubos',2),('grao_bico_abobora_couve',116,40,'2 colheres de sopa',3),('grao_bico_abobora_couve',1,100,'3 colheres de sopa',4),
('salada_completa_frango',410,120,'1 filé grande',1),('salada_completa_frango',78,40,'5 folhas',2),('salada_completa_frango',157,60,'5 rodelas',3),('salada_completa_frango',142,50,'6 rodelas',4),('salada_completa_frango',110,30,'2 colheres de sopa ralada',5),('salada_completa_frango',45,40,'2 colheres de sopa',6),('salada_completa_frango',260,7,'1 colher de sobremesa de azeite',7),
('coxao_mole_pure_batata',351,100,'4 cubos médios',1),('coxao_mole_pure_batata',91,150,'1 xícara de purê',2),('coxao_mole_pure_batata',162,60,'1/2 xícara',3),('coxao_mole_pure_batata',157,30,'2 rodelas',4),
('feijao_fradinho_frango',563,100,'1 concha',1),('feijao_fradinho_frango',410,100,'1 filé médio',2),('feijao_fradinho_frango',3,100,'3 colheres de sopa',3),('feijao_fradinho_frango',116,40,'2 colheres de sopa',4);

INSERT INTO receita_ingrediente (receita_id, alimento_id, quantidade_g, medida_caseira, ordem)
SELECT r.id, a.id, t.gramas, t.medida, t.ordem
FROM tmp_ing t JOIN receita r ON r.codigo = t.receita
JOIN alimento a ON a.codigo_fonte = t.alimento AND a.fonte_id = @taco;

DROP TEMPORARY TABLE tmp_ing;
