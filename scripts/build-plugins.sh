#!/usr/bin/env bash
# KalkanAC ve SunucuCore eklentilerini derleyip build/plugins/ içine koyar.
# Bilgisayarda Java 25 + Maven varsa onları, yoksa Docker içindeki Maven'ı kullanır.
set -euo pipefail
cd "$(dirname "$0")/.."

if command -v mvn >/dev/null 2>&1 && mvn -v 2>&1 | grep -qE 'Java version: (2[1-9]|[3-9][0-9])'; then
  (cd plugins && mvn -q -B package)
else
  echo ">> Yerel Java 25/Maven bulunamadı, Docker ile derleniyor..."
  docker run --rm -v "$PWD/plugins":/src -v "$HOME/.m2":/root/.m2 -w /src \
    maven:3.9-eclipse-temurin-21 mvn -q -B package
fi

mkdir -p build/plugins
rm -f build/plugins/KalkanAC-*.jar build/plugins/SunucuCore-*.jar
cp plugins/kalkan-ac/target/KalkanAC-*.jar plugins/sunucu-core/target/SunucuCore-*.jar build/plugins/
echo ">> Hazır:"; ls -1 build/plugins
