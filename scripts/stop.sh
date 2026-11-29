#!/usr/bin/env bash
# Sunucuyu dünyayı kaydederek güvenli şekilde kapatır.
set -euo pipefail
cd "$(dirname "$0")/.."
docker compose stop
