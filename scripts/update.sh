#!/usr/bin/env bash
# Repo'daki son değişiklikleri çeker, eklentileri yeniden derler ve sunucuyu yeniden başlatır.
set -euo pipefail
cd "$(dirname "$0")/.."
git pull --ff-only
./scripts/build-plugins.sh
docker compose pull
docker compose up -d --force-recreate
