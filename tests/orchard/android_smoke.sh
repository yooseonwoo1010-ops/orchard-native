#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Only the Android front end is tested here. No guest firmware on the runner.
set -euo pipefail
export PATH="$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"
export ANDROID_USER_HOME="$HOME/.android"
export ANDROID_EMULATOR_HOME="$ANDROID_USER_HOME"
export ANDROID_AVD_HOME="$ANDROID_USER_HOME/avd"
mkdir -p "$ANDROID_AVD_HOME"
image='system-images;android-35;google_apis;x86_64'
sdkmanager "$image" "emulator" "platform-tools" > /tmp/sdk-install.txt || { tail -c 1024 /tmp/sdk-install.txt; exit 1; }
echo no | avdmanager create avd --force --name orchard_avd --package "$image" --device pixel_6 --path "$ANDROID_AVD_HOME/orchard_avd.avd"
avdmanager list avd
# Different cmdline-tools versions use HOME/.config/.android instead of HOME/.android.
if [ ! -f "$ANDROID_AVD_HOME/orchard_avd.ini" ]; then
  test -f "$ANDROID_AVD_HOME/orchard_avd.avd/config.ini"
  printf 'avd.ini.encoding=UTF-8\npath=%s/orchard_avd.avd\ntarget=android-35\n' "$ANDROID_AVD_HOME" > "$ANDROID_AVD_HOME/orchard_avd.ini"
fi
emulator -list-avds
if [[ ! -w /dev/kvm && -e /dev/kvm ]]; then sudo setfacl -m "u:$(id -un):rw" /dev/kvm; fi
emulator -avd orchard_avd -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader -cores 2 -memory 6144 -camera-back none -camera-front none >/tmp/avd.log 2>&1 &
emu=$!
trap 'adb emu kill >/dev/null 2>&1 || true' EXIT
for i in {1..110}; do
  if ! kill -0 "$emu" 2>/dev/null; then tail -30 /tmp/avd.log; exit 1; fi
  if [[ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)" == 1 ]]; then break; fi
  sleep 3
done
test "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 || { tail -30 /tmp/avd.log; exit 1; }
adb shell getprop ro.product.cpu.abilist
adb shell input keyevent 82
adb shell wm size 1080x2316
adb shell wm density 420
adb install test.apk
pkg=dev.orchardnative.panel
if [[ "${1:-}" = phone || "${1:-}" = home-phone ]]; then
  if [[ "$1" = home-phone ]]; then
    # Clean disposable emulator only. Start on the phone layout without fetching firmware.
    test "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" = 1
    sleep 8
    adb shell "run-as $pkg sh -c 'mkdir -p files; echo iPhone14,7 > files/device'"
    adb shell am force-stop "$pkg"
  fi
  adb shell am start -W -n "$pkg/.PhoneActivity"
  sleep 3
  adb shell dumpsys activity activities | grep -E 'ResumedActivity|topResumedActivity' | grep -F "$pkg/.PhoneActivity"
  adb exec-out screencap -p > phone.png
  if [[ "$1" = home-phone ]]; then
    python3 -u tests/orchard/home_phone_avd.py || {
      adb exec-out screencap -p > failure.png
      adb logcat -b crash -d | tail -30
      exit 1
    }
  else python3 tests/orchard/phone_avd.py; fi
  adb logcat -b crash -d | tail -25
  exit 0
fi
adb shell am start -W -n "$pkg/.MainActivity" -a android.intent.action.MAIN -c android.intent.category.LAUNCHER
sleep 5
adb shell dumpsys activity activities | grep -E 'ResumedActivity|topResumedActivity' || true
adb logcat -b crash -d | tail -50
# Close only the stock immersive tutorial. Do not tap any download.
adb shell input tap 925 620
sleep 1
adb shell input tap 925 497
sleep 1
python3 tests/orchard/avd_ui.py select
adb exec-out screencap -p > setup.png
# Make the system picker scrollable rather than trying to scroll a static page.
adb shell wm size 1080x1450
sleep 3
adb shell dumpsys gfxinfo "$pkg" reset >/dev/null
for i in 1 2 3; do
  adb shell input swipe 470 1110 470 450 750
  adb shell input swipe 470 450 470 1110 750
done
adb shell dumpsys gfxinfo "$pkg" framestats > android-frame-stats.txt
grep -E 'Total frames|Janky frames|percentile|HISTOGRAM' android-frame-stats.txt | head -6 | cut -c1-145 || true
adb shell pidof "$pkg"
adb shell wm size 1080x2316
sleep 3
# Select iOS and open the local hardware check, never the firmware step.
python3 tests/orchard/avd_ui.py check
adb exec-out screencap -p > setup-after.png
adb logcat -b crash -d | tail -25
grep -Eq 'Total frames rendered: [1-9]' android-frame-stats.txt
adb shell dumpsys activity activities | grep -E 'ResumedActivity|topResumedActivity' | grep -F "$pkg"
