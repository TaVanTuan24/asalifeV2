#!/usr/bin/env bash
# Exports asahome/engine (Godot 4.7) to the PCK the :asahome-godot module ships.
# Needs only the official Godot 4.7.2 Linux editor binary (no Android export templates):
#   GODOT=/path/to/Godot_v4.7.2-stable_linux.x86_64 scripts/asahome-export-engine.sh
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
GODOT="${GODOT:?set GODOT to the Godot 4.7.2 editor binary}"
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
  # Round E: guest sheets (cat, rabbit, bird), approved by the user (t285u)
  if [ -f "$ASSETS/guests/guest_sheets.json" ]; then mkdir -p "$PROJECT/assets/guests" && cp "$ASSETS"/guests/guest_sheets.json "$ASSETS"/guests/*.webp "$PROJECT/assets/guests/"; fi
  # Round E UX: defringe the painted furniture atlases a-e in the copy (edge RGB only; source untouched)
  if [ "${ASAHOME_DEFRINGE:-1}" = "1" ] && python3 -c "import numpy, scipy, PIL" 2>/dev/null; then
    for f in "$PROJECT"/assets/atlases/asahome_furniture_painted_[a-e].webp; do python3 "$ROOT/scripts/asahome-defringe.py" "$f"; done
    echo "defringe: painted a-e"
  else
    echo "defringe: skipped (ASAHOME_DEFRINGE=0 or python3 numpy/scipy/PIL missing)"
  fi
  echo "assets: $(ls "$PROJECT/assets/atlases" | wc -l) atlases from $ASSETS"
else
  echo "assets: none at $ASSETS (placeholders)"
fi
# Round E (tech 5): one --import pass can stop early on a cold cache. Re-run until .godot/imported
# stops growing, then check every webp / ogg has its imported file.
prev=-1
for pass in 1 2 3 4 5 6; do
  "$GODOT" --headless --path "$PROJECT" --import
  n=$(find "$PROJECT/.godot/imported" -type f 2>/dev/null | wc -l)
  echo "import pass $pass: $n files"
  [ "$n" -eq "$prev" ] && break
  prev=$n
done
missing=0
while IFS= read -r f; do
  rel="${f#$PROJECT/}"
  imp="$f.import"
  if [ ! -f "$imp" ]; then echo "not imported (no .import): $rel"; missing=$((missing+1)); continue; fi
  dest=$(sed -n 's/^path[^=]*="res:\/\/\(.*\)"$/\1/p' "$imp" | head -1)
  if [ -n "$dest" ] && [ ! -f "$PROJECT/$dest" ]; then echo "not imported: $rel -> $dest"; missing=$((missing+1)); fi
done < <(find "$PROJECT" \( -name '*.webp' -o -name '*.ogg' \) -not -path '*/.godot/*')
if [ "$missing" -ne 0 ]; then echo "import check failed: $missing missing"; exit 1; fi
echo "import check: every webp and ogg imported"
"$GODOT" --headless --path "$PROJECT" --script res://tests/test_bridge.gd
"$GODOT" --headless --path "$PROJECT" --script res://tests/test_runner.gd
"$GODOT" --headless --path "$PROJECT" --export-pack "Android" "$OUT"
ls -l "$OUT"
sha256sum "$OUT"
