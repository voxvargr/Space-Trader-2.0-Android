"""Stage just the chosen Animpic prefabs, then bake them with Godot 4."""
import argparse
import json
from pathlib import Path
import re
import shutil
import subprocess
from urllib.parse import unquote

ROOT = Path(__file__).resolve().parents[2]
STAGE = ROOT / "build" / "port-art"
OUTPUT = ROOT / "SpaceTrader" / "local-art" / "res"
SCIFI = "SciFiSandbox"
SCENES = {
    "water": ("SurvivalFood", "Prefab/SM_Water_Package"),
    "furs": ("SurvivalKit", "Prefabs/Piece_Of_Leather"),
    "food": ("SurvivalKit", "Prefabs/Apple_01"),
    "ore": (SCIFI, "Prefabs/Deposits/SM_Handful_of_Cooper_Ore"),
    "games": (SCIFI, "Prefabs/Aditional/SM_Computer"),
    "firearms": ("WeaponsKit", "Prefabs/SM_Army_Pistol"),
    "medicine": ("SurvivalKit", "Prefabs/Medical_Kit"),
    "machines": (SCIFI, "Prefabs/ConveyorSystem/SM_Foundry"),
    "narcotics": (SCIFI, "Prefabs/Laboratory/SM_Mixture_01_A"),
    "robots": (SCIFI, "Prefabs/Vehicles/Marsaxod_Type_3_BIG"),
    "port": (SCIFI, "Store/Showcase"),
    "yard": (SCIFI, "Store/Showcase"),
}


def stage_pack(base, src, seen):
    """Follow file references only within this pack. Never run a vendor project."""
    src = src.resolve(strict=True)
    rel = src.relative_to(base)
    if src in seen:
        return
    seen.add(src)
    ext = src.suffix.lower()
    if ext not in {".tscn", ".tres", ".gltf", ".bin", ".png", ".res", ".gdshader"}:
        raise ValueError(f"Unexpected dependency {rel}")
    dst = STAGE / rel
    dst.parent.mkdir(parents=True, exist_ok=True)
    if ext in {".tres", ".tscn"}:
        # Staged imports have their own UIDs. Use explicit resource paths.
        text = re.sub(r' uid="uid://[^"]+"(?= path=)', '', src.read_text(encoding="utf8"))
        if not dst.exists() or dst.read_text(encoding="utf8") != text:
            dst.write_text(text, encoding="utf8")
        for dep in re.findall(r'path="res://([^"]+)"', text):
            stage_pack(base, base / dep, seen)
    elif not dst.exists() or src.stat().st_mtime_ns != dst.stat().st_mtime_ns:
        shutil.copy2(src, dst)
    if ext == ".gltf":
        gltf = json.loads(src.read_text(encoding="utf8"))
        for ref in gltf.get("buffers", []) + gltf.get("images", []):
            uri = ref.get("uri", "")
            if uri and not uri.startswith("data:"):
                stage_pack(base, src.parent / unquote(uri), seen)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("library", type=Path)
    parser.add_argument("godot", type=Path)
    args = parser.parse_args()
    STAGE.mkdir(exist_ok=True, parents=True)
    paths, seen = {}, set()
    for key, (pack, prefab) in SCENES.items():
        folder, = (d for d in args.library.glob(f"POLY_{pack}_Godot4_*") if d.is_dir())
        base = (folder / f"POLY_{pack}").resolve(strict=True)
        relative = f"AnimpicStudio/{pack}/{prefab}.tscn"
        stage_pack(base, base / relative, seen)
        paths[key] = "res://" + relative
    print(f"Staged {len(seen)} files for {len(paths)} renders.", flush=True)
    (STAGE / "project.godot").write_text(
        'config_version=5\n[application]\nconfig/name="Space Trader art bake"\n'
        '[display]\nwindow/size/viewport_width=128\nwindow/size/viewport_height=128\n'
        'window/size/no_focus=true\n', encoding="utf8")
    (STAGE / "scenes.json").write_text(json.dumps(paths), encoding="utf8")
    shutil.copyfile(Path(__file__).with_name("bake.gd"), STAGE / "bake.gd")
    command = [str(args.godot.resolve(strict=True)), "--path", str(STAGE)]
    subprocess.run(command + ["--headless", "--import"], check=True, timeout=240)
    subprocess.run(command + ["--minimized", "--audio-driver", "Dummy", "--script",
                              "res://bake.gd", "--", str(OUTPUT)], check=True, timeout=180)


if __name__ == "__main__":
    main()
