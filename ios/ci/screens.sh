#!/usr/bin/env bash
# Boots an iPhone (default) or iPad (DEVICE=ipad OUT=shots-ipad) simulator in landscape, installs the built app and
# takes one screenshot per line of ci/routes.txt:   name|launch arguments|seconds to wait (default 5)
set -euo pipefail
APP=$(find build/Build/Products/Debug-iphonesimulator -maxdepth 1 -name '*.app' | head -1)
BID=com.pharmjeed.barq
UDID=$(xcrun simctl list devices available -j | python3 -c '
import json, os, sys
d = json.load(sys.stdin)["devices"]
if os.environ.get("DEVICE") == "ipad":
    c = [x for k, v in d.items() if "iOS" in k for x in v if x["name"].startswith("iPad Pro 11")] or \
        [x for k, v in d.items() if "iOS" in k for x in v if x["name"].startswith("iPad")]
else:
    c = [x for k, v in d.items() if "iOS" in k for x in v
         if x["name"].startswith("iPhone") and "Pro Max" not in x["name"] and "Plus" not in x["name"]]
print(c[-1]["udid"])')
echo "simulator $UDID"
xcrun simctl boot "$UDID" || true
xcrun simctl bootstatus "$UDID" -b
xcrun simctl status_bar "$UDID" override --time "9:41" --batteryState charged --batteryLevel 100 || true
xcrun simctl install "$UDID" "$APP"
OUT=${OUT:-shots}
ROUTES=${ROUTES:-ci/routes.txt}
mkdir -p "$OUT"
shot () {
  local name=$1 wait=$2; shift 2
  xcrun simctl terminate "$UDID" "$BID" >/dev/null 2>&1 || true
  xcrun simctl launch "$UDID" "$BID" "$@" >/dev/null
  sleep "$wait"
  # the app is landscape-only; simctl captures the framebuffer in the device's portrait frame, rotate afterwards
  xcrun simctl io "$UDID" screenshot "$OUT/$name.png" >/dev/null
  echo "shot $name"
}
while IFS='|' read -r name args wait; do
  [ -z "$name" ] && continue
  case "$name" in \#*) continue;; esac
  # shellcheck disable=SC2086
  shot "$name" "${wait:-${WAIT:-5}}" $args
done < "$ROUTES"
mkdir -p "$OUT/crashes"
cp ~/Library/Logs/DiagnosticReports/*Barq* "$OUT/crashes/" 2>/dev/null || true
