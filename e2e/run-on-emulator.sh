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

echo "===== SUMMARY ====="
cat shots/summary.csv
ls -la shots
