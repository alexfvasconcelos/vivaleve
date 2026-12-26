-- CHG-040: quiz versão 2 com triagem de atividade física e objetivo por caminho.
-- A versão 1 é imutável (já tem respostas); a 2 copia a 1 e ajusta.
--  * atividade_fisica (academia | caminhada | nenhuma) logo após as perguntas básicas;
--  * academia: dias de treino, horário, cardio e objetivo próprio (ganhar massa, definir, manter, ganhar peso);
--  * caminhada: frequência; demais: objetivo geral (perder, manter, ganhar peso);
--  * "objetivos" (múltipla, não usada no cálculo) sai; "nivel_atividade" vira esforço do dia a dia, só para quem não treina.

INSERT INTO quiz_versao (codigo, versao, publicado_em) VALUES ('principal', 2, UTC_TIMESTAMP(6));
SET @v2 = LAST_INSERT_ID();
SET @v1 = (SELECT id FROM quiz_versao WHERE codigo = 'principal' AND versao = 1);

INSERT INTO quiz_pergunta (quiz_versao_id, codigo, ordem, bloco, texto, ajuda, tipo, obrigatoria, dado_saude, minimo, maximo,
                           unidade, condicao_pergunta, condicao_operador, condicao_valor)
SELECT @v2, codigo, ordem, bloco, texto, ajuda, tipo, obrigatoria, dado_saude, minimo, maximo, unidade,
       condicao_pergunta, condicao_operador, condicao_valor
FROM quiz_pergunta WHERE quiz_versao_id = @v1 AND codigo <> 'objetivos';

INSERT INTO quiz_opcao (quiz_pergunta_id, codigo, texto, ordem, exclusiva)
SELECT p2.id, o.codigo, o.texto, o.ordem, o.exclusiva
FROM quiz_opcao o
JOIN quiz_pergunta p1 ON p1.id = o.quiz_pergunta_id AND p1.quiz_versao_id = @v1
JOIN quiz_pergunta p2 ON p2.codigo = p1.codigo AND p2.quiz_versao_id = @v2;

-- Esforço do dia a dia (só para quem não pratica atividade física).
UPDATE quiz_pergunta SET texto = 'Como é o esforço físico do seu dia a dia?',
       ajuda = 'Pense no trabalho e na rotina, sem contar exercícios.',
       condicao_pergunta = 'atividade_fisica', condicao_operador = 'igual', condicao_valor = 'nenhuma'
WHERE quiz_versao_id = @v2 AND codigo = 'nivel_atividade';
DELETE o FROM quiz_opcao o JOIN quiz_pergunta p ON p.id = o.quiz_pergunta_id
WHERE p.quiz_versao_id = @v2 AND p.codigo = 'nivel_atividade' AND o.codigo IN ('moderado', 'muito_intenso');
UPDATE quiz_opcao o JOIN quiz_pergunta p ON p.id = o.quiz_pergunta_id
SET o.texto = CASE o.codigo
        WHEN 'sedentario' THEN 'Pouco esforço (trabalho sentado(a) a maior parte do tempo)'
        WHEN 'leve' THEN 'Algum esforço (fico bastante em pé ou ando a pé)'
        WHEN 'intenso' THEN 'Trabalho físico pesado' END
WHERE p.quiz_versao_id = @v2 AND p.codigo = 'nivel_atividade';

INSERT INTO quiz_pergunta (quiz_versao_id, codigo, ordem, bloco, texto, ajuda, tipo, obrigatoria, dado_saude, minimo, maximo,
                           unidade, condicao_pergunta, condicao_operador, condicao_valor) VALUES
(@v2, 'atividade_fisica', 22, 'Sobre você', 'Você pratica alguma atividade física?', 'Assim montamos o plano certo para a sua rotina.', 'unica', TRUE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL),
(@v2, 'treino_dias', 23, 'Seu treino', 'Quantos dias por semana você treina?', NULL, 'unica', TRUE, FALSE, NULL, NULL, NULL, 'atividade_fisica', 'igual', 'academia'),
(@v2, 'treino_horario', 24, 'Seu treino', 'Em que horário você costuma treinar?', 'Usamos para indicar suas refeições de pré e pós-treino.', 'unica', TRUE, FALSE, NULL, NULL, NULL, 'atividade_fisica', 'igual', 'academia'),
(@v2, 'faz_cardio', 25, 'Seu treino', 'Você também faz cardio ou caminhada?', NULL, 'unica', TRUE, FALSE, NULL, NULL, NULL, 'atividade_fisica', 'igual', 'academia'),
(@v2, 'caminhada_frequencia', 26, 'Sua atividade', 'Quantos dias por semana você caminha ou corre?', NULL, 'unica', TRUE, FALSE, NULL, NULL, NULL, 'atividade_fisica', 'igual', 'caminhada'),
(@v2, 'objetivo_academia', 30, 'Sobre você', 'Qual é o seu objetivo com o treino?', NULL, 'unica', TRUE, FALSE, NULL, NULL, NULL, 'atividade_fisica', 'igual', 'academia'),
(@v2, 'objetivo_geral', 31, 'Sobre você', 'Qual é o seu objetivo?', NULL, 'unica', TRUE, FALSE, NULL, NULL, NULL, 'atividade_fisica', 'diferente', 'academia');

CREATE TEMPORARY TABLE tmp_opcao2 (pergunta VARCHAR(60), codigo VARCHAR(60), texto VARCHAR(200), ordem INT);
INSERT INTO tmp_opcao2 VALUES
('atividade_fisica', 'academia', 'Sim, faço academia (musculação)', 1),
('atividade_fisica', 'caminhada', 'Sim, faço caminhada ou corrida', 2),
('atividade_fisica', 'nenhuma', 'Não pratico', 3),
('treino_dias', '2_3', '2 a 3 dias', 1), ('treino_dias', '4_5', '4 a 5 dias', 2), ('treino_dias', '6_7', '6 a 7 dias', 3),
('treino_horario', 'manha', 'De manhã', 1),
('treino_horario', 'inicio_tarde', 'Início da tarde (13h às 16h)', 2),
('treino_horario', 'fim_tarde', 'Fim da tarde ou noite (depois das 17h)', 3),
('treino_horario', 'varia', 'Varia', 4),
('faz_cardio', 'sim', 'Sim', 1), ('faz_cardio', 'nao', 'Não', 2),
('caminhada_frequencia', '1_2', '1 a 2 dias', 1), ('caminhada_frequencia', '3_4', '3 a 4 dias', 2),
('caminhada_frequencia', '5_mais', '5 dias ou mais', 3),
('objetivo_academia', 'ganhar_massa', 'Ganhar massa muscular e perder gordura, mantendo o peso', 1),
('objetivo_academia', 'definir', 'Definir: perder gordura preservando os músculos', 2),
('objetivo_academia', 'manter', 'Manter o peso e a forma atual', 3),
('objetivo_academia', 'ganhar_peso', 'Ganhar peso e massa', 4),
('objetivo_geral', 'perder_peso', 'Perder peso', 1),
('objetivo_geral', 'manter', 'Manter o peso com uma alimentação equilibrada', 2),
('objetivo_geral', 'ganhar_peso', 'Ganhar peso', 3);

INSERT INTO quiz_opcao (quiz_pergunta_id, codigo, texto, ordem, exclusiva)
SELECT p.id, t.codigo, t.texto, t.ordem, FALSE
FROM tmp_opcao2 t JOIN quiz_pergunta p ON p.codigo = t.pergunta AND p.quiz_versao_id = @v2;

DROP TEMPORARY TABLE tmp_opcao2;
