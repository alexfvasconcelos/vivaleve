-- CHG-043: quiz versão 3, enxuto (de 37 para cerca de 18 perguntas no caminho de quem não treina).
-- A versão 2 é imutável (já tem respostas); a 3 copia só as perguntas que o plano usa, mais as duas frases
-- de identificação (gancho da oferta) e a maior dificuldade (dicas do plano).
-- Saem: perguntas invasivas (fatores do ganho de peso, melhor forma, escadas), repetidas (corpo atual/objetivo,
-- variação do peso, rotina, dia típico, energia, hábitos) e as que prometem o que o plano não entrega
-- (culinárias, pratos, evento). Low carb e mediterrânea saem do tipo de alimentação: o gerador não as monta.
-- Nova ordem: objetivo primeiro; peso e altura logo depois das preferências.

INSERT INTO quiz_versao (codigo, versao, publicado_em) VALUES ('principal', 3, UTC_TIMESTAMP(6));
SET @v3 = LAST_INSERT_ID();
SET @v2 = (SELECT id FROM quiz_versao WHERE codigo = 'principal' AND versao = 2);

INSERT INTO quiz_pergunta (quiz_versao_id, codigo, ordem, bloco, texto, ajuda, tipo, obrigatoria, dado_saude, minimo, maximo,
                           unidade, condicao_pergunta, condicao_operador, condicao_valor)
SELECT @v3, codigo,
       CASE codigo
           WHEN 'atividade_fisica' THEN 10
           WHEN 'treino_dias' THEN 11
           WHEN 'treino_horario' THEN 12
           WHEN 'faz_cardio' THEN 13
           WHEN 'caminhada_frequencia' THEN 14
           WHEN 'objetivo_academia' THEN 20
           WHEN 'objetivo_geral' THEN 21
           WHEN 'sexo_calculo' THEN 30
           WHEN 'data_nascimento' THEN 40
           WHEN 'nivel_atividade' THEN 50
           WHEN 'refeicoes_dia' THEN 60
           WHEN 'tipo_alimentacao' THEN 70
           WHEN 'restricoes' THEN 80
           WHEN 'tempo_cozinhar' THEN 90
           WHEN 'habilidade_culinaria' THEN 100
           WHEN 'afirmacao_dietas' THEN 110
           WHEN 'afirmacao_fome' THEN 120
           WHEN 'altura' THEN 130
           WHEN 'peso_atual' THEN 140
           WHEN 'peso_desejado' THEN 150
           WHEN 'sono' THEN 160
           WHEN 'agua' THEN 170
           WHEN 'dificuldades' THEN 180 END,
       CASE
           WHEN codigo IN ('atividade_fisica', 'objetivo_academia', 'objetivo_geral') THEN 'Seu objetivo'
           WHEN codigo IN ('sexo_calculo', 'data_nascimento', 'nivel_atividade') THEN 'Sobre você'
           ELSE bloco END,
       texto, ajuda, tipo, obrigatoria, dado_saude, minimo, maximo, unidade,
       condicao_pergunta, condicao_operador, condicao_valor
FROM quiz_pergunta
WHERE quiz_versao_id = @v2
  AND codigo IN ('atividade_fisica', 'treino_dias', 'treino_horario', 'faz_cardio', 'caminhada_frequencia',
                 'objetivo_academia', 'objetivo_geral', 'sexo_calculo', 'data_nascimento', 'nivel_atividade',
                 'refeicoes_dia', 'tipo_alimentacao', 'restricoes', 'tempo_cozinhar', 'habilidade_culinaria',
                 'afirmacao_dietas', 'afirmacao_fome', 'altura', 'peso_atual', 'peso_desejado', 'sono', 'agua',
                 'dificuldades');

INSERT INTO quiz_opcao (quiz_pergunta_id, codigo, texto, ordem, exclusiva)
SELECT p3.id, o.codigo, o.texto, o.ordem, o.exclusiva
FROM quiz_opcao o
JOIN quiz_pergunta p2 ON p2.id = o.quiz_pergunta_id AND p2.quiz_versao_id = @v2
JOIN quiz_pergunta p3 ON p3.codigo = p2.codigo AND p3.quiz_versao_id = @v3
WHERE NOT (p2.codigo = 'tipo_alimentacao' AND o.codigo IN ('low_carb', 'mediterranea'));

-- A primeira pergunta abre a conversa pelo objetivo da pessoa.
UPDATE quiz_pergunta SET ajuda = 'Vamos montar um plano para a sua rotina. Leva cerca de 2 minutos.'
WHERE quiz_versao_id = @v3 AND codigo = 'atividade_fisica';
