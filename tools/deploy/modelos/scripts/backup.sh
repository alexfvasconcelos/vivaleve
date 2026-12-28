#!/usr/bin/env bash
# Backup diário do banco (cron 03:30). Guarda 14 dias em /opt/vivaleve/backup.
# Os dados de saúde já estão cifrados no banco; a chave fica em /etc/vivaleve/vivaleve.env (guarde cópia offline).
# Restaurar: gunzip -c ARQUIVO.sql.gz | mariadb vivaleve
set -euo pipefail
DESTINO=/opt/vivaleve/backup
ARQUIVO="$DESTINO/vivaleve-$(date +%Y%m%d-%H%M).sql.gz"
mariadb-dump --single-transaction --routines --triggers vivaleve | gzip > "$ARQUIVO"
chmod 600 "$ARQUIVO"
find "$DESTINO" -name 'vivaleve-*.sql.gz' -mtime +14 -delete
echo "$(date -Is) backup ok: $ARQUIVO ($(du -h "$ARQUIVO" | cut -f1))"
