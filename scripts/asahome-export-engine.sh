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
"$GODOT" --headless --path "$PROJECT" --import
"$GODOT" --headless --path "$PROJECT" --script res://tests/test_bridge.gd
"$GODOT" --headless --path "$PROJECT" --export-pack "Android" "$OUT"
ls -l "$OUT"
sha256sum "$OUT"
