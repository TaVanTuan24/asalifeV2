#!/usr/bin/env bash
# Round E (tech 5): build the engine from a clean `git archive` of HEAD (no local files, no
# .godot cache, no untracked art), so a PCK never depends on something only this box has.
#   GODOT=/path/to/Godot_v4.7.2-stable_linux.x86_64 scripts/asahome-verify-clean.sh [REF]
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
GODOT="${GODOT:?set GODOT to the Godot 4.7.2 editor binary}"
REF="${1:-HEAD}"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
git -C "$ROOT" archive "$REF" asahome scripts | tar -x -C "$TMP"
mkdir -p "$TMP/asahome-godot/src/main/assets/asahome"
echo "clean tree from $REF at $TMP"
GODOT="$GODOT" bash "$TMP/scripts/asahome-export-engine.sh"
PCK="$TMP/asahome-godot/src/main/assets/asahome/asahome.pck"
test -s "$PCK"
echo "clean export ok: $(stat -c %s "$PCK") bytes"
