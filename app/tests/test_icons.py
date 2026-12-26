from pathlib import Path
import xml.etree.ElementTree as ET
import re
root = Path(__file__).resolve().parents[1]
draw = root / "res/drawable"
ns = "{http://schemas.android.com/apk/res/android}"
expected = {"i_"+s for s in "add back car check delete download euro fuel health history home import locate location nav refresh route settings trend update".split()}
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
# v1.77: order and destination must match the approved navigation layout.
assert "String[] names={\"Home\",\"Rifornimenti\",\"Viaggi\",\"Salute\",\"Altro\"};" in ui
assert "int[] icons={R.drawable.i_home,R.drawable.i_fuel,R.drawable.i_route,R.drawable.i_health,R.drawable.i_settings};" in ui
assert "final int tab=selected==0?0:selected==1?1:selected==3?2:selected==4?3:4;" in ui
assert "Class<?> target=dest==0?MainActivity.class:dest==1?HistoryActivity.class:dest==2?TripActivity.class:dest==3?HealthActivity.class:SettingsActivity.class;" in ui
for p in (root/"src").rglob("*.java"):
    assert not re.search(r"R\.drawable\.nav_(home|route|history|settings)\b",p.read_text()),p
assert "p.railHost.setGravity(Gravity.CENTER_VERTICAL|Gravity.CENTER_HORIZONTAL);" in ui, "Tablet navigation must be vertically centered"
assert "shell.addView(p.railHost,new LinearLayout.LayoutParams(" in ui
print("Icon system: 20 canonical vectors, shared navigation OK")
