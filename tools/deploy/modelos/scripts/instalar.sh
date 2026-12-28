#!/usr/bin/env bash
# Instalação da Vivaleve em servidor Ubuntu 22.04/24.04 ou Debian 12 (executar como root, dentro da pasta vivaleve/).
# Uso: sudo ./scripts/instalar.sh app.seudominio.com.br painel.seudominio.com.br email-para-o-certbot@seudominio.com.br
# Antes: os dois domínios devem apontar (registro A) para o IP deste servidor.
set -euo pipefail

APP_DOMINIO="${1:?Informe o domínio do app}"
PAINEL_DOMINIO="${2:?Informe o domínio do painel}"
EMAIL_CERTBOT="${3:?Informe um e-mail para o certbot}"
PASTA="$(cd "$(dirname "$0")/.." && pwd)"

[ "$(id -u)" -eq 0 ] || { echo "Execute como root (sudo)."; exit 1; }

echo "== 1/7 Pacotes"
apt-get update -y
apt-get install -y openjdk-21-jre-headless mariadb-server nginx certbot unzip curl
java -version 2>&1 | head -1

echo "== 2/7 Usuário e pastas"
id vivaleve >/dev/null 2>&1 || useradd --system --home /opt/vivaleve --shell /usr/sbin/nologin vivaleve
mkdir -p /opt/vivaleve/api /opt/vivaleve/web /opt/vivaleve/logs /opt/vivaleve/backup /etc/vivaleve /var/www/certbot
cp "$PASTA/api/vivaleve-api.jar" /opt/vivaleve/api/
rm -rf /opt/vivaleve/web/app /opt/vivaleve/web/painel
cp -r "$PASTA/web/app" "$PASTA/web/painel" /opt/vivaleve/web/
cp "$PASTA/scripts/backup.sh" "$PASTA/scripts/atualizar.sh" /opt/vivaleve/
chmod 750 /opt/vivaleve/backup.sh /opt/vivaleve/atualizar.sh
chown -R vivaleve:vivaleve /opt/vivaleve
chown -R root:root /opt/vivaleve/web /opt/vivaleve/api
chmod -R a+rX /opt/vivaleve/web /opt/vivaleve/api
chmod 700 /opt/vivaleve/backup

echo "== 3/7 Configuração"
sed -e "s/__APP_DOMINIO__/$APP_DOMINIO/g" -e "s/__PAINEL_DOMINIO__/$PAINEL_DOMINIO/g" \
    "$PASTA/config/vivaleve.env" > /etc/vivaleve/vivaleve.env
chown root:vivaleve /etc/vivaleve/vivaleve.env
chmod 640 /etc/vivaleve/vivaleve.env

echo "== 4/7 Banco de dados"
systemctl enable --now mariadb
mariadb < "$PASTA/scripts/criar_banco.sql"

echo "== 5/7 Certificados HTTPS"
cp "$PASTA/config/vivaleve-proxy.conf" "$PASTA/config/vivaleve-seguranca.conf" /etc/nginx/snippets/
rm -f /etc/nginx/sites-enabled/default
cat > /etc/nginx/conf.d/vivaleve.conf <<EOF
server {
    listen 80;
    server_name $APP_DOMINIO $PAINEL_DOMINIO;
    location /.well-known/acme-challenge/ { root /var/www/certbot; }
    location / { return 404; }
}
EOF
nginx -t && systemctl reload nginx || systemctl restart nginx
for d in "$APP_DOMINIO" "$PAINEL_DOMINIO"; do
    [ -d "/etc/letsencrypt/live/$d" ] || certbot certonly --webroot -w /var/www/certbot -d "$d" \
        --email "$EMAIL_CERTBOT" --agree-tos --non-interactive
done
# Renovação automática: recarrega o nginx depois de renovar.
mkdir -p /etc/letsencrypt/renewal-hooks/deploy
printf '#!/bin/sh\nsystemctl reload nginx\n' > /etc/letsencrypt/renewal-hooks/deploy/recarregar-nginx.sh
chmod 755 /etc/letsencrypt/renewal-hooks/deploy/recarregar-nginx.sh

echo "== 6/7 nginx e API"
sed -e "s/__APP_DOMINIO__/$APP_DOMINIO/g" -e "s/__PAINEL_DOMINIO__/$PAINEL_DOMINIO/g" \
    "$PASTA/config/nginx-vivaleve.conf" > /etc/nginx/conf.d/vivaleve.conf
nginx -t
systemctl reload nginx
cp "$PASTA/config/vivaleve-api.service" /etc/systemd/system/
systemctl daemon-reload
systemctl enable --now vivaleve-api

echo "Aguardando a API subir (a 1ª subida cria as tabelas e carrega a TACO)..."
for _ in $(seq 1 90); do
    if curl -fs http://127.0.0.1:8091/actuator/health | grep -q UP; then break; fi
    sleep 2
done
curl -fs http://127.0.0.1:8091/actuator/health || { echo "API não subiu. Veja: journalctl -u vivaleve-api -n 100"; exit 1; }
echo

echo "== 7/7 Backup diário e firewall"
cat > /etc/cron.d/vivaleve-backup <<EOF
30 3 * * * root /opt/vivaleve/backup.sh >> /var/log/vivaleve-backup.log 2>&1
EOF
if command -v ufw >/dev/null 2>&1; then
    ufw allow OpenSSH >/dev/null; ufw allow 'Nginx Full' >/dev/null; ufw --force enable >/dev/null
fi

echo
echo "Instalação concluída."
echo "  App:    https://$APP_DOMINIO"
echo "  Painel: https://$PAINEL_DOMINIO"
echo "Próximo passo: criar o primeiro administrador (veja o LEIA-ME, seção 'Primeiro acesso')."
