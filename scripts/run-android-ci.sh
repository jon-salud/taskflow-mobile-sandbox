#!/usr/bin/env bash
set -euo pipefail

mkdir -p logs
appium --port 4723 --log logs/appium.log > logs/appium-stdout.log 2>&1 &
APPIUM_PID=$!
trap 'kill "$APPIUM_PID" 2>/dev/null || true' EXIT

timeout 30 bash -c 'until curl -sf http://127.0.0.1:4723/status > /dev/null; do sleep 1; done'
MOBILE_PLATFORM=android npm run test:ts

adb logcat -d -s TaskFlowMobile:* > logs/logcat.log || true
node scripts/security-audit.mjs logs/logcat.log
