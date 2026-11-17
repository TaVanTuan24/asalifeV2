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
  echo "assets: $(ls "$PROJECT/assets/atlases" | wc -l) atlases from $ASSETS"
else
  echo "assets: none at $ASSETS (placeholders)"
fi
"$GODOT" --headless --path "$PROJECT" --import
"$GODOT" --headless --path "$PROJECT" --script res://tests/test_bridge.gd
"$GODOT" --headless --path "$PROJECT" --script res://tests/test_runner.gd
"$GODOT" --headless --path "$PROJECT" --export-pack "Android" "$OUT"
ls -l "$OUT"
sha256sum "$OUT"
