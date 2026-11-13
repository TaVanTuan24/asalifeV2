#!/usr/bin/env bash
# Compile the Asa v10 Turboism plugin and hot-install it into the managed Turboism plugins folder.
set -euo pipefail
cd "$(dirname "$0")"
TB=../turboism-0.67.4
rm -rf classes && mkdir -p classes
javac --release 17 -nowarn -cp "$TB/turboism-agent.jar" -d classes $(find src -name '*.java')
cp -r resources/META-INF classes/
jar --create --file asa-v10.jar -C classes .
cp asa-v10.jar "$TB/plugins/asa-v10.jar"
# The Turboism actually running Cubism lives in the Claude app's virtualised LocalAppData.
LIVE=/c/Users/tavan/AppData/Local/Packages/Claude_pzs8sxrjxfjjc/LocalCache/Local/Turboism/plugins
[ -d "$LIVE" ] && cp asa-v10.jar "$LIVE/asa-v10.jar"
echo "installed $(stat -c %s asa-v10.jar) bytes"
