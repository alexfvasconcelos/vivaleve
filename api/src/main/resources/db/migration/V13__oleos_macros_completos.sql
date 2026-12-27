-- CHG-041: azeites e óleos têm proteína, carboidrato e fibra "não aplicável" na TACO (zero por definição),
-- mas a importação os marcou como incompletos e o gerador descartava as receitas com azeite.
UPDATE alimento SET macros_completos = TRUE
WHERE fonte_id = (SELECT id FROM fonte_nutricional WHERE codigo = 'TACO' ORDER BY id LIMIT 1)
  AND energia_kcal IS NOT NULL AND lipideos_g IS NOT NULL
  AND (descricao LIKE 'Azeite,%' OR descricao LIKE 'Óleo,%');
