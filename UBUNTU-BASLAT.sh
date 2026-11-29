#!/usr/bin/env bash
# =====================================================================
#  SUNUCU - Ubuntu tek komut başlatıcı (PC veya VPS, Docker gerekmez)
#    bash UBUNTU-BASLAT.sh
#  - Java 25, Paper 26.3, tüm eklentiler ve playit.gg tünelini kurar
#  - Sunucuyu "screen" içinde arka planda 7/24 çalıştırır (çökerse yeniden başlar)
#  - playit.gg sayesinde port açmadan, farklı internetlerden (iPhone dahil) girilir
# =====================================================================
set -euo pipefail
cd "$(dirname "$0")"
ROOT="$PWD"

SUDO=""; [ "$(id -u)" -ne 0 ] && SUDO="sudo"

echo ">> Gerekli paketler kuruluyor (Java 25, screen, curl, python3)..."
$SUDO apt-get update -qq
$SUDO apt-get install -y -qq openjdk-25-jre-headless screen curl python3 >/dev/null

# Kendi eklentilerimiz: derlenmiş hali repoda hazır
mkdir -p build/plugins
cp hazir-eklentiler/*.jar build/plugins/

# Sunucu dosyalarını hazırla (Paper + eklentiler) - döngüye girmeden
SADECE_HAZIRLA=1 ./scripts/run-without-docker.sh

# playit.gg ajanı
ARCH=$(uname -m); case "$ARCH" in x86_64) PA=amd64 ;; aarch64|arm64) PA=aarch64 ;; *) PA="" ;; esac
if [ -n "$PA" ] && [ ! -x data/playit ]; then
  echo ">> playit.gg indiriliyor..."
  curl -fsSL -o data/playit "https://github.com/playit-cloud/playit-agent/releases/latest/download/playit-linux-$PA"
  chmod +x data/playit
fi

# RAM: toplam belleğin yarısı (2-6 GB arası)
TOTAL_GB=$(( $(grep MemTotal /proc/meminfo | awk '{print $2}') / 1024 / 1024 ))
RAM=$(( TOTAL_GB / 2 )); [ "$RAM" -lt 2 ] && RAM=2; [ "$RAM" -gt 6 ] && RAM=6

screen -S mc -X quit >/dev/null 2>&1 || true
MEMORY="${RAM}G" screen -dmS mc bash -c "MEMORY=${RAM}G '$ROOT/scripts/run-without-docker.sh'"
# playit 2.x Linux ajanı bir "secret key" ister: playit.gg -> Agents -> Add Agent ile alınır.
# Key'i ya komuta ver (bash UBUNTU-BASLAT.sh <KEY>) ya da playit-secret.txt dosyasına yaz.
PLAYIT_KEY="${1:-${PLAYIT_SECRET_KEY:-}}"
[ -z "$PLAYIT_KEY" ] && [ -f playit-secret.txt ] && PLAYIT_KEY="$(tr -d ' \r\n' < playit-secret.txt)"
PLAYIT_ON=0
if [ -x data/playit ] && [ -n "$PLAYIT_KEY" ]; then
  echo "$PLAYIT_KEY" > playit-secret.txt && chmod 600 playit-secret.txt
  screen -S playit -X quit >/dev/null 2>&1 || true
  screen -dmS playit bash -c "cd '$ROOT/data' && ./playit --secret \"\$(cat '$ROOT/playit-secret.txt')\" -l '$ROOT/data/playit.log'"
  PLAYIT_ON=1
fi

cat <<MSG

=================================================================
 Sunucu arka planda açılıyor (${RAM} GB RAM). İlk açılış ~1 dk sürer.

 1) playit tüneli: $( [ "$PLAYIT_ON" = 1 ] && echo "AÇIK" || echo "KAPALI - secret key verilmedi" )
    - https://playit.gg -> giriş yap -> Agents -> "Add Agent" -> çıkan secret key'i kopyala
    - bash UBUNTU-BASLAT.sh <SECRET_KEY>   (bir kere yeter, sonra kaydedilir)
    - playit.gg -> Tunnels -> "Minecraft Java" tüneli, yerel adres 127.0.0.1:25565
      -> verilen adresi (xxx.joinmc.link) not al
 2) Minecraft'ta (iPhone dahil) bu adrese İLK SEN GİR,
    /register <şifre> <şifre> yaz -> OP sana verilir.

 Konsol: screen -r mc   (çıkış: Ctrl+A sonra D)
 Kapat : screen -S mc -X stuff "stop\$(printf '\r')" ; screen -S mc -X quit
=================================================================
MSG
