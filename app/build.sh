#!/usr/bin/env bash
# Compila l'APK senza Gradle. Ubuntu/Debian:
#   sudo apt install openjdk-21-jdk aapt apksigner zipalign dalvik-exchange android-sdk-platform-23
set -euo pipefail
cd "$(dirname "$0")"
JAR=${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}
rm -rf build && mkdir -p build/classes build/gen
aapt package -f -m -J build/gen -M AndroidManifest.xml -S res -A assets -I "$JAR" \
  --min-sdk-version 26 --target-sdk-version 34 -F build/unsigned.apk
# Niente lambda nel codice: dalvik-exchange non le converte.
if grep -REn --include="*.java" -- "->|::" src; then echo "Lambda o method reference non supportata"; exit 1; fi
javac -nowarn -encoding UTF-8 --release 8 -classpath "$JAR" -d build/classes src/com/mdovideo/rifornimento/*.java build/gen/com/mdovideo/rifornimento/R.java
dalvik-exchange --dex --min-sdk-version=26 --output=build/classes.dex build/classes
(cd build && zip -q unsigned.apk classes.dex)
zipalign -f 4 build/unsigned.apk build/aligned.apk
# Gli aggiornamenti si installano solo se firmati con la stessa chiave: non va mai rigenerata.
[ -f debug.keystore ] || { echo "Manca debug.keystore: ripristinalo dallo zip dei sorgenti"; exit 1; }
apksigner sign --ks debug.keystore --ks-pass pass:android --out build/Rifornimento.apk build/aligned.apk
apksigner verify build/Rifornimento.apk
echo "OK: build/Rifornimento.apk"
