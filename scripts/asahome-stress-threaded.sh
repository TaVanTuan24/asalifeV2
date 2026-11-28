#!/usr/bin/env bash
# Review round P tech P1 2: the real-renderer gate N times (default 5) under B busy loops (default 12)
# with ASAHOME_TEXLOADER_TRACE=1. A run passes only when the gate exits 0 AND its log has 0 "ERROR"
# lines (the "uninitialized RID" errors made the gate exit 1 while the suite said 1068/0).
# Usage: GODOT=<godot> asahome-stress-threaded.sh <project dir> <out dir> [runs] [busy loops]
set -uo pipefail
PROJECT=${1:?project dir}
OUT=${2:?out dir}
RUNS=${3:-5}
BUSY=${4:-12}
mkdir -p "$OUT"
: > "$OUT/summary.txt"
pids=()
for i in $(seq "$BUSY"); do ( while :; do :; done ) & pids+=($!); done
trap 'kill "${pids[@]}" 2>/dev/null' EXIT
ok=0
for r in $(seq "$RUNS"); do
  s=$(date +%s)
  ASAHOME_TEXLOADER_TRACE=1 ASAHOME_TEST_LOG="$OUT/thr_$r.log" bash "$(dirname "$0")/asahome-engine-tests-threaded.sh" "$PROJECT" ${ASAHOME_STRESS_SUITES:+"$ASAHOME_STRESS_SUITES"} > "$OUT/thr_$r.out" 2>&1
  rc=$?
  errs=$(grep -c "ERROR" "$OUT/thr_$r.log" 2>/dev/null || true)
  rid=$(grep -c "uninitialized RID" "$OUT/thr_$r.log" 2>/dev/null || true)
  pass=$(grep -h 'ENGINE_TEST passed' "$OUT/thr_$r.log" 2>/dev/null | tail -1)
  dup=$(grep -h 'ENGINE_TEXLOADER' "$OUT/thr_$r.out" "$OUT/thr_$r.log" 2>/dev/null | tail -1)
  verdict=FAIL
  if [ "$rc" -eq 0 ] && [ "${errs:-0}" -eq 0 ]; then verdict=PASS; ok=$((ok + 1)); fi
  echo "RUN $r $verdict exit=$rc error_lines=${errs:-0} rid=${rid:-0} secs=$(( $(date +%s) - s )) $pass $dup" | tee -a "$OUT/summary.txt"
done
echo "STRESS $ok/$RUNS passed (exit 0 and 0 ERROR lines) under $BUSY busy loops" | tee -a "$OUT/summary.txt"
[ "$ok" -eq "$RUNS" ]
