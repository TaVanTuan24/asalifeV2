#!/usr/bin/env bash
# Reproducible AsaHome asset build. Big downloads / renders live in $CACHE (never committed).
#   tools/asahome-pipeline/run.sh            # full build (download -> render -> atlases -> manifest -> validate -> previews)
#   STAGE=post tools/asahome-pipeline/run.sh # skip download+render, rebuild from cached renders
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
P="$ROOT/tools/asahome-pipeline"
CACHE="${CACHE:-/workspace/asahome-cache}"
BL_VER=4.5.16
BL_DIR="$CACHE/blender-$BL_VER-linux-x64"
BLENDER="${BLENDER:-$BL_DIR/blender}"
KENNEY_ZIP="$CACHE/kenney_furniture-kit.zip"
KENNEY_SHA=e67652d0932cee41683f74711c03d3e192a2af9979ef8e6b237711f5482d46b0
JOBS="${JOBS:-3}"
mkdir -p "$CACHE"
if [[ "${STAGE:-all}" == all ]]; then
  if [[ ! -x "$BLENDER" ]]; then
    (cd "$CACHE" && curl -fsSLO "https://download.blender.org/release/Blender4.5/blender-$BL_VER-linux-x64.tar.xz" \
      && curl -fsSL "https://download.blender.org/release/Blender4.5/blender-$BL_VER.sha256" -o blender.sha256 \
      && grep "linux-x64.tar.xz" blender.sha256 | sha256sum -c - && tar xf "blender-$BL_VER-linux-x64.tar.xz")
  fi
  if [[ ! -f "$KENNEY_ZIP" ]]; then
    # Free CC0 download through the public asset page flow ("Continue without donating"); no account, no payment.
    UA="Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/130 Safari/537.36"
    curl -fsS -c "$CACHE/kj.txt" -A "$UA" https://kenney.nl/assets/furniture-kit -o /dev/null
    URL=$(curl -fsS -b "$CACHE/kj.txt" -A "$UA" -e https://kenney.nl/assets/furniture-kit \
      https://kenney.nl/download-link/6173736574732f6675726e69747572652d6b6974 | python3 -c "import json,sys;print(json.load(sys.stdin)['url'])")
    curl -fsSL -b "$CACHE/kj.txt" -A "$UA" "$URL" -o "$KENNEY_ZIP"
  fi
  echo "$KENNEY_SHA  $KENNEY_ZIP" | sha256sum -c -
  rm -rf "$CACHE/kenney_fk" && mkdir -p "$CACHE/kenney_fk" && unzip -q "$KENNEY_ZIP" -d "$CACHE/kenney_fk"
  python3 "$P/gen_catalog.py"
  python3 "$P/make_textures.py" "$CACHE/textures"
  IDS=$(python3 -c "import json;print(' '.join(i['id'] for i in json.load(open('$P/catalog.json'))['items']))")
  # shard + retry (Blender/Freestyle occasionally crashes under software GL; --skip-existing resumes)
  for attempt in 1 2 3; do
    python3 - "$JOBS" $IDS > "$CACHE/shards.txt" <<'PY'
import sys; n=int(sys.argv[1]); ids=sys.argv[2:]
for k in range(n): print(",".join(ids[k::n]))
PY
    while read -r shard; do
      [[ -z "$shard" ]] && continue
      "$BLENDER" -b --factory-startup --python "$P/render_furniture.py" -- --kenney "$CACHE/kenney_fk/Models/GLTF format" \
        --out "$CACHE/render" --textures "$CACHE/textures" --skip-existing --only "$shard" > "$CACHE/render_${attempt}_$RANDOM.log" 2>&1 &
    done < "$CACHE/shards.txt"
    wait || true
    missing=$(for i in $IDS; do [[ -f "$CACHE/render/$i.json" ]] || echo "$i"; done)
    [[ -z "$missing" ]] && break
    echo "retrying: $missing"
  done
fi
python3 "$P/build_styles.py" "$CACHE/styles"
python3 "$P/build_licenses.py"
python3 "$P/build_assets.py" --renders "$CACHE/render" --styles "$CACHE/styles" --out "$ROOT/asahome/assets" --work "$CACHE/sprites"
python3 "$P/validate_manifest.py" --renders "$CACHE/render"
mkdir -p "$ROOT/preview"
python3 "$P/contact_sheet.py" --assets "$ROOT/asahome/assets" --styles "$CACHE/styles" --out "$ROOT/preview/asahome_furniture_contact.png"
python3 "$P/asa_iso_preview.py" --art "$ROOT/art/asalife_assets_v3/master" --out "$ROOT/preview/asa"
python3 "$P/asa_contact.py" --asa "$ROOT/preview/asa" --out "$ROOT/preview/asa/asa_iso_contact.png"
python3 "$P/room_preview.py" --assets "$ROOT/asahome/assets" --styles "$CACHE/styles" --asa "$ROOT/preview/asa" --out "$ROOT/preview/asahome_room_asa_walk"
echo "AsaHome assets OK"
