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
if [ -x data/playit ]; then
  screen -S playit -X quit >/dev/null 2>&1 || true
  screen -dmS playit bash -c "cd '$ROOT/data' && ./playit"
fi

cat <<MSG

=================================================================
 Sunucu arka planda açılıyor (${RAM} GB RAM). İlk açılış ~1 dk sürer.

 1) playit tüneli:  screen -r playit
    Ekrandaki linke tıkla -> playit.gg'ye giriş yap -> ajanı onayla
    -> "Minecraft Java" tüneli oluştur (yerel: 127.0.0.1:25565)
    -> verilen adresi (xxx.joinmc.link) not al. Çıkış: Ctrl+A sonra D
 2) Minecraft'ta (iPhone dahil) bu adrese İLK SEN GİR,
    /register <şifre> <şifre> yaz -> OP sana verilir.

 Konsol: screen -r mc   (çıkış: Ctrl+A sonra D)
 Kapat : screen -S mc -X stuff "stop\$(printf '\r')" ; screen -S mc -X quit
=================================================================
MSG
