#!/usr/bin/env bash
# Build RootMySam debug APK with 16 KB page alignment:
#   1. gradle assembleDebug (uses keystore/debug.keystore)
#   2. zipalign -P 16  (16 KB page alignment for uncompressed native libs)
#   3. apksigner re-sign (zipalign invalidates the v2 signature)
#
# Environment (no machine-specific defaults baked in):
#   ANDROID_HOME or ANDROID_SDK_ROOT  Android SDK root (required)
#   JAVA_HOME                         JDK for Gradle/apksigner (optional; falls back to `java` on PATH)
set -euo pipefail
HERE="$(cd "$(dirname "$0")/.." && pwd)"
cd "$HERE"

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [ -z "$SDK" ]; then
  echo "ANDROID_HOME / ANDROID_SDK_ROOT is not set" >&2
  exit 1
fi
if [ ! -d "$SDK/build-tools" ]; then
  echo "No build-tools found under $SDK" >&2
  exit 1
fi
BT="$SDK/build-tools/$(ls "$SDK/build-tools" | sort -V | tail -n 1)"

if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ]; then
  JAVA="$JAVA_HOME/bin/java"
elif command -v java >/dev/null 2>&1; then
  JAVA="$(command -v java)"
else
  echo "No JDK found: set JAVA_HOME or put java on PATH" >&2
  exit 1
fi
ZIPALIGN="$BT/zipalign"
[ -x "$ZIPALIGN" ] || ZIPALIGN="$BT/zipalign.exe"
APKSIGNER_JAR="$BT/lib/apksigner.jar"

./gradlew :app:assembleDebug --console=plain

IN="app/build/outputs/apk/debug/app-debug.apk"
ALIGNED="app/build/outputs/apk/debug/app-debug-aligned.apk"
VER="$(grep -E "^versionName=" version.properties | cut -d= -f2 | tr -d "\r")"
OUT="dist/RootMySam-${VER}-debug.apk"
mkdir -p dist

"$ZIPALIGN" -f -P 16 4096 "$IN" "$ALIGNED"
"$JAVA" -jar "$APKSIGNER_JAR" sign \
    --ks keystore/debug.keystore --ks-pass pass:rootmysam \
    --key-pass pass:rootmysam --ks-key-alias rootmysam \
    --out "$OUT" "$ALIGNED"

"$ZIPALIGN" -c -P 16 4096 "$OUT"
"$JAVA" -jar "$APKSIGNER_JAR" verify --print-certs "$OUT" | head -4
echo "OK -> $OUT"
