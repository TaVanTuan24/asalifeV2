#!/usr/bin/env bash
# Compile the Asa outfit Turboism plugin and hot-install it into the managed Turboism plugins folder.
set -euo pipefail
cd "$(dirname "$0")"
TB=../turboism-0.67.4
rm -rf classes && mkdir -p classes
javac --release 17 -nowarn -cp "$TB/turboism-agent.jar" -d classes $(find src -name '*.java')
cp -r resources/META-INF classes/
jar --create --file asa-outfit.jar -C classes .
cp asa-outfit.jar "$TB/plugins/asa-outfit.jar"
# The Turboism actually running Cubism lives in the Claude app's virtualised LocalAppData.
LIVE=/c/Users/tavan/AppData/Local/Packages/Claude_pzs8sxrjxfjjc/LocalCache/Local/Turboism/plugins
[ -d "$LIVE" ] && cp asa-outfit.jar "$LIVE/asa-outfit.jar"
echo "installed $(stat -c %s asa-outfit.jar) bytes"
