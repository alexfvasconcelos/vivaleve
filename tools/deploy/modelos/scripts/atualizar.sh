#!/usr/bin/env bash
# Atualiza a Vivaleve com um pacote novo (o vivaleve.env do servidor é mantido).
# Uso: sudo /opt/vivaleve/atualizar.sh /caminho/do/vivaleve-deploy.zip
set -euo pipefail
PACOTE="${1:?Informe o zip do pacote}"
TEMP="$(mktemp -d)"
trap 'rm -rf "$TEMP"' EXIT

echo "== Backup antes da atualização"
/opt/vivaleve/backup.sh
cp /opt/vivaleve/api/vivaleve-api.jar "/opt/vivaleve/backup/vivaleve-api-anterior.jar"

unzip -q "$PACOTE" -d "$TEMP"
systemctl stop vivaleve-api
cp "$TEMP/vivaleve/api/vivaleve-api.jar" /opt/vivaleve/api/
rm -rf /opt/vivaleve/web/app /opt/vivaleve/web/painel
cp -r "$TEMP/vivaleve/web/app" "$TEMP/vivaleve/web/painel" /opt/vivaleve/web/
chmod -R a+rX /opt/vivaleve/web /opt/vivaleve/api
systemctl start vivaleve-api

for _ in $(seq 1 90); do
    if curl -fs http://127.0.0.1:8091/actuator/health | grep -q UP; then echo "Atualizado e no ar."; exit 0; fi
    sleep 2
done
echo "A API não subiu. Para voltar à versão anterior:"
echo "  cp /opt/vivaleve/backup/vivaleve-api-anterior.jar /opt/vivaleve/api/vivaleve-api.jar && systemctl restart vivaleve-api"
echo "  (se a migração do banco já rodou, restaure também o backup do banco)"
exit 1
