#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
IOS_DIR="$ROOT_DIR/app/ios"
DERIVED_DIR="$IOS_DIR/build"
DIST_DIR="$ROOT_DIR/dist"

mkdir -p "$DIST_DIR"
rm -rf "$DERIVED_DIR"

xcodebuild \
  -project "$IOS_DIR/TaskFlowMobile.xcodeproj" \
  -scheme TaskFlowMobile \
  -configuration Release \
  -sdk iphonesimulator \
  -derivedDataPath "$DERIVED_DIR" \
  ARCHS="arm64 x86_64" \
  ONLY_ACTIVE_ARCH=NO \
  CODE_SIGNING_ALLOWED=NO \
  build

APP_PATH="$DERIVED_DIR/Build/Products/Release-iphonesimulator/TaskFlowMobile.app"
if [ ! -d "$APP_PATH" ]; then
  echo "Expected built app at $APP_PATH" >&2
  exit 1
fi

OUT_ZIP="$DIST_DIR/TaskFlowMobile-ios-simulator.app.zip"
rm -f "$OUT_ZIP"
ditto -c -k --sequesterRsrc --keepParent "$APP_PATH" "$OUT_ZIP"
echo "Built $OUT_ZIP"
