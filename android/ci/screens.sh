#!/usr/bin/env bash
# Screenshots of the app on the running emulator (landscape).
# usage: android/ci/screens.sh <device-name> <apk> <out-dir>
# Every android/ci/routes.txt line is  name|barq://open?route=...&demo=1[|seconds-to-wait]
set -u
DEV="$1"; APK="$2"; OUT="$3"
PKG=com.pharmjeed.barq
mkdir -p "$OUT"
adb install -r "$APK" </dev/null
adb shell settings put system accelerometer_rotation 0 </dev/null
adb shell settings put system user_rotation 1 </dev/null

while IFS='|' read -r name uri wait <&3; do
  [ -z "${name:-}" ] && continue
  case "$name" in \#*) continue;; esac
  adb shell am force-stop "$PKG" </dev/null
  adb shell pm clear "$PKG" </dev/null >/dev/null
  adb shell am start -W -a android.intent.action.VIEW -d "'$uri'" "$PKG/.MainActivity" </dev/null >/dev/null
  sleep "${wait:-5}"
  adb exec-out screencap -p </dev/null > "$OUT/$DEV-$name.png"
  echo "shot $name"
done 3< android/ci/routes.txt

adb logcat -d -s AndroidRuntime:E </dev/null > "$OUT/crashes.txt" || true
ls -la "$OUT"
