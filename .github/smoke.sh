#!/usr/bin/env bash
# Install the debug APK, walk through the screens and fail if the app crashes.
set -u
mkdir -p shots
adb install -r Remo-debug.apk
adb shell pm grant app.remo.tv android.permission.NEARBY_WIFI_DEVICES || true
adb shell pm grant app.remo.tv android.permission.POST_NOTIFICATIONS || true
adb logcat -c
adb shell am start -W -n app.remo.tv/.MainActivity

# Print screenshots into the log even when a step fails.
dump_shots() {
  for f in shots/*.png; do
    [ -f "$f" ] || continue
    echo "BEGIN-SHOT $(basename "${f%.png}")"; base64 -w0 "$f"; echo; echo "END-SHOT"
  done
}
trap dump_shots EXIT

n=0
shot() { sleep "${2:-2}"; n=$((n+1)); adb exec-out screencap -p > "shots/$(printf %02d $n)-$1.png"; }
alive() {
  if ! adb shell dumpsys activity activities | grep -E "topResumedActivity|mResumedActivity" | grep -q app.remo.tv; then
    echo "App is not in the foreground after: $1"
    adb logcat -d -b crash | tail -80
    exit 1
  fi
}
# Tap the centre of the first node whose text or description contains $1.
tap() {
  local d
  d=$(adb shell uiautomator dump /sdcard/ui.xml 2>&1)
  local b
  b=$(adb shell cat /sdcard/ui.xml | tr '>' '\n' | grep -E "(text|content-desc)=\"$1\"" | head -1 | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | grep -oE '[0-9]+')
  if [ -z "$b" ]; then echo "Not found on screen: $1 (dump: $d)"; return 1; fi
  set -- $b
  adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
}

# Tap $1, scrolling down a few times if it is below the fold.
tap_scroll() {
  for i in 1 2 3 4 5; do
    tap "$1" >/dev/null && return 0
    local wh; wh=$(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1)
    local W=${wh%x*} H=${wh#*x}
    adb shell input swipe $((W/2)) $((H*3/4)) $((W/2)) $((H/3)) 300; sleep 1
  done
  echo "Not found after scrolling: $1"; return 1
}

shot language 3; alive start
tap "Español"; shot language-es 1; alive lang-es
tap_scroll "Українська"; shot language-uk 1; alive lang-uk
tap_scroll "Русский"; shot language-ru 1; alive lang-ru
tap "Продолжить"; shot onboarding-1 2; alive onboarding
tap "Далее"; shot onboarding-2; alive next1
tap "Далее"; shot onboarding-3; alive next2
tap "Найти телевизор"; shot scan 3; alive scan
sleep 8; shot scan-result; alive scan-result
adb shell input keyevent KEYCODE_BACK; sleep 1
tap "ИК-пульт этого телефона" || tap "Использовать ИК"; shot ir; alive ir
tap "Громкость плюс"; shot ir-key 0; alive ir-key
swipe_up() { local wh; wh=$(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1); local W=${wh%x*} H=${wh#*x}; adb shell input swipe $((W/2)) $((H*3/4)) $((W/2)) $((H/4)) 300; }
swipe_down() { local wh; wh=$(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1); local W=${wh%x*} H=${wh#*x}; adb shell input swipe $((W/2)) $((H/4)) $((W/2)) $((H*3/4)) 300; }
swipe_up; swipe_up; shot remote-bottom 2; alive remote-bottom
tap_scroll "Повтор экрана на ТВ"; shot cast 3; alive cast
tap_scroll "Все возможности Remo"; shot discover 3; alive discover
tap_scroll "Жесты"; shot discover-more 2; alive discover-more
adb shell input keyevent KEYCODE_BACK; sleep 1
adb shell input keyevent KEYCODE_BACK; sleep 1
swipe_down; swipe_down; sleep 1
tap "Настройки"; shot settings; alive settings
tap "Светлая"; shot settings-light; alive light
adb shell input keyevent KEYCODE_BACK; shot ir-light; alive back
tap "Цифры"; shot numbers; alive numbers
adb logcat -d -b crash | tail -40
echo "Smoke test passed"
