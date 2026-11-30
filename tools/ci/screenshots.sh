#!/usr/bin/env bash
# Runs inside the emulator (reactivecircus/android-emulator-runner) and captures store screenshots.
set -euo pipefail
APP=com.nibrascode.mediaconverter.debug
OUT=store-screenshots
adb install -r -g app/build/outputs/apk/debug/app-debug.apk
adb install -r -g app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk

# Clean, consistent status bar.
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1000 >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4 >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command network -e mobile show -e datatype none -e level 4 >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null

adb shell am instrument -w -r -e screenshots true -e class com.nibrascode.mediaconverter.ScreenshotTest \
  "$APP.test/androidx.test.runner.AndroidJUnitRunner" | tee instrument.log
adb logcat -d -s NibrasScreens:* > screenshots-logcat.txt || true

mkdir -p "$OUT"
adb pull "/sdcard/Android/data/$APP/files/screenshots/." "$OUT/" || true
find "$OUT" -name '*.png' | wc -l
grep -q "^OK (" instrument.log
