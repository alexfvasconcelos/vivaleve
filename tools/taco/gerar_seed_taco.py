"""Gera a migração Flyway com a TACO 4ª edição a partir da planilha oficial do NEPA/UNICAMP.

Uso (Windows, a partir da raiz do repositório):
    python -I tools\\taco\\gerar_seed_taco.py <caminho\\taco4.xlsx> api\\src\\main\\resources\\db\\migration\\V7__base_taco_4ed.sql

Fonte: https://www.nepa.unicamp.br/arquivo/uploads/taco-4a-edicao/taco-4a-edicao-2/
Termos (página de créditos do PDF oficial): "É permitida a reprodução total ou parcial do material,
desde que seja citada a fonte."

Tratamento dos códigos da legenda da TACO:
    Tr  -> 0, qualificador "traco"         (abaixo do limite de quantificação)
    NA  -> 0, qualificador "nao_aplicavel"
    *   -> NULL, qualificador "reavaliacao" (análise em reavaliação)
    ""  -> NULL, qualificador "nao_analisado"
    outro texto (malformado na fonte, ex.: ",0,02") -> NULL, qualificador "invalido_na_fonte"
"""
import hashlib
import json
import sys
from decimal import Decimal, ROUND_HALF_UP

import openpyxl

# Coluna da planilha (aba 1, "CMVCol taco3") -> coluna do banco. Valores por 100 g de parte comestível.
COLUNAS = {
    2: "umidade_pct", 3: "energia_kcal", 4: "energia_kj", 5: "proteina_g", 6: "lipideos_g",
    7: "colesterol_mg", 8: "carboidrato_g", 9: "fibra_g", 10: "cinzas_g", 11: "calcio_mg",
    12: "magnesio_mg", 14: "manganes_mg", 15: "fosforo_mg", 16: "ferro_mg", 17: "sodio_mg",
    18: "potassio_mg", 19: "cobre_mg", 20: "zinco_mg", 21: "retinol_mcg", 22: "re_mcg", 23: "rae_mcg",
    24: "tiamina_mg", 25: "riboflavina_mg", 26: "piridoxina_mg", 27: "niacina_mg", 28: "vitamina_c_mg",
}
# Sem estes, o alimento não entra no plano automático (06 §8.5.1).
ESSENCIAIS = ["energia_kcal", "proteina_g", "lipideos_g", "carboidrato_g", "fibra_g", "sodio_mg"]
CODIGOS = {"tr": (Decimal(0), "traco"), "na": (Decimal(0), "nao_aplicavel"), "*": (None, "reavaliacao")}


def converter(bruto):
    if bruto is None or (isinstance(bruto, str) and bruto.strip() == ""):
        return None, "nao_analisado"
    if isinstance(bruto, (int, float)):
        return Decimal(str(bruto)).quantize(Decimal("0.0001"), rounding=ROUND_HALF_UP), None
    texto = str(bruto).strip()
    if texto.lower() in CODIGOS:
        return CODIGOS[texto.lower()]
    # Valor malformado na própria planilha oficial (ex.: ",0,02"): não adivinhar dado nutricional.
    print(f"  AVISO valor invalido na fonte: {texto!r} -> NULL", file=sys.stderr)
    return None, "invalido_na_fonte"


def sql_texto(valor):
    return "'" + valor.replace("\\", "\\\\").replace("'", "''") + "'"


