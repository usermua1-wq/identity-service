#!/bin/bash
# Replaces ALL data in the main database with a backup (.sql or .sql.gz): ./restore.sh backups/db-....sql.gz
set -euo pipefail
cd "$(dirname "$0")"
[ $# -eq 1 ] && [ -f "$1" ] || { echo "Usage: $0 <backup file, path from deploy/>" >&2; exit 2; }
file="$1"
read_file() { case "$file" in *.gz) gzip -dc "$file";; *) cat "$file";; esac; }
read_file | tail -c 200 | grep -q 'Dump completed' || { echo "$file is not a complete dump" >&2; exit 1; }
echo "This REPLACES all current data with $file. The site is down meanwhile."
read -r -p "Type RESTORE to go on: " answer
[ "$answer" = RESTORE ] || { echo "Nothing changed."; exit 1; }

./backup.sh          # the current state, in case this was a mistake
docker compose stop web gateway identity
root() { docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql -uroot --default-character-set=utf8mb4 "$@"' sh "$@"; }
root -e 'DROP DATABASE IF EXISTS identity_service; CREATE DATABASE identity_service CHARACTER SET utf8mb4;'
read_file | root identity_service
docker compose up -d --wait --wait-timeout 300
echo "Restored from $file."
