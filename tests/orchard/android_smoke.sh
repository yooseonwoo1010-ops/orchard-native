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
emulator -avd orchard_avd -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader -cores 2 -memory 4096 -camera-back none -camera-front none >/tmp/avd.log 2>&1 &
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
adb shell am start -W -n "$pkg/.MainActivity" -a android.intent.action.MAIN -c android.intent.category.LAUNCHER
sleep 5
adb shell dumpsys activity activities | grep -E 'ResumedActivity|topResumedActivity' || true
adb logcat -b crash -d | tail -50
adb exec-out screencap -p > setup.png
adb shell dumpsys gfxinfo "$pkg" reset >/dev/null
for i in 1 2 3; do
  adb shell input swipe 470 1640 470 540 750
  adb shell input swipe 470 540 470 1640 750
done
adb shell dumpsys gfxinfo "$pkg" framestats > android-frame-stats.txt
grep -E 'Total frames|Janky frames|percentile|HISTOGRAM' android-frame-stats.txt | head -6 | cut -c1-145 || true
adb shell pidof "$pkg"
adb exec-out screencap -p > setup-after.png
adb shell dumpsys activity activities | grep -E 'ResumedActivity|topResumedActivity' | grep -F "$pkg"