def main(entrada, saida):
    with open(entrada, "rb") as f:
        sha256 = hashlib.sha256(f.read()).hexdigest()
    ws = openpyxl.load_workbook(entrada, read_only=True, data_only=True).worksheets[0]
    grupos, alimentos, grupo_atual = [], [], None
    for linha in ws.iter_rows(values_only=True):
        if not linha or linha[0] is None:
            continue
        primeira = linha[0]
        if isinstance(primeira, str):
            texto = primeira.strip()
            if texto == "Legenda":
                break
            if texto.startswith("Número do") or texto.startswith("N�mero do"):
                continue
            if linha[1] in (None, ""):
                grupo_atual = texto
                grupos.append(texto)
            continue
        if not isinstance(primeira, (int, float)) or grupo_atual is None:
            continue
        valores, qualificadores = {}, {}
        for indice, coluna in COLUNAS.items():
            valor, qualificador = converter(linha[indice] if indice < len(linha) else None)
            valores[coluna] = valor
            if qualificador:
                qualificadores[coluna] = qualificador
        completo = all(valores[c] is not None for c in ESSENCIAIS)
        alimentos.append((int(primeira), grupo_atual, str(linha[1]).strip(), valores, qualificadores, completo))

    codigos = [a[0] for a in alimentos]
    if len(codigos) != len(set(codigos)):
        raise SystemExit("códigos de alimento repetidos na planilha")

    # Conferência automática: energia declarada x 4·proteína + 9·lipídeos + 4·carboidrato.
    divergentes = []
    for codigo, _, descricao, v, _, _ in alimentos:
        if all(v[c] is not None for c in ("energia_kcal", "proteina_g", "lipideos_g", "carboidrato_g")):
            calculado = 4 * v["proteina_g"] + 9 * v["lipideos_g"] + 4 * v["carboidrato_g"]
            if v["energia_kcal"] > 20 and abs(calculado - v["energia_kcal"]) / v["energia_kcal"] > Decimal("0.15"):
                divergentes.append((codigo, descricao, v["energia_kcal"], calculado))

    colunas = list(COLUNAS.values())
    with open(saida, "w", encoding="utf-8", newline="\n") as out:
        out.write("-- Etapa 03B (CHG-019): Tabela Brasileira de Composição de Alimentos (TACO), 4ª edição revisada e ampliada.\n")
        out.write("-- GERADO por tools/taco/gerar_seed_taco.py — não editar à mão.\n")
        out.write(f"-- Planilha oficial NEPA/UNICAMP, SHA-256 {sha256}. Valores por 100 g de parte comestível.\n\n")
        out.write("""CREATE TABLE fonte_nutricional (
    id BIGINT NOT NULL AUTO_INCREMENT,
    codigo VARCHAR(20) NOT NULL,
    edicao VARCHAR(80) NOT NULL,
    publicador VARCHAR(120) NOT NULL,
    ano INT NOT NULL,
    url VARCHAR(300) NOT NULL,
    citacao VARCHAR(500) NOT NULL,
    termos_uso VARCHAR(300) NOT NULL,
    arquivo_sha256 CHAR(64) NOT NULL,
    importado_em DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_fonte_nutricional UNIQUE (codigo, edicao)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE grupo_alimento (
    id BIGINT NOT NULL AUTO_INCREMENT,
    fonte_id BIGINT NOT NULL,
    nome VARCHAR(80) NOT NULL,
    ordem INT NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_grupo_alimento UNIQUE (fonte_id, nome),
    CONSTRAINT fk_grupo_alimento_fonte FOREIGN KEY (fonte_id) REFERENCES fonte_nutricional (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE alimento (
    id BIGINT NOT NULL AUTO_INCREMENT,
    fonte_id BIGINT NOT NULL,
    codigo_fonte INT NOT NULL,
    grupo_id BIGINT NOT NULL,
    descricao VARCHAR(200) NOT NULL,
""")
        for c in colunas:
            out.write(f"    {c} DECIMAL(12,4) NULL,\n")
        out.write("""    qualificadores JSON NULL,
    macros_completos BOOLEAN NOT NULL,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id),
    CONSTRAINT uq_alimento_fonte UNIQUE (fonte_id, codigo_fonte),
    CONSTRAINT fk_alimento_fonte FOREIGN KEY (fonte_id) REFERENCES fonte_nutricional (id) ON DELETE RESTRICT,
    CONSTRAINT fk_alimento_grupo FOREIGN KEY (grupo_id) REFERENCES grupo_alimento (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX ix_alimento_descricao ON alimento (descricao);

""")
        citacao = ("NÚCLEO DE ESTUDOS E PESQUISAS EM ALIMENTAÇÃO (NEPA). Tabela Brasileira de Composição de "
                   "Alimentos - TACO. 4. ed. rev. e ampl. Campinas: NEPA/UNICAMP, 2011.")
        out.write("INSERT INTO fonte_nutricional (codigo, edicao, publicador, ano, url, citacao, termos_uso, arquivo_sha256, importado_em) VALUES (\n")
        out.write("  'TACO', '4ª edição revisada e ampliada', 'NEPA/UNICAMP', 2011,\n")
        out.write("  'https://www.nepa.unicamp.br/arquivo/uploads/taco-4a-edicao/taco-4a-edicao-2/',\n")
        out.write(f"  {sql_texto(citacao)},\n")
        out.write("  'É permitida a reprodução total ou parcial do material, desde que seja citada a fonte.',\n")
        out.write(f"  '{sha256}', UTC_TIMESTAMP(6));\n")
        out.write("SET @fonte = LAST_INSERT_ID();\n\n")
        out.write("INSERT INTO grupo_alimento (fonte_id, nome, ordem) VALUES\n")
        out.write(",\n".join(f"(@fonte, {sql_texto(g)}, {i + 1})" for i, g in enumerate(grupos)) + ";\n\n")
        cabecalho = "INSERT INTO alimento (fonte_id, codigo_fonte, grupo_id, descricao, " + ", ".join(colunas) + ", qualificadores, macros_completos) VALUES\n"
        for inicio in range(0, len(alimentos), 100):
            out.write(cabecalho)
            linhas = []
            for codigo, grupo, descricao, v, q, completo in alimentos[inicio:inicio + 100]:
                nums = ", ".join("NULL" if v[c] is None else str(v[c].normalize() if v[c] != 0 else 0) for c in colunas)
                quali = "NULL" if not q else sql_texto(json.dumps(q, ensure_ascii=False, sort_keys=True))
                grupo_sql = f"(SELECT id FROM grupo_alimento WHERE fonte_id = @fonte AND nome = {sql_texto(grupo)})"
                linhas.append(f"(@fonte, {codigo}, {grupo_sql}, {sql_texto(descricao)}, {nums}, {quali}, {'TRUE' if completo else 'FALSE'})")
            out.write(",\n".join(linhas) + ";\n\n")

    incompletos = [a for a in alimentos if not a[5]]
    print(f"grupos={len(grupos)} alimentos={len(alimentos)} incompletos={len(incompletos)} "
          f"energia_divergente>15%={len(divergentes)} sha256={sha256}")
    for codigo, descricao, declarado, calculado in divergentes[:10]:
        print(f"  divergente #{codigo} {descricao}: declarado {declarado:.0f} kcal, calculado {calculado:.0f} kcal")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit(__doc__)
    main(sys.argv[1], sys.argv[2])
