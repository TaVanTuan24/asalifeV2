# Asa v12 (Xanh SM uniform)

Cubism runtime export copied from `output/asa_v12_xanhsm/export/` (PR #46).
`Live2DModelRegistry.forOutfit` loads `live2d/asa_xanhsm/Asa.model3.json`
instead of `live2d/asa/` while the "Đồng phục Xanh SM" outfit
(`outfit.xanhsm.v1`) is worn. Face, hair, rig, motions and physics match
v10; only the outfit differs, plus the `Talk` and `WakeUp` motion groups.
