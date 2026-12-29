"""Check the cargo labels and artwork packaged in an Android build."""
import re
import sys
from pathlib import Path
import xml.etree.ElementTree as ET
import zipfile

MODULE = Path(__file__).resolve().parents[2] / "SpaceTrader"
MAIN = MODULE / "src/main"
ANDROID = "{http://schemas.android.com/apk/res/android}"
TABLES = ("buy_cargo", "sell_cargo", "plunder_cargo", "dump_cargo", "average_prices")


def verify(apk):
    data = MAIN / "java/de/anderdonau/spacetrader/DataTypes/Tradeitems.java"
    names = re.findall(r'new Tradeitem\(\s*"([^"]+)"', data.read_text(encoding="utf8"))
    assert len(names) == 10 and len(set(names)) == 10
    preview = ET.parse(MODULE / "src/portArt/res/values/port_art.xml")
    styles = {s.get("name"): s for s in preview.findall("style")}
    for table in TABLES:
        xml = ET.parse(MAIN / f"res/layout/fragment_{table}.xml")
        rows = xml.findall(".//TableRow")
        assert len(rows) == len(names), table
        for name, row in zip(names, rows):
            label = row.find(f"TextView[@style='@style/CargoLabel.{name}']")
            assert label is not None and label.get(ANDROID + "text") == name, (table, name)
            style = styles[f"CargoLabel.{name}"]
            assert style.find("item[@name='android:drawableStart']").text == "@drawable/st2_" + name.lower()
            actions = [v for v in row if v.tag.endswith(".STButton")]
            assert len(actions) == (1 if table == "average_prices" else 2)
            assert all(v.get(ANDROID + "onClick") and v.get(ANDROID + "id") for v in actions)
    with zipfile.ZipFile(apk) as package:
        assert package.testzip() is None
        assert not any(n.endswith((".glb", ".gltf", ".tscn", ".zip", ".pck")) for n in package.namelist())
        for name in names + ["port", "yard"]:
            file = f"st2_{name.lower()}.webp"
            resource, = (n for n in package.namelist() if n.endswith("/" + file))
            original, = (MODULE / "local-art/res").glob("drawable*/" + file)
            blob = package.read(resource)
            assert blob[8:12] == b"WEBP" and blob == original.read_bytes(), file
    print(f"Passed: {len(TABLES) * len(names)} cargo rows, 12 matching renders, no model packs.")


if __name__ == "__main__":
    verify(Path(sys.argv[1]))
