#!/usr/bin/env bash
set -euo pipefail
apk=${1:?APK path required}
[[ $(adb get-serialno) == emulator-* ]]
mkdir -p evidence
adb shell wm size 432x918
adb shell wm density 160
adb shell settings put system screen_off_timeout 2147483647
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell cmd uimode night no
adb install -r "$apk"
python3 ci/ui.py com.micro.key
