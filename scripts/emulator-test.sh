#!/usr/bin/env bash
set -euo pipefail

mkdir -p artifacts

./gradlew --no-daemon connectedDirectDebugAndroidTest

PACKAGE="com.bahnseninstitute.android.debug"
SCREEN_DIR="/storage/emulated/0/Android/data/${PACKAGE}/files/screenshots"
TMP_DIR="/data/local/tmp/bahnsen-screens"

adb shell mkdir -p "$TMP_DIR" || true
adb pull "$SCREEN_DIR" artifacts/app-screenshots 2>/dev/null || true
adb pull "$TMP_DIR" artifacts/tmp-screenshots 2>/dev/null || true

# Real-device capture of the launched app (catalog may still be loading).
adb shell am start -n "${PACKAGE}/com.bahnseninstitute.android.MainActivity" || true
sleep 4
adb exec-out screencap -p > artifacts/05-launched-app.png || true

find artifacts -type f -name '*.png' | sort
echo "Screenshot capture complete."
