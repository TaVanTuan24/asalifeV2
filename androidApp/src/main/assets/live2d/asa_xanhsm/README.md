# Asa v12 (Xanh SM uniform)

Cubism runtime export copied from `output/asa_v12_xanhsm/export/` (PR #46).
`Live2DModelRegistry.forOutfit` loads `live2d/asa_xanhsm/Asa.model3.json`
instead of `live2d/asa/` while the "Đồng phục Xanh SM" outfit
(`outfit.xanhsm.v1`) is worn. Face, rig, motions and physics match
v10; only the outfit differs, plus the `Talk` and `WakeUp` motion groups.
2026-12-08: hair switched to v13 (outer left hair behind the arm) and the shoulder fill refit; `asa.moc3`, `asa.2048/` and `asa.cdi3.json` re-copied.
