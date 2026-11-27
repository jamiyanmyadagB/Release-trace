#!/usr/bin/env sh
set -eu
[ -f .env ] || { echo 'Missing .env. Copy .env.example to .env first.' >&2; exit 1; }
docker compose up -d
docker compose ps
