"""Build the public update manifest from the final signed APK."""
import hashlib
import json
import re
import sys
from pathlib import Path

def manifest(tag, apk, notes):
    if not re.fullmatch(r"v[0-9]{1,9}(?:\.[0-9]{1,9}){1,5}", tag):
        raise ValueError("Invalid version tag")
    size = apk.stat().st_size
    if not 0 < size <= 150 * 1024 * 1024:
        raise ValueError("Invalid APK size")
    digest = hashlib.sha256()
    with apk.open("rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            digest.update(chunk)
    return {
        "tag_name": tag, "draft": False, "prerelease": False,
        "body": notes.read_text(encoding="utf-8") if notes.is_file() else "",
        "assets": [{
            "name": "Rifornimento.apk",
            "browser_download_url": "https://github.com/mdo-video/Rifornimento/releases/download/" + tag + "/Rifornimento.apk",
            "size": size, "digest": "sha256:" + digest.hexdigest()
        }]
    }

if __name__ == "__main__":
    tag, apk, notes, output = sys.argv[1:]
    Path(output).write_text(json.dumps(manifest(tag, Path(apk), Path(notes)), ensure_ascii=False), encoding="utf-8")
