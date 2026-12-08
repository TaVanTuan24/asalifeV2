# Asa Live2D model

v13 (hair D, outer left hair behind the arm) Cubism runtime export: `asa.moc3`, `asa.2048/` and `asa.cdi3.json` copied from `output/asa_hair_v13/export/`. Motions, expressions, physics and this `Asa.model3.json` (with the Body/Head hit areas, whose meshes v13 keeps) are unchanged from v10. `Live2DModelRegistry` loads
`live2d/asa/Asa.model3.json` when that file exists and
`BuildConfig.LIVE2D_PREFER_ASA` is true (the default). If the json is
missing, Home uses Hiyori.

The entry file must be named `Asa.model3.json` (capital A). Relative paths
inside it stay as exported: `asa.moc3`, `asa.2048/texture_00.png`,
`asa.physics3.json`, `asa.cdi3.json`, `motions/`, and `expressions/`.

This README is excluded from the APK (`!*README.md` in
`scripts/apk-ignore-assets.txt`). Do not put `asa.cmo3`, `source/`, or QA
screenshots in this assets folder. Re-export notes are in `docs/live2d.md`.
