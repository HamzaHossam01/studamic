#!/usr/bin/env bash
# Runs on the booted emulator inside reactivecircus/android-emulator-runner.
# The action runs each line of `script:` in its own shell, so all the logic
# lives here in one real script where variables survive.
set -x

mkdir -p shots
rm -rf e2e/generated
mkdir -p e2e/generated

ls -l apk
APK=$(ls apk/*.apk | head -1)
echo "installing $APK"

adb shell settings put global verifier_verify_adb_installs 0 || true
adb install -r -t "$APK"
adb shell pm list packages | grep -i studamic || true
adb shell dumpsys package com.studamic.app | grep -i versionName || true

# The runtime permission dialogs are not what these flows test, so grant them up
# front. The screens still show their real granted state and the buttons still run.
adb shell pm grant com.studamic.app android.permission.POST_NOTIFICATIONS || true
adb shell pm grant com.studamic.app android.permission.READ_CALENDAR || true

# Keep the emulator from fighting the flows with animations and system popups.
adb shell settings put global window_animation_scale 0 || true
adb shell settings put global transition_animation_scale 0 || true
adb shell settings put global animator_duration_scale 0 || true
adb shell settings put secure show_ime_with_hard_keyboard 0 || true

# On a cold boot under swiftshader the stock launcher ANRs and its "isn't responding"
# dialog sits over every screen, which hid the app from all 24 flows on the first run.
# Hide system error dialogs outright, and clear any dialog that is already up.
adb shell settings put global hide_error_dialogs 1 || true
adb shell settings put global show_first_crash_dialog 0 || true
adb shell wm dismiss-keyguard || true

tap_wait_if_anr() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || return 0
  adb shell cat /sdcard/ui.xml > /tmp/ui.xml 2>/dev/null || return 0
  grep -q "isn't responding" /tmp/ui.xml || return 0
  coords=$(python3 - <<'PY'
import re
s = open('/tmp/ui.xml', encoding='utf-8', errors='ignore').read()
for m in re.finditer(r'text="(Wait|Close app)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', s):
    if m.group(1) == 'Wait':
        print((int(m.group(2)) + int(m.group(4))) // 2, (int(m.group(3)) + int(m.group(5))) // 2)
        break
PY
)
  if [ -n "$coords" ]; then
    echo "dismissing an ANR dialog at $coords"
    adb shell input tap $coords || true
    sleep 2
  fi
}

tap_wait_if_anr

# The emulator can only study for as long as the suite runs, so the sky would only ever show
# one size of star. Before the sky screenshot the database gets a month of ordinary sessions of
# different lengths, written into the app's own table, so the picture shows the real size ladder.
# Every step here is allowed to fail: a run must never be lost to the seeding.
seed_demo_month() {
  echo "seeding a month of sessions for the sky screenshot"
  adb root >/dev/null 2>&1 || true
  sleep 3
  adb wait-for-device || true
  adb shell am force-stop com.studamic.app || true
  sleep 1
  rm -rf /tmp/seed && mkdir -p /tmp/seed
  DBDIR=/data/data/com.studamic.app/databases
  adb pull "$DBDIR/studamic.db" /tmp/seed/studamic.db >/dev/null 2>&1 || {
    echo "no database to seed yet"; return 0; }
  adb pull "$DBDIR/studamic.db-wal" /tmp/seed/studamic.db-wal >/dev/null 2>&1 || true
  adb pull "$DBDIR/studamic.db-shm" /tmp/seed/studamic.db-shm >/dev/null 2>&1 || true
  python3 e2e/seed_sessions.py /tmp/seed/studamic.db || { echo "seeding failed"; return 0; }
  adb push /tmp/seed/studamic.db "$DBDIR/studamic.db" >/dev/null 2>&1 || {
    echo "push failed"; return 0; }
  OWNER=$(adb shell stat -c "%u:%g" /data/data/com.studamic.app 2>/dev/null | tr -d "\r")
  adb shell rm -f "$DBDIR/studamic.db-wal" "$DBDIR/studamic.db-shm" || true
  adb shell chown "$OWNER" "$DBDIR/studamic.db" || true
  adb shell chmod 660 "$DBDIR/studamic.db" || true
  adb shell restorecon -R "$DBDIR" || true
  adb unroot >/dev/null 2>&1 || true
  sleep 2
  adb wait-for-device || true
}

# Split the one readable suite into one flow per "# @flow <name>" block.
if [ -f e2e/flows.yaml ]; then
  awk '/^# @flow /{name=$3; f="e2e/generated/" name ".yaml"; next} {if (f!="") print >> f}' e2e/flows.yaml
fi
ls -l e2e/generated

echo "flow,status" > shots/summary.csv
for f in e2e/generated/*.yaml; do
  [ -e "$f" ] || continue
  n=$(basename "$f" .yaml)
  mkdir -p "shots/$n"
  if [ "$n" = "24_home_sky" ]; then seed_demo_month; fi
  tap_wait_if_anr
  EXTRA=""
  if maestro test --help 2>&1 | grep -q -- "--test-output-dir"; then
    EXTRA="--test-output-dir shots/$n"
  fi
  if maestro test "$f" $EXTRA; then
    echo "$n,PASS" >> shots/summary.csv
  else
    echo "$n,FAIL" >> shots/summary.csv
  fi
  # A screenshot and the real view hierarchy after every flow: the screenshot is
  # what a person checks, the hierarchy is what the next flow is written from.
  adb exec-out screencap -p > "shots/${n}-final.png" || true
  adb exec-out uiautomator dump /dev/tty > "shots/${n}-hierarchy.xml" 2>/dev/null || true
done

# If the app itself went down anywhere, this is where the reason is.
adb logcat -d -b crash > shots/crash.txt 2>/dev/null || true
adb logcat -d '*:E' > shots/logcat-errors.txt 2>/dev/null || true

echo "===== SUMMARY ====="
cat shots/summary.csv
ls -la shots
