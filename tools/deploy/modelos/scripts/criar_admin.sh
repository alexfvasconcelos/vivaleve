#!/usr/bin/env bash
# Cria o PRIMEIRO administrador do painel (só funciona uma vez; depois, use convites na tela Equipe).
# Uso: ./scripts/criar_admin.sh painel.seudominio.com.br
# Pede e-mail, nome e senha no terminal (a senha não aparece na tela).
set -euo pipefail
PAINEL="${1:?Informe o domínio do painel}"
TOKEN='__BOOTSTRAP_TOKEN__'
URL="https://$PAINEL"
COOKIES="$(mktemp)"
trap 'rm -f "$COOKIES"' EXIT

read -rp "E-mail do administrador: " EMAIL
read -rp "Nome: " NOME
read -rsp "Senha (mínimo 6 caracteres): " SENHA; echo

CSRF="$(curl -fsS -c "$COOKIES" -b "$COOKIES" "$URL/painel/auth/csrf" \
    | python3 -c 'import json,sys; print(json.load(sys.stdin)["token"])')"
CORPO="$(TOKEN="$TOKEN" EMAIL="$EMAIL" NOME="$NOME" SENHA="$SENHA" python3 -c \
    'import json,os; print(json.dumps({k.lower(): os.environ[k] for k in ("TOKEN","EMAIL","NOME","SENHA")}))')"

CODIGO="$(curl -sS -o /dev/stderr -w '%{http_code}' -c "$COOKIES" -b "$COOKIES" \
    -H "Content-Type: application/json" -H "Origin: $URL" -H "X-CSRF-TOKEN: $CSRF" \
    --data "$CORPO" "$URL/painel/auth/bootstrap")"
echo
if [ "$CODIGO" = "201" ] || [ "$CODIGO" = "200" ]; then
    echo "Administrador criado. Entre em $URL e configure a verificação em duas etapas."
else
    echo "Falhou (HTTP $CODIGO)."
    exit 1
fi
