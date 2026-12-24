#!/bin/bash
# Installs or updates the site:
#   ./deploy.sh <tag>     images from the registry (tag = Git commit)
#   ./deploy.sh --build   builds the images here, from the source around this folder
# Backs up the database first, waits until every service is healthy, then checks the site.
set -euo pipefail
cd "$(dirname "$0")"
[ $# -eq 1 ] || { echo "Usage: $0 <tag> | --build" >&2; exit 2; }
[ -f .env ] || { echo "No deploy/.env yet: run ./init-env.sh first." >&2; exit 1; }
value() { sed -n "s/^$1=//p" .env | tail -1; }

previous="$(value IMAGE_TAG)"
if [ "$1" = --build ]; then tag="local-$(date +%Y%m%d-%H%M%S)"; else tag="$1"; fi
[[ "$tag" =~ ^[A-Za-z0-9._-]+$ ]] || { echo "Bad tag: $tag" >&2; exit 2; }

# The shell's value wins over .env, so .env changes only after the images are here.
export IMAGE_TAG="$tag"
if [ "$1" = --build ]; then docker compose build; else docker compose pull; fi

if [ -n "$(docker compose ps -q mysql)" ]; then ./backup.sh; fi

sed -i "s|^IMAGE_TAG=.*|IMAGE_TAG=$tag|" .env
if ! docker compose up -d --wait --wait-timeout 300 --remove-orphans; then
    docker compose ps
    docker compose logs --tail 40 identity log report finance gateway web
    echo "FAILED. Version before: $previous. To go back: ./deploy.sh $previous (docs/DEPLOY.md, Quay lại bản cũ)" >&2
    exit 1
fi

site="https://$(value DOMAIN)"
code="$(curl -s -o /dev/null -m 20 --retry 5 --retry-delay 5 --retry-all-errors -w '%{http_code}' "$site/api/v1/identity/me" || true)"
if [ "$code" != 401 ]; then
    echo "The services run, but $site/api/v1/identity/me answered $code instead of 401. Check DNS, ports 80/443 and: docker compose logs web" >&2
    exit 1
fi
echo "Live: $site (version $tag, before: $previous)"
