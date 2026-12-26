#!/usr/bin/env bash
# Production Gradle build, same package and existing signing key.
set -euo pipefail
cd "$(dirname "$0")"
test -f debug.keystore
bash tools/prepare_fluid.sh
gradle assembleRelease --no-daemon "-PuniversalApk=${RIFORNIMENTO_UNIVERSAL_APK:-false}"
APK=$(find build/outputs/apk/release -name '*-unsigned.apk' -print -quit)
test -s "$APK"
apksigner sign --ks debug.keystore --ks-pass pass:android --out build/Rifornimento.apk "$APK"
apksigner verify --verbose --print-certs build/Rifornimento.apk
echo "OK: build/Rifornimento.apk"

