#!/bin/bash
# Dumps both databases (identity_service, finance_service: one file, one moment) to deploy/backups/db-<time>.sql.gz, keeps the newest BACKUP_KEEP files, and copies them to
# BACKUP_REMOTE with rclone when that is set. The query log (text files, 3 days) is not backed up.
set -euo pipefail
cd "$(dirname "$0")"
value() { sed -n "s/^$1=//p" .env | tail -1; }
umask 077
mkdir -p backups
file="backups/db-$(date +%Y%m%d-%H%M%S).sql.gz"
trap 'rm -f "$file.part"' EXIT
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysqldump -uroot --single-transaction --routines --triggers --no-tablespaces --default-character-set=utf8mb4 --databases identity_service finance_service' | gzip > "$file.part"
gzip -dc "$file.part" | tail -c 200 | grep -q 'Dump completed' || { echo "Backup is incomplete" >&2; exit 1; }
mv "$file.part" "$file"
echo "Backup: deploy/$file ($(du -h "$file" | cut -f1))"

keep="$(value BACKUP_KEEP)"
ls -1 backups/db-*.sql.gz | sort -r | tail -n "+$(( ${keep:-14} + 1 ))" | while read -r old; do rm -f "$old"; done

remote="$(value BACKUP_REMOTE)"
if [ -n "$remote" ]; then rclone copy "$file" "$remote" && echo "Copied to $remote"; fi
