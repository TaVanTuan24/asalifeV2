#!/usr/bin/env bash
# Exports asahome/engine (Godot 4.7) to the PCK the :asahome-godot module ships.
# Needs only the official Godot 4.7.2 Linux editor binary (no Android export templates):
#   GODOT=/path/to/Godot_v4.7.2-stable_linux.x86_64 scripts/asahome-export-engine.sh
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
GODOT="${GODOT:?set GODOT to the Godot 4.7.2 editor binary}"
# Round H: pinned Godot 4.7.2.stable (version + sha256)
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/asahome-godot-check.sh"
asahome_godot_check
PROJECT="$ROOT/asahome/engine"
OUT="$ROOT/asahome-godot/src/main/assets/asahome/asahome.pck"
mkdir -p "$(dirname "$OUT")"
# Agent 02 assets -> res://assets (git-ignored copy). ASAHOME_ASSETS overrides the source dir
# (e.g. a checkout of agent/02-assets); without a manifest the engine renders placeholders.
ASSETS="${ASAHOME_ASSETS:-$ROOT/asahome/assets}"
rm -rf "$PROJECT/assets"
if [ -f "$ASSETS/manifest.json" ]; then
  mkdir -p "$PROJECT/assets/atlases"
  cp "$ASSETS/manifest.json" "$PROJECT/assets/"
  cp "$ASSETS"/atlases/*.webp "$PROJECT/assets/atlases/"
  # Asa iso sheets (docs/asahome/ASAHOME_ASA_SPRITE_SPEC.md) ship only once approved; absent = placeholder
  if [ -f "$ASSETS/asa/asa_sheets.json" ]; then mkdir -p "$PROJECT/assets/asa" && cp "$ASSETS"/asa/asa_sheets.json "$ASSETS"/asa/*.webp "$PROJECT/assets/asa/"; fi
  if [ -d "$ASSETS/surround" ]; then mkdir -p "$PROJECT/assets/surround" && cp "$ASSETS"/surround/*.webp "$PROJECT/assets/surround/"; fi
  # Round G: seasonal sprites (christmas: tree / ornaments / star / wall lights; tet: lanterns,
  # mai vase), approved in round G; each group has its *_items.json spec
  for grp in christmas tet; do
    if [ -d "$ASSETS/seasonal/$grp" ]; then mkdir -p "$PROJECT/assets/seasonal/$grp" && cp "$ASSETS"/seasonal/$grp/*.png "$ASSETS"/seasonal/$grp/*_items*.json "$PROJECT/assets/seasonal/$grp/"; fi
  done
  # Round H ART: the 7 per-ornament layers (xmas_items_v2.json, approved in round H), hung one per tap
  if [ -d "$ASSETS/seasonal/christmas/ornaments" ]; then
    mkdir -p "$PROJECT/assets/seasonal/christmas/ornaments" && cp "$ASSETS"/seasonal/christmas/ornaments/xmas_ornament_0*.png "$PROJECT/assets/seasonal/christmas/ornaments/"
  fi
  # Round I ART (approved): rain window v2 (frames + glass loop), tea cup v2, guest floor props, sky clouds
  if [ -d "$ASSETS/seasonal/rain_window" ]; then
    mkdir -p "$PROJECT/assets/seasonal/rain_window/overlays" && cp "$ASSETS"/seasonal/rain_window/*.png "$ASSETS"/seasonal/rain_window/*_items_v2.json "$PROJECT/assets/seasonal/rain_window/" \
      && cp "$ASSETS"/seasonal/rain_window/overlays/*.png "$PROJECT/assets/seasonal/rain_window/overlays/"
  fi
  # Review round J ART (approved): ribbon v2 (8 frames) + wand, the cat's play prop in the room;
  # ui_bars (tea / guest panel 9-slices, tea saucer, guest gauge tray) and the guest bar icons;
  # 1x / 2x now, an optional 3x drops in (UiBars picks by the real on-screen size)
  for grp in minigame/tea_cup guest_props sky_clouds guest_play ui_bars guest_icons; do
    if [ -d "$ASSETS/$grp" ]; then mkdir -p "$PROJECT/assets/$grp" && cp "$ASSETS"/$grp/*.png "$ASSETS"/$grp/*.json "$PROJECT/assets/$grp/"; fi
  done
  # Round E: guest sheets (cat, rabbit, bird), approved by the user (t285u)
  if [ -f "$ASSETS/guests/guest_sheets.json" ]; then mkdir -p "$PROJECT/assets/guests" && cp "$ASSETS"/guests/guest_sheets.json "$ASSETS"/guests/*.webp "$PROJECT/assets/guests/"; fi
  # Round E UX: defringe the painted furniture atlases a-e in the copy (edge RGB only; source untouched)
  # Round F (tech 5): the defringe deps are a hard requirement (a PCK without it looks different);
  # only an explicit ASAHOME_DEFRINGE=0 skips it.
  if [ "${ASAHOME_DEFRINGE:-1}" = "1" ]; then
    if ! python3 -c "import numpy, scipy, PIL" 2>/dev/null; then
      echo "defringe: python3 numpy + scipy + PIL are required: pip install -r scripts/asahome-defringe-requirements.txt (or set ASAHOME_DEFRINGE=0 on purpose)" >&2
      exit 1
    fi
    # Round G TECH: the pinned versions (scripts/asahome-defringe-requirements.txt) or a loud stop.
    if [ "${ASAHOME_DEFRINGE_ANY_VERSION:-0}" != "1" ]; then
      python3 "$ROOT/scripts/asahome-defringe.py" --check-versions "$ROOT/scripts/asahome-defringe-requirements.txt" || exit 1
    fi
    for f in "$PROJECT"/assets/atlases/asahome_furniture_painted_[a-e].webp; do python3 "$ROOT/scripts/asahome-defringe.py" "$f"; done
    echo "defringe: painted a-e"
    # Review round J U4: the rain window v2 frames (window_*_rain_v2_f*.png) had a light alpha fringe
    for f in "$PROJECT"/assets/seasonal/rain_window/window_*_rain_v2_f*.png; do [ -f "$f" ] && python3 "$ROOT/scripts/asahome-defringe.py" "$f"; done
    # ... and the hard 0/255 rain-on-glass overlays get a one-pixel alpha ramp on their pane edges
    # (no stair steps at the room's ~2x zoom; interior pixels unchanged)
    for f in "$PROJECT"/assets/seasonal/rain_window/overlays/*_rain_glass_v2_*.png; do [ -f "$f" ] && python3 "$ROOT/scripts/asahome-defringe.py" "$f" --soften-alpha; done
    echo "defringe: rain window v2"
  else
    echo "defringe: skipped (ASAHOME_DEFRINGE=0)"
  fi
  echo "assets: $(ls "$PROJECT/assets/atlases" | wc -l) atlases from $ASSETS"
else
  echo "assets: none at $ASSETS (placeholders)"
fi
# Round E (tech 5): one --import pass can stop early on a cold cache. Re-run until .godot/imported
# stops growing, then check every webp / ogg has its imported file.
# Round F (tech 5): a pass that crashes (non-zero exit, e.g. a headless segfault on a cold cache)
# is retried instead of ending the script; the count must be stable after a clean pass.
prev=-1
ok_passes=0
for pass in 1 2 3 4 5 6 7 8; do
  rc=0
  "$GODOT" --headless --path "$PROJECT" --import || rc=$?
  n=$(find "$PROJECT/.godot/imported" -type f 2>/dev/null | wc -l)
  if [ "$rc" -ne 0 ]; then echo "import pass $pass crashed (rc=$rc), $n files so far: retrying"; continue; fi
  ok_passes=$((ok_passes+1))
  echo "import pass $pass: $n files"
  [ "$n" -eq "$prev" ] && break
  prev=$n
done
if [ "$ok_passes" -lt 2 ]; then echo "import: no stable clean pass"; exit 1; fi
missing=0
while IFS= read -r f; do
  rel="${f#$PROJECT/}"
  imp="$f.import"
  if [ ! -f "$imp" ]; then echo "not imported (no .import): $rel"; missing=$((missing+1)); continue; fi
  dest=$(sed -n 's/^path[^=]*="res:\/\/\(.*\)"$/\1/p' "$imp" | head -1)
  if [ -n "$dest" ] && [ ! -f "$PROJECT/$dest" ]; then echo "not imported: $rel -> $dest"; missing=$((missing+1)); fi
done < <(find "$PROJECT" \( -name '*.webp' -o -name '*.ogg' -o -name '*.png' \) -not -path '*/.godot/*' -not -path '*/android/*')
if [ "$missing" -ne 0 ]; then echo "import check failed: $missing missing"; exit 1; fi
echo "import check: every webp, ogg and png imported"
"$GODOT" --headless --path "$PROJECT" --script res://tests/test_bridge.gd
# round I (tech 2): fails on ERROR lines, ObjectDB leaks or orphan nodes, not only on failed checks
GODOT="$GODOT" bash "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/asahome-engine-tests.sh" "$PROJECT" || exit 1
"$GODOT" --headless --path "$PROJECT" --export-pack "Android" "$OUT"
ls -l "$OUT"
# Round F (tech 5): the sha of the export (verify-clean compares two clean exports and the tree's PCK)
sha256sum "$OUT" | tee "${OUT}.sha256"
