#!/usr/bin/env bash
set -euo pipefail

adb shell settings put global anr_show_background 0 || true
adb shell settings put secure anr_show_background 0 || true
adb shell am force-stop com.google.android.apps.nexuslauncher || true
./gradlew --no-daemon connectedDirectDebugAndroidTest
mkdir -p artifacts
adb pull /sdcard/Download/bahnsen-screenshots/. artifacts/
ls -la artifacts/*.png
echo "Screenshot capture complete."
