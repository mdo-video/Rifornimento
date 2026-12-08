#!/usr/bin/env bash
# Package pinned Tesseract4Android release + Italian fast LSTM model.
set -euo pipefail
out="$1"
mkdir -p "$out" assets/receipt_ocr/licenses
out="$(realpath "$out")"
fetch(){ curl --fail --location --silent --show-error --retry 2 --connect-timeout 15 --max-time 180 "$1" -o "$2"; }
aar="$out/tesseract.aar"
if ! fetch "https://jitpack.io/cz/adaptech/tesseract4android/tesseract4android/4.9.0/tesseract4android-4.9.0.aar" "$aar"; then
  fetch "https://jitpack.io/com/github/adaptech-cz/Tesseract4Android/tesseract4android/4.9.0/tesseract4android-4.9.0.aar" "$aar"
fi
unzip -tq "$aar"
unzip -p "$aar" classes.jar > "$out/classes.jar"
jar tf "$out/classes.jar" | grep 'com/googlecode/tesseract/android/TessBaseAPI.class' >/dev/null
mkdir -p "$out/native"
unzip -qo "$aar" 'jni/*/*.so' -d "$out/native"
mv "$out/native/jni" "$out/native/lib"
for abi in arm64-v8a armeabi-v7a x86 x86_64; do
  for lib in jpeg pngx leptonica tesseract; do test -s "$out/native/lib/$abi/lib$lib.so"; done
done
modelroot="https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/65727574dfcd264acbb0c3e07860e4e9e9b22185"
fetch "$modelroot/ita.traineddata" assets/receipt_ocr/ita.traineddata
test "$(git hash-object assets/receipt_ocr/ita.traineddata)" = "edbffbe0e51892b240630b5eeabededa7e7c9c4f"
fetch "$modelroot/LICENSE" assets/receipt_ocr/licenses/tessdata.txt
root="https://raw.githubusercontent.com/adaptech-cz/Tesseract4Android/15c534717b1cb58261b58d4e4c1200c7f81f668c"
fetch "$root/LICENSE" assets/receipt_ocr/licenses/Tesseract4Android.txt
fetch "$root/tesseract4android/src/main/cpp/tesseract/src/LICENSE" assets/receipt_ocr/licenses/tesseract.txt
fetch "$root/tesseract4android/src/main/cpp/leptonica/src/leptonica-license.txt" assets/receipt_ocr/licenses/leptonica.txt
fetch "$root/tesseract4android/src/main/cpp/libpng/src/LICENSE" assets/receipt_ocr/licenses/libpng.txt
fetch "$root/tesseract4android/src/main/cpp/libjpeg/src/README" assets/receipt_ocr/licenses/libjpeg.txt
sha256sum "$aar" assets/receipt_ocr/ita.traineddata
