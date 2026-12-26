"""Protect the size budget and the native functionality shipped to ARM64 devices."""
import os
import pathlib
import sys
import zipfile

apk = pathlib.Path(sys.argv[1])
universal = os.environ.get("RIFORNIMENTO_UNIVERSAL_APK") == "true"
with zipfile.ZipFile(apk) as z:
    natives = {
        f.filename for f in z.infolist()
        if f.filename.startswith("lib/") and f.filename.endswith(".so")
    }
    abis = {name.split("/")[1] for name in natives}
    expected = {"arm64-v8a", "armeabi-v7a", "x86", "x86_64"} if universal else {"arm64-v8a"}
    assert abis == expected, f"Unexpected native architectures: {abis}; expected {expected}"
    for lib in ("liblitertlm_jni.so", "libtesseract.so", "libleptonica.so", "libjpeg.so", "libpngx.so"):
        name = f"lib/arm64-v8a/{lib}"
        assert name in natives, f"Required ARM64 library missing: {name}"
    for entry in ("assets/receipt_ocr/ita.traineddata", "assets/vehicles.tsv", "assets/tanks.tsv", "classes.dex"):
        assert z.getinfo(entry).file_size > 0, f"Required entry empty: {entry}"
    # Do not shrink by changing the main APK to legacy native extraction.
    # ARM64 code stays directly loadable from the APK.
    if not universal:
        assert all(z.getinfo(n).compress_type == zipfile.ZIP_STORED for n in natives), "ARM64 native libraries must remain directly loadable"
        # Firebase AI Logic + App Check add a measured 2.98 MiB to the 38.13 MiB build.
        assert apk.stat().st_size <= 42 * 1024 * 1024, f"APK exceeds 42 MiB: {apk.stat().st_size}"
    print(f"APK {apk.stat().st_size:,} bytes ({apk.stat().st_size / 2**20:.2f} MiB); ABI {', '.join(sorted(abis))}; native AI and OCR intact")
