#!/usr/bin/env bash
# Runs while the emulator is open. Expects two builds in apks/ and the web app's files at :8000.
set -euo pipefail
id=com.hypergrapher.zweisam

version() { adb shell dumpsys package "$id" | tr -d '\r' | sed -n 's/.*versionCode=\([0-9]*\).*/\1/p' | head -1; }

# Opens the app and looks whether it is still there after a few seconds.
opens() {
  adb shell am start -W -n "$id/.MainActivity"
  sleep 8
  if ! adb shell pidof "$id" > /dev/null; then
    echo "FAILED: $1 closes by itself"
    adb logcat -d -b crash
    exit 1
  fi
}

adb install apks/first.apk
adb shell run-as "$id" sh -c "'mkdir -p files && echo kept > files/marker'"

echo "The shrunk build, as it is on the phone but for this processor, installs over the first one and keeps its files"
adb install -r apks/shrunk.apk
[ "$(version)" = 2 ] || { echo "FAILED: the second build did not replace the first one"; exit 1; }
opens "the shrunk build"
# run-as works only in debug builds, so this looks as root.
adb root
adb wait-for-device
adb shell cat "/data/data/$id/files/marker" | grep -q kept || { echo "FAILED: the update lost files"; exit 1; }
adb uninstall "$id"

./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.webUrl=http://10.0.2.2:8000
# How fast the list with 500 messages was, for the pull request.
adb logcat -d -s zweisam-frames:I
