#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Two-stage build, following the original project's split compilation.
# Run guest on macOS with the authorized Xcode SDK; run android on a Linux
# builder after copying build/ios/orchard-guest.tar from the same source revision.
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p build
case "${1:-check}" in
check)
 printf 'Host: %s\n' "$(uname -s)"
 for x in xcrun javac cmake ninja go rustup; do command -v "$x" || printf 'Missing: %s\n' "$x"; done
 printf 'See ORCHARD-README-KO.md for the two-stage build.\n'
 ;;
guest)
 [[ "$(uname -s)" = Darwin ]] || { echo 'Guest build requires macOS with Xcode 27.' >&2; exit 2; }
 xcrun --sdk iphoneos --show-sdk-version
 xcrun --sdk macosx --show-sdk-version
 for script in build-camera build-airplay build-audio build-gamepad build-installer build-dns build-location build-hooks build-daemon; do
   bash "scripts/$script.sh"
 done
 bash scripts/gpu-sources.sh reims-vgpu
 bash scripts/build-gpu.sh bundle
 mkdir -p build/ios
 tar -cf build/ios/orchard-guest.tar -C build camera guest-airplay guest-audio guest-audio-mac guest-gamepad guest-installer guest-dns guest-location guest-hooks guest-daemon guest-stopwatch gpu/bundle/reims-graphics.bundle gpu/bundle-watch/reims-graphics.bundle gpu/bundle-mac/reims-graphics.bundle
 echo 'Copy build/ios/orchard-guest.tar to the identical source tree on the Android build host.'
 ;;
android)
 [[ -f build/ios/orchard-guest.tar ]] || { echo 'Missing matching guest-stage artifact; run guest stage on macOS.' >&2; exit 2; }
 : "${ANDROID_HOME:?Set Android SDK path}"
 : "${ANDROID_NDK:?Set Android NDK 29 path}"
 for t in javac cmake ninja go rustup; do command -v "$t" >/dev/null || { echo "Missing $t" >&2; exit 2; }; done
 [[ -f "$ANDROID_HOME/platforms/android-37/android.jar" || -f "$ANDROID_HOME/platforms/android-37.0/android.jar" ]] || { echo "Android SDK 37 missing"; exit 2; }
 tar -xf build/ios/orchard-guest.tar -C build
 bash scripts/gpu-sources.sh reims-vgpu metal2vulkan libadrenotools mesa panvk
 (cd work/src/reims-vgpu && rustup toolchain install && rustup target add aarch64-linux-android)
 bash scripts/build.sh
 bash scripts/build-gpu.sh lib
 bash scripts/build-gpu.sh host
 bash scripts/build-gpu.sh driver
 VERSION_NAME=0.1.0 VERSION_CODE=1 bash scripts/build-apk.sh | tee build/orchard-apk.log
 if grep -q '^build-apk.sh: no ' build/orchard-apk.log; then echo 'Required component missing: not a complete build' >&2; exit 3; fi
 cp build/apk/idroid.apk build/apk/OrchardNative-0.1.0.apk
 echo 'APK: build/apk/OrchardNative-0.1.0.apk'
 ;;
*) echo 'Usage: bash BUILD-ORCHARD.sh check|guest|android' >&2; exit 2;;
esac
