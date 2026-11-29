#!/usr/bin/env bash
# Eklentileri derler ve sunucuyu arka planda (7/24) başlatır.
set -euo pipefail
cd "$(dirname "$0")/.."

if [ ! -f .env ]; then
  cp .env.example .env
  sed -i "s/^RCON_PASSWORD=.*/RCON_PASSWORD=$(head -c 16 /dev/urandom | od -An -tx1 | tr -d ' \n')/" .env
  echo ">> .env oluşturuldu (rastgele RCON şifresiyle). RAM/OP ayarları için düzenleyebilirsin."
fi

./scripts/build-plugins.sh
if grep -qE '^PLAYIT_SECRET_KEY=.+' .env; then
  docker compose --profile playit up -d
  echo ">> playit.gg tüneli açık - adresi https://playit.gg/account/tunnels sayfasında görürsün."
else
  docker compose up -d
fi
echo
echo ">> Sunucu açılıyor. Loglar: docker compose logs -f mc"
echo ">> Bağlanmak için: <sunucu-ip>:$(grep -E '^SERVER_PORT=' .env | cut -d= -f2 || echo 25565)"
