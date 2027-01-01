#!/usr/bin/env bash
# Build RootMySam debug APK with 16 KB page alignment:
#   1. gradle assembleDebug (uses keystore/debug.keystore)
#   2. zipalign -P 16  (16 KB page alignment for uncompressed native libs)
#   3. apksigner re-sign (zipalign invalidates the v2 signature)
set -euo pipefail
HERE="$(cd "$(dirname "$0")/.." && pwd)"
BT="${ANDROID_HOME:-$LOCALAPPDATA/Android/Sdk}/build-tools/36.0.0"
JBR="${JAVA_HOME:-C:/Program Files/Android/Android Studio/jbr}"
export JAVA_HOME="$JBR"

cd "$HERE"
./gradlew :app:assembleDebug --console=plain

IN="app/build/outputs/apk/debug/app-debug.apk"
ALIGNED="app/build/outputs/apk/debug/app-debug-aligned.apk"
VER="$(grep -E "^versionName=" version.properties | cut -d= -f2 | tr -d "\r")"
OUT="dist/RootMySam-${VER}-debug.apk"
mkdir -p dist

"$BT/zipalign.exe" -f -P 16 4096 "$IN" "$ALIGNED"
"$JBR/bin/java" -jar "$BT/lib/apksigner.jar" sign \
    --ks keystore/debug.keystore --ks-pass pass:rootmysam \
    --key-pass pass:rootmysam --ks-key-alias rootmysam \
    --out "$OUT" "$ALIGNED"

"$BT/zipalign.exe" -c -P 16 4096 "$OUT"
"$BT/apksigner.bat" verify --print-certs "$OUT" | head -4
echo "OK -> $OUT"
