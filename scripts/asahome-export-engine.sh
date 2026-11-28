#!/usr/bin/env bash
# Exports asahome/engine (Godot 4.7) to the PCK the :asahome-godot module ships.
# Needs only the official Godot 4.7.2 Linux editor binary (no Android export templates):
#   GODOT=/path/to/Godot_v4.7.2-stable_linux.x86_64 scripts/asahome-export-engine.sh
set -euo pipefail
# review round N: a leftover override.cfg (the movie capture's 2400x1080 viewport) changes every
# layout test and would ship in the PCK: refuse to run with one
if [ -e "$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)/asahome/engine/override.cfg" ]; then
  echo "asahome/engine/override.cfg exists (capture leftover?): remove it first" >&2; exit 2
fi
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
GODOT="${GODOT:?set GODOT to the Godot 4.7.2 editor binary}"
# Round H: pinned Godot 4.7.2.stable (version + sha256)
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/asahome-godot-check.sh"
asahome_godot_check
PROJECT="$ROOT/asahome/engine"
OUT="$ROOT/asahome-godot/src/main/assets/asahome/asahome.pck"
# review round O tech P2 4: ONE temp user data for the whole export (the import passes, the bridge
# test, --export-pack), never the shared ~/.local/share/godot/app_userdata/AsaHome; removed on EXIT
# / INT / TERM. (The engine test scripts below make their own, as always.)
EXPORT_DATA="$(mktemp -d /tmp/asahome-export-userdata.XXXX)"
export XDG_DATA_HOME="$EXPORT_DATA"
trap 'rm -rf "$EXPORT_DATA"' EXIT
trap 'rm -rf "$EXPORT_DATA"; exit 130' INT
trap 'rm -rf "$EXPORT_DATA"; exit 143' TERM
mkdir -p "$(dirname "$OUT")"
# Round L tech P2 4: staging + the import passes live in asahome-stage-assets.sh (the engine tests
# stage the same way on a fresh tree)
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/asahome-stage-assets.sh"
asahome_stage_assets "$ROOT" "$PROJECT" || exit 1
# round M tech P1: the bridge test runs on its own user data too (never the shared user://)
BRIDGE_DATA="$EXPORT_DATA/bridge"
mkdir -p "$BRIDGE_DATA"
XDG_DATA_HOME="$BRIDGE_DATA" "$GODOT" --headless --path "$PROJECT" --script res://tests/test_bridge.gd
rm -rf "$BRIDGE_DATA"
# round I (tech 2): fails on ERROR lines, ObjectDB leaks or orphan nodes, not only on failed checks
GODOT="$GODOT" bash "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/asahome-engine-tests.sh" "$PROJECT" || exit 1
# review round N tech P1 1: the real-renderer suite (xvfb + opengl3, worker-thread loads) gates too;
# ASAHOME_SKIP_THREADED=1 only where no X server can run (it is reported, never silent)
if [ "${ASAHOME_SKIP_THREADED:-}" = "1" ]; then
  echo "export: WARNING: the real-renderer suite was skipped (ASAHOME_SKIP_THREADED=1)"
else
  GODOT="$GODOT" bash "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/asahome-engine-tests-threaded.sh" "$PROJECT" || exit 1
fi
"$GODOT" --headless --path "$PROJECT" --export-pack "Android" "$OUT"
ls -l "$OUT"
# Round F (tech 5): the sha of the export (verify-clean compares two clean exports and the tree's PCK)
sha256sum "$OUT" | tee "${OUT}.sha256"
