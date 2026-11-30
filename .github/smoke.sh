#!/usr/bin/env bash
# Install the debug APK, walk the first screens and fail if the app crashes.
set -u
mkdir -p shots
adb install -r Remo-debug.apk
adb logcat -c
adb shell am start -W -n app.remo.tv/.MainActivity
shot() { sleep 3; adb exec-out screencap -p > "shots/$1.png"; }
alive() {
  if ! adb shell pidof app.remo.tv > /dev/null; then
    echo "App is not running after: $1"
    adb logcat -d -b crash | tail -80
    exit 1
  fi
}
shot 01-onboarding-1; alive start
adb shell input swipe 900 1200 150 1200 250; shot 02-onboarding-2; alive swipe1
adb shell input swipe 900 1200 150 1200 250; shot 03-onboarding-3; alive swipe2
# "Найти телевизор" button sits at the bottom of the screen.
adb shell input tap 540 2200; sleep 2
# Grant the runtime permission dialog if it shows up.
adb shell input keyevent KEYCODE_TAB >/dev/null 2>&1
adb shell pm grant app.remo.tv android.permission.NEARBY_WIFI_DEVICES || true
shot 04-after-onboarding; alive onboarding
sleep 8; shot 05-scan-result; alive scan
adb shell cmd uimode night yes; sleep 2; shot 06-dark; alive dark
adb logcat -d -b crash | tail -40
echo "Smoke test passed"
# Small copies in the log too, for reviewers who cannot download artifacts.
for f in shots/*.png; do
  if command -v convert >/dev/null; then
    convert "$f" -resize 360x -quality 70 "${f%.png}.jpg"
    echo "BEGIN-SHOT $(basename "${f%.png}")"; base64 -w0 "${f%.png}.jpg"; echo; echo "END-SHOT"
  fi
done
