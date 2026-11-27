#!/usr/bin/env bash
# Round E (tech 5): build the engine from a clean `git archive` of HEAD (no local files, no
# .godot cache, no untracked art), so a PCK never depends on something only this box has.
#   GODOT=/path/to/Godot_v4.7.2-stable_linux.x86_64 scripts/asahome-verify-clean.sh [REF]
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
GODOT="${GODOT:?set GODOT to the Godot 4.7.2 editor binary}"
# Round H: pinned Godot 4.7.2.stable (version + sha256)
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/asahome-godot-check.sh"
asahome_godot_check
REF="${1:-HEAD}"
# ASAHOME_SKIP_PCK=1 skips the two exports (e.g. only the Kotlin repeat run).
# Round F (tech 5): two exports from two clean trees must give the same sha (deterministic), and
# with --compare the tree's committed PCK must match it too.
COMPARE="${ASAHOME_COMPARE:-1}"
shas=()
if [ "${ASAHOME_SKIP_PCK:-0}" != "1" ]; then
for run in 1 2; do
  TMP="$(mktemp -d)"
  git -C "$ROOT" archive "$REF" asahome scripts | tar -x -C "$TMP"
  mkdir -p "$TMP/asahome-godot/src/main/assets/asahome"
  echo "clean tree $run from $REF at $TMP"
  GODOT="$GODOT" bash "$TMP/scripts/asahome-export-engine.sh" > "$TMP/export.log" 2>&1 || { tail -40 "$TMP/export.log"; exit 1; }
  grep -E "import pass|import check|defringe|ENGINE_TEST|BRIDGE_TEST" "$TMP/export.log" || true
  PCK="$TMP/asahome-godot/src/main/assets/asahome/asahome.pck"
  test -s "$PCK"
  shas+=("$(sha256sum "$PCK" | cut -d' ' -f1)")
  echo "clean export $run ok: $(stat -c %s "$PCK") bytes, sha256 ${shas[-1]}"
  if [ -n "${ASAHOME_KEEP_PCK:-}" ]; then cp "$PCK" "$ASAHOME_KEEP_PCK.run$run"; [ "$run" = "2" ] && cp "$PCK" "$ASAHOME_KEEP_PCK"; fi
  if [ -n "${ASAHOME_KEEP_TREE:-}" ]; then rm -rf "$ASAHOME_KEEP_TREE.run$run"; cp -a "$TMP" "$ASAHOME_KEEP_TREE.run$run"; fi
  rm -rf "$TMP"
done
if [ "${shas[0]}" != "${shas[1]}" ]; then echo "NOT deterministic: ${shas[0]} != ${shas[1]}"; exit 1; fi
echo "deterministic: ${shas[0]}"
TREE="$ROOT/asahome-godot/src/main/assets/asahome/asahome.pck"
if [ "$COMPARE" = "1" ] && [ -f "$TREE" ]; then
  t="$(git -C "$ROOT" show "$REF:asahome-godot/src/main/assets/asahome/asahome.pck" 2>/dev/null | sha256sum | cut -d' ' -f1)"
  if [ "$t" = "${shas[0]}" ]; then echo "committed PCK at $REF matches the clean export"; else echo "committed PCK at $REF differs ($t)"; exit 2; fi
fi
fi   # ASAHOME_SKIP_PCK
# Round G TECH 5: ASAHOME_KT_REPEAT=N reruns the Kotlin AsaHome suite N times (flake hunt; every run
# must pass). Needs JAVA_HOME; offline like the rest of the build.
REPEAT="${ASAHOME_KT_REPEAT:-0}"
if [ "$REPEAT" -gt 0 ]; then
  for i in $(seq 1 "$REPEAT"); do
    echo "kotlin AsaHome suite run $i/$REPEAT"
    (cd "$ROOT" && ./gradlew --offline -q --rerun-tasks :shared:testAndroidHostTest --tests '*asahome*' --tests '*AsaHome*') || { echo "kotlin suite FAILED on run $i/$REPEAT"; exit 3; }
  done
  echo "kotlin suite: $REPEAT/$REPEAT runs passed"
fi
