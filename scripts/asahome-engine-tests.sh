#!/usr/bin/env bash
# Round I (tech 2): runs the engine test runner and FAILS on any failed check, any "ERROR:" line in
# its log (a double add_child, a lambda over a freed capture, ...), ObjectDB leaks at exit, or
# orphan nodes left after the run. Usage: asahome-engine-tests.sh <project dir> [runner args...]
set -uo pipefail
# review round P tech P2: the guard checks the project it is GIVEN (a tree copy too), not this tree
if [ -e "${1:-.}/override.cfg" ]; then
  echo "${1:-.}/override.cfg exists (capture leftover?): remove it first" >&2; exit 2
fi
# review round N: a leftover override.cfg (the movie capture's 2400x1080 viewport) changes every
# layout test and would ship in the PCK: refuse to run with one
G=${GODOT:?set GODOT to the Godot 4.7.2 binary}
PROJECT=${1:?project dir}
shift
# Round M tech P3 2: the same 4.7.2 sha pin as the export
GODOT="$G"; . "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/asahome-godot-check.sh"; asahome_godot_check || exit 2
# Round M tech P1: each run gets its own user data (user:// = $XDG_DATA_HOME/godot/app_userdata/AsaHome),
# so no run reads or writes the shared ~/.local/share/.../asahome_vc22.cfg (or album, photos) of
# another; it starts empty, which also proves the suite passes with no cfg present.
# ASAHOME_ENGINE_USERDATA=<dir> keeps a chosen folder instead (e.g. to inspect it after a run).
# Review round N tech P3 1: one run dir holds the user data AND the logs; the user data goes on
# EXIT and on INT / TERM (a Ctrl-C no longer leaves temp user-data dirs behind), the logs stay.
# review round Q tech P2: prune by age (and a dead lock), never another worker's live run dir
# (the old "keep newest 10 of every /tmp/asahome-engine-run.*" could rm a still-running copy).
now=$(date +%s)
stale=()
for d in /tmp/asahome-engine-run.*; do
  [ -d "$d" ] || continue
  if [ -f "$d/.lock" ]; then
    pid=$(tr -d '[:space:]' < "$d/.lock" 2>/dev/null || true)
    if [ -n "$pid" ] && kill -0 "$pid" 2>/dev/null; then
      continue
    fi
  fi
  mtime=$(stat -c %Y "$d" 2>/dev/null || echo "$now")
  # skip anything younger than an hour (a live run that has not written a lock yet)
  if [ $((now - mtime)) -lt 3600 ]; then
    continue
  fi
  stale+=("$d")
