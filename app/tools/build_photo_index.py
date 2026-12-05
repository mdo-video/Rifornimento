"""Build a compact photo filename index from the CC0 CarImages rights manifest.
No images are downloaded. The app checks live Commons licences before display.
Only explicit generation paths are retained; model-only paths are excluded.
"""
import csv, sys, re, unicodedata
from urllib.parse import urlparse, unquote
def slug(s):
    s=unicodedata.normalize("NFKD",s).encode("ascii","ignore").decode().lower()
    return re.sub(r"[^a-z0-9]+","-",s).strip("-")
def build(src, dest):
    out=set()
    with open(src,encoding="utf-8-sig",newline="") as f:
        rows=csv.DictReader(f)
        required={"carimages_url","source_filename","source_page_url","license_code"}
        if not required.issubset(rows.fieldnames or []): raise ValueError("unexpected manifest columns")
        for r in rows:
            u=urlparse(r["carimages_url"])
            parts=[unquote(p) for p in u.path.split("/") if p]
            if u.scheme!="https" or u.hostname not in ("carimages.org","www.carimages.org") or len(parts)!=4 or parts[0]!="cars": continue
            source=urlparse(r["source_page_url"])
            if source.scheme!="https" or source.hostname!="commons.wikimedia.org": continue
            name=r["source_filename"].removeprefix("File:").replace("_"," ")
            if not name or len(name)>300 or any(x in name for x in "\r\n\t|") or not re.search(r"\.(jpg|jpeg|png|webp)$",name,re.I): continue
            out.add((slug(parts[1]+" "+parts[2]),slug(parts[3]),name))
    if len(out)<1000: raise ValueError(f"only {len(out)} generation-indexed photos")
    with open(dest,"w",encoding="utf-8",newline="\n") as f:
        for row in sorted(out): f.write("\t".join(row)+"\n")
    print(f"CarImages: {len(out)} filenames across {len({x[:2] for x in out})} model-generation groups")
if __name__=="__main__": build(sys.argv[1],sys.argv[2])
