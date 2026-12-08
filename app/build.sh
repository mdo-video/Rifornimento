#!/usr/bin/env bash
# Compila l'APK senza Gradle. Ubuntu/Debian:
#   sudo apt install openjdk-21-jdk aapt apksigner zipalign dalvik-exchange android-sdk-platform-23
set -euo pipefail
cd "$(dirname "$0")"
JAR=${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}
rm -rf build && mkdir -p build/classes build/gen build/dex
# Upstream pinned source is prepared by CI or supplied by the developer.
BROUTER_SOURCE=${BROUTER_SOURCE:?Set BROUTER_SOURCE to pinned BRouter 1.7.10 checkout}
test "$(git -C "$BROUTER_SOURCE" rev-parse HEAD)" = "4d2639af77ea5ed9c30d3e400764eb6f9e8522da"
mkdir -p assets/brouter
cp "$BROUTER_SOURCE/LICENSE" assets/brouter/LICENSE.txt
cp "$BROUTER_SOURCE/misc/profiles2/lookups.dat" assets/brouter/
sh "$BROUTER_SOURCE/misc/scripts/generate_profile_variants.sh"
cp "$BROUTER_SOURCE/misc/profiles2/car-fast.brf" assets/brouter/
cp "$BROUTER_SOURCE/misc/profiles2/car-eco.brf" assets/brouter/
# Explicitly enable the upstream toll avoidance switch; profile name is local.
sed -E 's/^(assign[[:space:]]+avoid_toll[[:space:]]*=[[:space:]]*)false/\1true/' assets/brouter/car-fast.brf > assets/brouter/car-fast-avoid-tolls.brf
grep -Eq '^assign[[:space:]]+avoid_toll[[:space:]]*=[[:space:]]*true' assets/brouter/car-fast-avoid-tolls.brf
test -s assets/brouter/car-fast.brf && test -s assets/brouter/car-eco.brf
modules=(brouter-util brouter-codec brouter-expressions brouter-mapaccess brouter-core)
: > build/brouter-sources.txt
for module in "${modules[@]}"; do find "$BROUTER_SOURCE/$module/src/main/java" -name '*.java' >> build/brouter-sources.txt; done
javac -nowarn -encoding UTF-8 --release 11 -d build/classes @build/brouter-sources.txt
# OCR runtime and Italian model: required for this release; fail before publishing if unavailable.
bash tools/prepare_ocr.sh build/ocr
# Always embed the changelog belonging to the version actually being packaged.
VERSION=$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' AndroidManifest.xml | head -n 1)
test -n "$VERSION"
test -s "changelog/v$VERSION.md"
cp "changelog/v$VERSION.md" assets/changelog.md
aapt package -f -m -J build/gen -M AndroidManifest.xml -S res -A assets -I "$JAR" \
  --min-sdk-version 26 --target-sdk-version 34 -F build/unsigned.apk
# Java 8 lambdas are supported by D8 desugaring (min API 26).
javac -nowarn -encoding UTF-8 --release 8 -classpath "$JAR:build/classes" -d build/classes src/com/mdovideo/rifornimento/*.java build/gen/com/mdovideo/rifornimento/R.java
# D8 supports upstream Java 11 bytecode and language desugaring.
D8=${D8:-$(find "${ANDROID_HOME:-/usr/local/lib/android/sdk}/build-tools" -type f -name d8 | sort -V | tail -1)}
test -x "$D8"
jar cf build/classes.jar -C build/classes .
"$D8" --min-api 26 --lib "$JAR" --output build/dex build/classes.jar build/ocr/classes.jar
(cd build/dex && zip -q ../unsigned.apk classes*.dex)
(cd build/ocr/native && zip -qr ../../unsigned.apk lib)
zipalign -f 4 build/unsigned.apk build/aligned.apk
# Gli aggiornamenti si installano solo se firmati con la stessa chiave: non va mai rigenerata.
[ -f debug.keystore ] || { echo "Manca debug.keystore: ripristinalo dallo zip dei sorgenti"; exit 1; }
apksigner sign --ks debug.keystore --ks-pass pass:android --out build/Rifornimento.apk build/aligned.apk
apksigner verify build/Rifornimento.apk
echo "OK: build/Rifornimento.apk"