done
if [ ${#stale[@]} -gt 0 ]; then
  keep=${ASAHOME_KEEP_RUNS:-10}
  mapfile -t sorted < <(ls -1dt "${stale[@]}" 2>/dev/null)
  if [ ${#sorted[@]} -gt "$keep" ]; then
    for d in "${sorted[@]:$keep}"; do
      rm -rf -- "$d"
    done
  fi
fi
RUN_DIR="$(mktemp -d /tmp/asahome-engine-run.XXXX)"
echo $$ > "$RUN_DIR/.lock"
if [ -n "${ASAHOME_ENGINE_USERDATA:-}" ]; then
  export XDG_DATA_HOME="$ASAHOME_ENGINE_USERDATA"
else
  export XDG_DATA_HOME="$RUN_DIR/userdata"
  mkdir -p "$XDG_DATA_HOME"
  # review round O tech P3 4: the run dir goes too when nothing is left in it (the log was elsewhere)
  trap 'rm -f "$RUN_DIR/.lock"; rm -rf "$RUN_DIR/userdata"; rmdir "$RUN_DIR" 2>/dev/null || true' EXIT
  trap 'rm -f "$RUN_DIR/.lock"; rm -rf "$RUN_DIR/userdata"; rmdir "$RUN_DIR" 2>/dev/null || true; exit 130' INT
  trap 'rm -f "$RUN_DIR/.lock"; rm -rf "$RUN_DIR/userdata"; rmdir "$RUN_DIR" 2>/dev/null || true; exit 143' TERM
fi
# review round O tech P3 2: an empty --suite= or a bare --suite is an error (never "run everything")
for a in "$@"; do
  case "$a" in
    --suite|suite) echo "engine tests: '--suite' needs '=<names>' (e.g. --suite=r14,r15)" >&2; exit 2 ;;
    --suite=|--suite=,*|suite=) echo "engine tests: empty --suite= (name at least one suite)" >&2; exit 2 ;;
  esac
done
USER_CFG="$XDG_DATA_HOME/godot/app_userdata/AsaHome/asahome_vc22.cfg"
if [ -f "$USER_CFG" ]; then echo "engine tests: note: $USER_CFG exists before the run (ASAHOME_ENGINE_USERDATA reused)"; fi
# Round M tech P2 3: a hung run fails (exit 124) instead of blocking CI
TIMEOUT_S=${ASAHOME_ENGINE_TIMEOUT:-1800}
LOG=${ASAHOME_TEST_LOG:-$RUN_DIR/engine-tests.log}
# Review round J T5: runner args are user args; accept --suite=x without the leading "--".
args=("$@")
if [ ${#args[@]} -gt 0 ] && [[ " ${args[*]} " != *" -- "* ]]; then args=(-- "${args[@]}"); fi
# Round K TECH 9 + round L tech P2 4: a fresh checkout has no res://assets copy (git-ignored) and no
# .godot import cache, so the art-dependent checks failed (1984 passed / 205 failed on a clean
# archive). Stage the assets and import EXACTLY as asahome-export-engine.sh does (the shared
# asahome-stage-assets.sh); if that fails, stop early with a clear message.
ROOT_DIR="$(cd "$PROJECT/../.." && pwd)"
STAGE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/asahome-stage-assets.sh"
need_stage=0
if [ -f "$ROOT_DIR/asahome/assets/manifest.json" ] && [ ! -f "$PROJECT/assets/manifest.json" ]; then need_stage=1; fi
if [ ! -f "$PROJECT/.godot/global_script_class_cache.cfg" ] || [ ! -d "$PROJECT/.godot/imported" ]; then need_stage=1; fi
if [ "${ASAHOME_FORCE_IMPORT:-}" = "1" ]; then need_stage=1; fi
if [ "$need_stage" = "1" ]; then
  echo "engine tests: no staged assets / import cache in $PROJECT (fresh checkout?): staging like the export"
  # shellcheck source=asahome-stage-assets.sh
  . "$STAGE"
  if ! GODOT="$G" asahome_stage_assets "$ROOT_DIR" "$PROJECT" > "$LOG.stage" 2>&1 || [ ! -f "$PROJECT/.godot/global_script_class_cache.cfg" ]; then
    tail -20 "$LOG.stage"
    echo "engine tests: staging / import failed; see $LOG.stage (run: GODOT=\$GODOT bash -c '. $STAGE; asahome_stage_assets $ROOT_DIR $PROJECT')"
    exit 2
  fi
  grep -E "import pass|import check|assets:" "$LOG.stage" | tail -4
fi
# Review round N tech P1 1: the guest RNG is seeded (room_guests / room_visitor read ASAHOME_SEED)
export ASAHOME_SEED=${ASAHOME_SEED:-1313}
# Review round J T1: ASAHOME_ENGINE_DISPLAY=xvfb runs a real renderer (opengl3) under xvfb-run.
if [ "${ASAHOME_ENGINE_DISPLAY:-}" = "xvfb" ]; then
  timeout --kill-after=30 "$TIMEOUT_S" xvfb-run -a -s "-screen 0 1280x720x24" "$G" --rendering-driver opengl3 --path "$PROJECT" --script res://tests/test_runner.gd "${args[@]}" > "$LOG" 2>&1
else
  timeout --kill-after=30 "$TIMEOUT_S" "$G" --headless --path "$PROJECT" --script res://tests/test_runner.gd "${args[@]}" > "$LOG" 2>&1
fi
code=$?
grep -E "^FAIL|ENGINE_TEST|ENGINE_ORPHANS" "$LOG" | tail -n 40
errs=$(grep -cE "^(ERROR|SCRIPT ERROR):" "$LOG")
leaks=$(grep -ciE "leaked at exit|ObjectDB instances leaked" "$LOG")
orph=$(sed -n 's/^ENGINE_ORPHANS \([0-9]*\)$/\1/p' "$LOG" | tail -1)
fail=0
if [ "$code" -eq 124 ] || [ "$code" -eq 137 ]; then echo "engine tests: TIMEOUT after ${TIMEOUT_S}s (exit $code)"; fail=1
elif [ "$code" -ne 0 ]; then echo "engine tests: runner exit $code"; fail=1; fi
if [ -f "$USER_CFG" ] && [ -z "${ASAHOME_ENGINE_USERDATA:-}" ]; then echo "engine tests: a suite wrote the shared hints file $USER_CFG (use RoomHud.flags_path)"; fail=1; fi
if ! grep -q "^ENGINE_TEST passed=" "$LOG"; then echo "engine tests: no summary (hang or crash)"; fail=1; fi
if [ "$errs" -ne 0 ]; then echo "engine tests: $errs ERROR line(s) in the log:"; grep -E "^(ERROR|SCRIPT ERROR):" "$LOG" | sort | uniq -c | head; fail=1; fi
if [ "$leaks" -ne 0 ]; then echo "engine tests: ObjectDB leaks at exit"; fail=1; fi
if [ -n "$orph" ] && [ "$orph" -ne 0 ]; then echo "engine tests: $orph orphan node(s) at exit"; fail=1; fi
echo "engine tests log: $LOG"
exit $fail
