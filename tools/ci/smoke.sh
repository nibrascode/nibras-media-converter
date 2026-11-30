#!/usr/bin/env bash
# Runs the instrumented smoke tests on the emulator and keeps the test log lines.
set -uo pipefail
adb logcat -c || true
./gradlew :app:connectedDebugAndroidTest --stacktrace
code=$?
mkdir -p app/build/reports/androidTests
adb logcat -d -s NibrasTest:* > app/build/reports/androidTests/nibras-test-logcat.txt || true
exit $code
