#!/bin/bash
set -e
cd "$(dirname "$0")"
AJ=$(ls /usr/lib/android-sdk/platforms/*/android.jar | sort -V | tail -1)
rm -rf build && mkdir -p build/gen build/obj build/apk
aapt package -f -m -J build/gen -M AndroidManifest.xml -S res -I "$AJ" -F build/apk/unsigned.apk
javac --release 8 -encoding UTF-8 -nowarn -classpath "$AJ" -d build/obj $(find src build/gen -name '*.java') 2>&1 | grep -v 'warning: \[options\]' || true
dalvik-exchange --dex --output=build/apk/classes.dex build/obj
(cd build/apk && aapt add unsigned.apk classes.dex >/dev/null)
zipalign -f 4 build/apk/unsigned.apk build/apk/aligned.apk
KS="${KEYSTORE:-/sdcard/Documents/debug.keystore}"
[ -f "$KS" ] || { echo "Keystore not found: $KS (set KEYSTORE=/path/to/debug.keystore)"; exit 1; }
apksigner sign --v4-signing-enabled false --ks "$KS" --ks-pass pass:android --key-pass pass:android --out Minesweeper.apk build/apk/aligned.apk
apksigner verify Minesweeper.apk && echo "Built: $PWD/Minesweeper.apk"
DL="${DOWNLOAD_DIR:-/sdcard/Download}"
VER=$(sed -n 's/.*android:versionCode="\([0-9]*\)".*/\1/p' AndroidManifest.xml)
if [ -d "$DL" ]; then
  for old in "$DL"/Minesweeper-v*.apk "$DL"/Minesweeper.apk; do
    [ -f "$old" ] && [ "$old" != "$DL/Minesweeper-v$VER.apk" ] && rm -f "$old" && echo "Removed old: $old"
  done
  cp Minesweeper.apk "$DL/Minesweeper-v$VER.apk" && echo "Copied to: $DL/Minesweeper-v$VER.apk"
else echo "Download folder not found: $DL (set DOWNLOAD_DIR=...)"; fi
