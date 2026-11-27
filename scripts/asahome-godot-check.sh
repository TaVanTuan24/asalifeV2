#!/usr/bin/env bash
# Round H: every AsaHome script runs on the one pinned Godot (sourced; needs $GODOT).
# The official 4.7.2-stable Linux x86_64 editor: version 4.7.2.stable.official.ed1daf0bf.
# ASAHOME_GODOT_SHA256 overrides the pin (another platform's binary); ASAHOME_GODOT_ANY=1 skips it.
ASAHOME_GODOT_PIN_SHA256="8d106cbe6144c2dc7e881d61d2429c1a8a76e6b22ef48bd5e48dcf934953f71e"
asahome_godot_check() {
  [ "${ASAHOME_GODOT_ANY:-0}" = "1" ] && return 0
  local v
  v="$("$GODOT" --headless --version 2>/dev/null | tail -1)"
  case "$v" in
    4.7.2.stable*) ;;
    *) echo "Godot must be 4.7.2.stable (got '$v' from $GODOT)"; return 1 ;;
  esac
  local want="${ASAHOME_GODOT_SHA256:-$ASAHOME_GODOT_PIN_SHA256}"
  local got
  got="$(sha256sum "$GODOT" | cut -d' ' -f1)"
  if [ "$got" != "$want" ]; then echo "Godot binary sha256 $got != pinned $want ($GODOT)"; return 1; fi
  echo "godot: $v, sha256 pinned ok"
}
