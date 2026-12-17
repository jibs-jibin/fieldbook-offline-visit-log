#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")"
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n dev.fieldbook/.MainActivity
