#!/usr/bin/env bash
# Round I (tech 2): runs the engine test runner and FAILS on any failed check, any "ERROR:" line in
# its log (a double add_child, a lambda over a freed capture, ...), ObjectDB leaks at exit, or
# orphan nodes left after the run. Usage: asahome-engine-tests.sh <project dir> [runner args...]
set -uo pipefail
G=${GODOT:?set GODOT to the Godot 4.7.2 binary}
PROJECT=${1:?project dir}
shift
LOG=${ASAHOME_TEST_LOG:-$(mktemp /tmp/asahome-engine-tests.XXXX.log)}
# Review round J T5: runner args are user args; accept --suite=x without the leading "--".
args=("$@")
if [ ${#args[@]} -gt 0 ] && [[ " ${args[*]} " != *" -- "* ]]; then args=(-- "${args[@]}"); fi
# Round K TECH 9: a fresh checkout has no .godot/ import cache (no imported textures, no
# global class cache), so every script using a class_name fails to parse. Import first; if the
# import itself fails, stop with a clear message instead of hundreds of parse errors.
if [ ! -f "$PROJECT/.godot/global_script_class_cache.cfg" ] || [ ! -d "$PROJECT/.godot/imported" ] || [ "${ASAHOME_FORCE_IMPORT:-}" = "1" ]; then
  echo "engine tests: no import cache in $PROJECT/.godot (fresh checkout?): running --import first"
  if ! "$G" --headless --path "$PROJECT" --import > "$LOG.import" 2>&1 || [ ! -f "$PROJECT/.godot/global_script_class_cache.cfg" ]; then
    echo "engine tests: the --import pass failed; see $LOG.import (run: \$GODOT --headless --path $PROJECT --import)"
    exit 2
  fi
fi
# Review round J T1: ASAHOME_ENGINE_DISPLAY=xvfb runs a real renderer (opengl3) under xvfb-run.
if [ "${ASAHOME_ENGINE_DISPLAY:-}" = "xvfb" ]; then
  xvfb-run -a -s "-screen 0 1280x720x24" "$G" --rendering-driver opengl3 --path "$PROJECT" --script res://tests/test_runner.gd "${args[@]}" > "$LOG" 2>&1
else
  "$G" --headless --path "$PROJECT" --script res://tests/test_runner.gd "${args[@]}" > "$LOG" 2>&1
fi
code=$?
grep -E "^FAIL|ENGINE_TEST|ENGINE_ORPHANS" "$LOG" | tail -n 40
errs=$(grep -cE "^(ERROR|SCRIPT ERROR):" "$LOG")
leaks=$(grep -ciE "leaked at exit|ObjectDB instances leaked" "$LOG")
orph=$(sed -n 's/^ENGINE_ORPHANS \([0-9]*\)$/\1/p' "$LOG" | tail -1)
fail=0
if [ "$code" -ne 0 ]; then echo "engine tests: runner exit $code"; fail=1; fi
if ! grep -q "^ENGINE_TEST passed=" "$LOG"; then echo "engine tests: no summary (hang or crash)"; fail=1; fi
if [ "$errs" -ne 0 ]; then echo "engine tests: $errs ERROR line(s) in the log:"; grep -E "^(ERROR|SCRIPT ERROR):" "$LOG" | sort | uniq -c | head; fail=1; fi
if [ "$leaks" -ne 0 ]; then echo "engine tests: ObjectDB leaks at exit"; fail=1; fi
if [ -n "$orph" ] && [ "$orph" -ne 0 ]; then echo "engine tests: $orph orphan node(s) at exit"; fail=1; fi
echo "engine tests log: $LOG"
exit $fail
