#!/usr/bin/env bash
# Build RootMySam APKs with 16 KB page alignment:
#   1. gradle assemble<Debug|Release> (signing key: keystore/debug.keystore)
#   2. zipalign -P 16  (16 KB zip alignment for uncompressed native libs)
#   3. apksigner re-sign (zipalign invalidates the v2 signature)
#
# Usage: bash tools/build-apk.sh [debug|release|all]   (default: all)
#
# Environment (no machine-specific defaults baked in):
#   ANDROID_HOME or ANDROID_SDK_ROOT  Android SDK root (required)
#   JAVA_HOME                         JDK for Gradle/apksigner (optional; falls back to `java` on PATH)
set -euo pipefail
HERE="$(cd "$(dirname "$0")/.." && pwd)"
cd "$HERE"

MODE="${1:-all}"
case "$MODE" in debug|release|all) ;; *) echo "usage: $0 [debug|release|all]" >&2; exit 2 ;; esac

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

VER="$(grep -E "^versionName=" version.properties | cut -d= -f2 | tr -d "\r")"
mkdir -p dist

build_variant() {
  local variant="$1" cap in out aligned
  cap="$(tr '[:lower:]' '[:upper:]' <<< "${variant:0:1}")${variant:1}"
  in="app/build/outputs/apk/$variant/app-$variant.apk"
  aligned="app/build/outputs/apk/$variant/app-$variant-aligned.apk"
  out="dist/RootMySam-${VER}-${variant}.apk"

  ./gradlew ":app:assemble${cap}" --console=plain

  "$ZIPALIGN" -f -P 16 4096 "$in" "$aligned"
  "$JAVA" -jar "$APKSIGNER_JAR" sign \
      --ks keystore/debug.keystore --ks-pass pass:rootmysam \
      --key-pass pass:rootmysam --ks-key-alias rootmysam \
      --out "$out" "$aligned"

  "$ZIPALIGN" -c -P 16 4096 "$out"
  "$JAVA" -jar "$APKSIGNER_JAR" verify --print-certs "$out" | head -4
  echo "OK -> $out"
}

if [ "$MODE" = "all" ]; then
  build_variant debug
  build_variant release
else
  build_variant "$MODE"
fi
