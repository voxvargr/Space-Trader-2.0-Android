# Optional game artwork

The APK uses ten cargo icons and two colony views rendered with Godot 4.8.
The [Animpic Studio license](https://animpic.store/license/) covers the 3D assets.
The model packs and standalone renders are excluded from this repository.

For a local build with artwork, supply licensed, extracted Godot packs for SciFiSandbox,
SurvivalFood, SurvivalKit and WeaponsKit. Set `POLY_LIBRARY` to the containing folder
and `GODOT_EXE` to the Godot executable. Run from the repository root.

```powershell
python tools/port-art/render.py "$env:POLY_LIBRARY" "$env:GODOT_EXE"
.\gradlew.bat :SpaceTrader:assembleDefaultFlavorDebug
python tools/port-art/verify.py SpaceTrader/build/outputs/apk/defaultFlavor/debug/SpaceTrader-defaultFlavor-debug.apk
```

Debug builds include the renders when `SpaceTrader/local-art/res` exists.
Use `-PportArtPreview` for a separate test installation with its own saves.
