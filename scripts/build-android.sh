#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ANDROID_DIR="$ROOT_DIR/app/android"
DIST_DIR="$ROOT_DIR/dist"

export JAVA_HOME="${JAVA_HOME:-$(/usr/libexec/java_home -v 17 2>/dev/null || true)}"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Library/Android/sdk}"

mkdir -p "$DIST_DIR"
(cd "$ANDROID_DIR" && ./gradlew assembleDebug --no-daemon)

APK_PATH="$ANDROID_DIR/app/build/outputs/apk/debug/app-debug.apk"
if [ ! -f "$APK_PATH" ]; then
  echo "Expected APK at $APK_PATH" >&2
  exit 1
fi

OUT_APK="$DIST_DIR/TaskFlowMobile-android.apk"
cp "$APK_PATH" "$OUT_APK"
echo "Built $OUT_APK"
