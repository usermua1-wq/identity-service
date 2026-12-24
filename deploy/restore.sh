#!/bin/bash
# Replaces ALL data in both databases with a backup (.sql or .sql.gz): ./restore.sh backups/db-....sql.gz
set -euo pipefail
cd "$(dirname "$0")"
[ $# -eq 1 ] && [ -f "$1" ] || { echo "Usage: $0 <backup file, path from deploy/>" >&2; exit 2; }
file="$1"
read_file() { case "$file" in *.gz) gzip -dc "$file";; *) cat "$file";; esac; }
read_file | tail -c 200 | grep -q 'Dump completed' || { echo "$file is not a complete dump" >&2; exit 1; }
# Both databases must be in it: going back in one only would leave invoices without their students, or the reverse.
for db in identity_service finance_service; do
    [ "$(read_file | grep -c "^USE \`$db\`;")" -gt 0 ] || { echo "$file has no database $db" >&2; exit 1; }
done
echo "This REPLACES all current data with $file. The site is down meanwhile."
read -r -p "Type RESTORE to go on: " answer
[ "$answer" = RESTORE ] || { echo "Nothing changed."; exit 1; }

./backup.sh          # the current state, in case this was a mistake
docker compose stop web gateway report finance identity
root() { docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql -uroot --default-character-set=utf8mb4 "$@"' sh "$@"; }
root -e 'DROP DATABASE IF EXISTS identity_service; DROP DATABASE IF EXISTS finance_service;'
read_file | root          # it makes both databases again
docker compose up -d --wait --wait-timeout 300
echo "Restored from $file."
