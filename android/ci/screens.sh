#!/usr/bin/env bash
# Screenshots of the app on the running emulator (landscape), from the CI screenshot build (-PbarqCiRoutes=true).
# usage: android/ci/screens.sh <device-name> <apk> <out-dir>
# Every android/ci/routes.txt line is  name|barq://open?route=...&demo=1[|seconds-to-settle-after-ready]
#
# Every adb command has a timeout, a slow or failed shot never blocks the next ones, and the whole run has a time
# budget (the remaining shots are skipped and listed). Each step is printed with its time, and the diagnostics of
# every shot (logcat, top; window / activity / ANR dumps when the app was not ready) are kept in <out-dir>/diag.
set -u                                   # no pipefail: grep -q may close the pipe early
DEV="$1"; APK="$2"; OUT="$3"
PKG=com.pharmjeed.barq
ROUTES=android/ci/routes.txt
BUDGET=${SHOTS_BUDGET_SECONDS:-1200}     # all shots together (20 minutes)
READY_MAX=${READY_MAX_SECONDS:-45}       # longest wait for the app's «BarqCI ready» log line
mkdir -p "$OUT/diag"; : >"$OUT/crashes.txt"

log() { echo "[$(date -u +%H:%M:%S) +${SECONDS}s] $*"; }
A() { local t=$1; shift; timeout -k 5 "$t" adb "$@" </dev/null; }   # adb with a timeout
S() { local t=$1; shift; A "$t" shell "$@"; }                       # adb shell with a timeout

app_pid() { S 5 pidof "$PKG" 2>/dev/null | tr -cd '0-9 ' | awk '{print $1}'; }

A 180 wait-for-device || { log "emulator not available"; exit 1; }
# root only to pull /data/anr when the app hangs; harmless when refused
if A 30 root >/dev/null 2>&1; then sleep 3; A 60 wait-for-device || true; fi
log "installing $APK"
A 300 install -r "$APK" || { sleep 5; A 300 install -r "$APK"; } || { log "install failed"; exit 1; }
S 10 settings put secure immersive_mode_confirmations confirmed   # no «Viewing full screen» bubble
# The emulator launcher sometimes hangs on a cold boot and its «isn't responding» dialog covers every shot:
# hide ANR dialogs, disable the stock launchers (the app is opened by deep link, no home screen needed), close dialogs.
S 10 settings put global hide_error_dialogs 1
S 10 settings put secure anr_show_background 0
for L in com.google.android.apps.nexuslauncher com.android.launcher3; do S 20 pm disable-user --user 0 "$L" >/dev/null 2>&1 || true; done
S 10 am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null 2>&1 || true
S 10 svc power stayon true
S 10 settings put system screen_off_timeout 2147483647
S 10 input keyevent KEYCODE_WAKEUP
S 10 wm dismiss-keyguard
S 10 settings put system accelerometer_rotation 0
read -r W H < <(S 10 wm size | sed -n 's/^Physical size: \([0-9]*\)x\([0-9]*\).*/\1 \2/p')
if [ "${W:-0}" -gt "${H:-0}" ]; then ROT=0; else ROT=1; fi      # a tablet is landscape by nature
S 10 settings put system user_rotation "$ROT"
log "display ${W:-?}x${H:-?}, user_rotation $ROT"

ok=0; failed=0; skipped=0
while IFS='|' read -r name uri settle <&3 || [ -n "${name:-}" ]; do
  [ -z "${name:-}" ] && continue
  case "$name" in \#*) continue;; esac
  uri=${uri%$'\r'}; settle=${settle:-1}; settle=${settle%$'\r'}
  if [ "$SECONDS" -ge "$BUDGET" ]; then
    log "skip $name (time budget used)"; echo "$name" >>"$OUT/skipped.txt"; skipped=$((skipped+1)); continue
  fi
  D="$OUT/diag/$name"; mkdir -p "$D"; t0=$SECONDS
  log "start $name"
  S 20 am force-stop "$PKG"          || log "  force-stop timed out"
  S 45 pm clear "$PKG" >/dev/null    || log "  pm clear timed out"
  A 10 logcat -c                     || true
  ready=no
  for try in 1 2; do
    # no -W: it waits without limit for the activity to report being drawn
    S 20 am start -a android.intent.action.VIEW -d "'$uri'" -n "$PKG/.MainActivity" >"$D/am-start.txt" 2>&1       || log "  am start timed out"
    end=$((SECONDS + READY_MAX))
    while [ "$SECONDS" -lt "$end" ]; do
      pid=$(app_pid)
      if [ -n "$pid" ] && A 5 logcat -d --pid="$pid" -s BarqCI:I 2>/dev/null | grep -q 'ready'; then ready=yes; break; fi
      sleep 1
    done
    [ "$ready" = yes ] && break
    # a slow emulator sometimes never draws the first window: start the app once more
    [ "$try" = 1 ] && { log "  not ready, starting again"; S 20 am force-stop "$PKG" || true; A 10 logcat -c || true; }
  done
  # the system's own starting window («Splash Screen <package>») can outlive the first frame: wait until it is gone
  for _ in 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15; do
    S 10 dumpsys window windows 2>/dev/null | grep -q "Splash Screen $PKG" || break
    sleep 1
  done
  log "  ready=$ready after $((SECONDS - t0))s"
  sleep "${settle:-1}"
  f="$OUT/$DEV-$name.png"
  S 10 am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null 2>&1 || true
  if A 40 exec-out screencap -p >"$f.part" && [ -s "$f.part" ]; then
    mv "$f.part" "$f"; ok=$((ok+1)); shot=yes
  else
    rm -f "$f.part"; failed=$((failed+1)); shot=no; log "  screenshot failed"
  fi
  A 20 logcat -d -v threadtime >"$D/logcat.txt" 2>&1
  # the crash buffer is cleared before every shot (logcat -c): collect it per shot into one summary file
  A 10 logcat -d -b crash >"$D/crash.txt" 2>&1
  if grep -q 'FATAL\|AndroidRuntime' "$D/crash.txt" 2>/dev/null; then
    { echo "===== $name"; cat "$D/crash.txt"; } >>"$OUT/crashes.txt"
  fi
  S 15 top -b -n 1 -m 15 >"$D/top.txt" 2>&1
  if [ "$ready" != yes ] || [ "$shot" != yes ]; then
    S 15 dumpsys activity lastanr >"$D/lastanr.txt" 2>&1
    S 15 dumpsys window windows >"$D/window.txt" 2>&1
    S 15 dumpsys activity activities >"$D/activities.txt" 2>&1
    S 15 "kill -3 \$(pidof $PKG)" >/dev/null 2>&1; sleep 2         # thread dump of a stuck app (needs root)
    S 30 dumpsys activity lastanr-traces >"$D/anr-traces.txt" 2>&1
    A 60 pull /data/anr "$D/anr" >/dev/null 2>&1 || S 10 ls -l /data/anr >"$D/anr-ls.txt" 2>&1
  fi
  log "end $name after $((SECONDS - t0))s"
done 3<"$ROUTES"

ls -la "$OUT"
log "result: ok=$ok failed=$failed skipped=$skipped"
[ "$failed" -eq 0 ] && [ "$skipped" -eq 0 ]
