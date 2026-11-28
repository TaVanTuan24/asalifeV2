#!/usr/bin/env bash
# Review round J T1: the r7-r9 suites with REAL worker-thread texture loads. The headless dummy
# renderer's texture owner is not thread-safe (TexLoader loads on the main thread there), so this runs a
# real renderer (opengl3, software GL via Mesa llvmpipe) under xvfb-run, with
# ASAHOME_TEXLOADER_FORCE_THREAD=1. Same fail-on-ERROR / leak / orphan rules as asahome-engine-tests.sh.
# Usage: GODOT=<godot 4.7.2> asahome-engine-tests-threaded.sh <project dir> [suites, default r7-r14]
set -uo pipefail
# review round P tech P2: the guard checks the project it is GIVEN (a tree copy too), not this tree
if [ -e "${1:-.}/override.cfg" ]; then
  echo "${1:-.}/override.cfg exists (capture leftover?): remove it first" >&2; exit 2
fi
# review round N: a leftover override.cfg (the movie capture's 2400x1080 viewport) changes every
# layout test and would ship in the PCK: refuse to run with one
PROJECT=${1:?project dir}
SUITES=${2:-r7,r8,r9,r10,r11,r12,r13,r14,r15,r16,r17}   # round N tech P1 1 / round O / P / R: the gate runs r7-r17 threaded
command -v xvfb-run >/dev/null || { echo "xvfb-run not installed (apt install xvfb)"; exit 2; }
export ASAHOME_TEXLOADER_FORCE_THREAD=1 ASAHOME_ENGINE_DISPLAY=xvfb
exec bash "$(dirname "$0")/asahome-engine-tests.sh" "$PROJECT" --suite="$SUITES"
