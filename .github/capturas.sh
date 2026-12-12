#!/bin/bash
set -x
mkdir -p shots
adb install -r app/build/outputs/apk/release/app-release.apk
adb shell settings put system time_12_24 24
for theme in no yes; do
  adb shell cmd uimode night $theme
  for shot in CONVERT KEYPAD PICKER CHART NEWS SETTINGS MANAGE; do
    adb shell am force-stop com.divisago.app
    adb shell am start -n com.divisago.app/.MainActivity --es shot $shot
    sleep 12
    adb exec-out screencap -p > "shots/${theme}-${shot}.png"
  done
done
ls -la shots
