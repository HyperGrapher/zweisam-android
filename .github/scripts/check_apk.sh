#!/usr/bin/env bash
# The APK for the phone: only arm64, TinyASR inside, aligned for phones with 16 KB pages, and signed.
set -euo pipefail
tools=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
folders=$(unzip -Z1 "$1" 'lib/*' | cut -d/ -f2 | sort -u)
[ "$folders" = "arm64-v8a" ] || { echo "FAILED: the APK has libraries for: $folders"; exit 1; }
unzip -Z1 "$1" | grep -qx lib/arm64-v8a/libzweisam_asr.so || { echo "FAILED: TinyASR is missing"; exit 1; }
"$tools/zipalign" -c -P 16 4 "$1" || { echo "FAILED: not aligned"; exit 1; }
"$tools/apksigner" verify --min-sdk-version 26 "$1" || { echo "FAILED: not signed"; exit 1; }
ls -l "$1"
