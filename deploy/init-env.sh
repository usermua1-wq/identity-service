#!/bin/bash
# Makes deploy/.env with new random secrets: ./init-env.sh truongtam.vn email@example.com
set -euo pipefail
cd "$(dirname "$0")"
[ $# -eq 2 ] || { echo "Usage: $0 <domain> <email>" >&2; exit 2; }
[ ! -e .env ] || { echo "deploy/.env already exists; not touching it (new keys would lock the database out)." >&2; exit 1; }
umask 077
admin="$(openssl rand -hex 8)"
sed -e "s|^DOMAIN=.*|DOMAIN=$1|" \
    -e "s|^ACME_EMAIL=.*|ACME_EMAIL=$2|" \
    -e "s|^MYSQL_ROOT_PASSWORD=.*|MYSQL_ROOT_PASSWORD=$(openssl rand -hex 24)|" \
    -e "s|^IDENTITY_DB_PASSWORD=.*|IDENTITY_DB_PASSWORD=$(openssl rand -hex 24)|" \
    -e "s|^FINANCE_DB_PASSWORD=.*|FINANCE_DB_PASSWORD=$(openssl rand -hex 24)|" \
    -e "s|^JWT_SIGNING_KEY=.*|JWT_SIGNING_KEY=$(openssl rand -hex 64)|" \
    -e "s|^LOG_INGEST_KEY=.*|LOG_INGEST_KEY=$(openssl rand -hex 32)|" \
    -e "s|^INTERNAL_API_KEY=.*|INTERNAL_API_KEY=$(openssl rand -hex 32)|" \
    -e "s|^ADMIN_PASSWORD=.*|ADMIN_PASSWORD=$admin|" .env.example > .env
echo "deploy/.env written. First login: admin / $admin (must be changed at once)."
