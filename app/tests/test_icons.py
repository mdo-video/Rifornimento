from pathlib import Path
import xml.etree.ElementTree as ET
import re
root = Path(__file__).resolve().parents[1]
draw = root / "res/drawable"
ns = "{http://schemas.android.com/apk/res/android}"
expected = {"i_"+s for s in "add back car check delete download euro fuel history home import locate location nav refresh route settings trend update".split()}
assert {p.stem for p in draw.glob("i_*.xml")} == expected
assert not list(draw.glob("nav_*.xml")), "Duplicate navigation vector"
for p in draw.glob("i_*.xml"):
    v = ET.parse(p).getroot()
    assert v.tag == "vector", p
    for attr, value in {"width":"24dp","height":"24dp","viewportWidth":"24","viewportHeight":"24"}.items():
        assert v.get(ns+attr)==value, (p,attr)
    assert v.findall("path"), p
    for part in v.findall("path"):
        for attr,value in {"fillColor":"#00000000","strokeColor":"#FFFFFFFF","strokeWidth":"2","strokeLineCap":"round","strokeLineJoin":"round"}.items():
            assert part.get(ns+attr)==value,(p,attr)
aliases=ET.parse(root/"res/values/icon_aliases.xml").getroot()
assert {x.get("name"):x.text for x in aliases}=={"nav_"+n:"@drawable/i_"+n for n in ("home","route","history","settings")}
ui=(root/"src/com/mdovideo/rifornimento/Ui.java").read_text()
assert "int[] icons={R.drawable.i_home,R.drawable.i_route,R.drawable.i_history,R.drawable.i_settings};" in ui
for p in (root/"src").rglob("*.java"):
    assert not re.search(r"R\.drawable\.nav_(home|route|history|settings)\b",p.read_text()),p
print("Icon system: 19 canonical vectors, shared navigation OK")
