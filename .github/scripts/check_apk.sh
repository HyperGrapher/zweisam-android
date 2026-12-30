#!/usr/bin/env bash
# The APK for the phone: only arm64, TinyASR and Convex inside, aligned for phones with 16 KB pages, and signed.
set -euo pipefail
tools=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
files=$(unzip -Z1 "$1" 'lib/*')
folders=$(cut -d/ -f2 <<< "$files" | sort -u)
[ "$folders" = "arm64-v8a" ] || { echo "FAILED: the APK has libraries for: $folders"; exit 1; }
for library in libzweisam_asr.so libconvexmobile.so libjnidispatch.so; do
  grep -qx "lib/arm64-v8a/$library" <<< "$files" || { echo "FAILED: $library is missing"; exit 1; }
done
"$tools/zipalign" -c -P 16 4 "$1" || { echo "FAILED: not aligned"; exit 1; }
"$tools/apksigner" verify --min-sdk-version 26 "$1" || { echo "FAILED: not signed"; exit 1; }
ls -l "$1"
