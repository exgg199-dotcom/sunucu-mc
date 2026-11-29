#!/usr/bin/env bash
# Docker OLMADAN çalıştırma (Java 25 gerekir). Sunucu çökerse/kapanırsa 10 sn sonra
# kendini yeniden başlatır. Ekranda açık tutmak için: screen -S mc ./scripts/run-without-docker.sh
set -euo pipefail
cd "$(dirname "$0")/.."
VERSION="26.3"
MEMORY="${MEMORY:-4G}"
mkdir -p data/plugins && cd data

echo "eula=true" > eula.txt
# 26.x varsayılan olarak whitelist açık geliyor - herkes girebilsin
[ -f server.properties ] && sed -i "s/^white-list=true/white-list=false/" server.properties
if [ ! -f server.properties ]; then
  printf "online-mode=false\nwhite-list=false\nenforce-secure-profile=false\nmotd=SUNUCU - SMP | Skyblock\nmax-players=100\nspawn-protection=0\n" > server.properties
fi

if [ ! -f paper.jar ]; then
  echo ">> Paper $VERSION indiriliyor..."
  URL=$(curl -fsSL "https://fill.papermc.io/v3/projects/paper/versions/$VERSION/builds/latest" \
        | python3 -c 'import sys,json;print(json.load(sys.stdin)["downloads"]["server:default"]["url"])')
  curl -fsSL -o paper.jar "$URL"
fi

# Modrinth eklentileri (yoksa indir)
for slug in viaversion viabackwards viarewind authmereloaded packetevents luckperms bentobox bskyblock worldedit worldguard chunky; do
  if ! ls plugins | grep -qi "^$slug"; then
    url=$(curl -fsSL "https://api.modrinth.com/v2/project/$slug/version?loaders=%5B%22paper%22%5D&game_versions=%5B%22$VERSION%22%5D" \
          | python3 -c 'import sys,json;d=json.load(sys.stdin);print(d[0]["files"][0]["url"] if d else "")')
    [ -n "$url" ] && curl -fsSL -o "plugins/$slug.jar" "$url" && echo ">> $slug indirildi"
  fi
done
[ -f plugins/essentialsx.jar ] || curl -fsSL -o plugins/essentialsx.jar \
  https://cdn.modrinth.com/data/hXiIvTyT/versions/nY6VN1XH/EssentialsX-2.22.0.jar
cp ../build/plugins/*.jar plugins/ 2>/dev/null || cp ../hazir-eklentiler/*.jar plugins/

[ "${SADECE_HAZIRLA:-0}" = "1" ] && exit 0

while true; do
  java -Xms"$MEMORY" -Xmx"$MEMORY" -XX:+UseG1GC -XX:+ParallelRefProcEnabled -XX:MaxGCPauseMillis=200 \
       -XX:+UnlockExperimentalVMOptions -XX:+DisableExplicitGC -XX:+AlwaysPreTouch \
       -XX:G1NewSizePercent=30 -XX:G1MaxNewSizePercent=40 -XX:G1HeapRegionSize=8M \
       -XX:G1ReservePercent=20 -XX:InitiatingHeapOccupancyPercent=15 \
       -jar paper.jar --nogui || true
  echo ">> Sunucu kapandı, 10 saniye içinde yeniden başlıyor (durdurmak için Ctrl+C)..."
  sleep 10
done
