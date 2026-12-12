#!/usr/bin/env bash
# Compila l'APK senza Gradle. Ubuntu/Debian:
#   sudo apt install openjdk-21-jdk aapt apksigner zipalign dalvik-exchange android-sdk-platform-23
set -euo pipefail
cd "$(dirname "$0")/.."
rm -rf fluid-deps && mkdir -p fluid-deps/classes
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
: > fluid-deps/brouter-sources.txt
for module in "${modules[@]}"; do find "$BROUTER_SOURCE/$module/src/main/java" -name '*.java' >> fluid-deps/brouter-sources.txt; done
javac -nowarn -encoding UTF-8 --release 11 -d fluid-deps/classes @fluid-deps/brouter-sources.txt
# OCR runtime and Italian model: required for this release; fail before publishing if unavailable.
bash tools/prepare_ocr.sh fluid-deps/ocr
# Always embed the changelog belonging to the version actually being packaged.
VERSION=$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' AndroidManifest.xml | head -n 1)
test -n "$VERSION"
test -s "changelog/v$VERSION.md"
cp "changelog/v$VERSION.md" assets/changelog.md
jar cf fluid-deps/brouter.jar -C fluid-deps/classes .
test -s fluid-deps/brouter.jar
test -s fluid-deps/ocr/classes.jar
