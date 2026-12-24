#!/usr/bin/env bash
set -euo pipefail

./gradlew --no-daemon connectedDirectDebugAndroidTest
mkdir -p artifacts
adb pull /sdcard/Download/bahnsen-screenshots/. artifacts/
ls -la artifacts/*.png
echo "Screenshot capture complete."
