#!/usr/bin/env bash
set -euo pipefail
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}}"
test -d "$SDK"
echo "ANDROID_HOME=$SDK" >> "$GITHUB_ENV"
echo "ANDROID_SDK_ROOT=$SDK" >> "$GITHUB_ENV"
export ANDROID_HOME="$SDK" ANDROID_SDK_ROOT="$SDK"
if [[ ! -f "$SDK/platforms/android-35/android.jar" || ! -x "$SDK/build-tools/35.0.0/apksigner" ]]; then
  MANAGER="$(command -v sdkmanager || true)"
  if [[ -z "$MANAGER" ]]; then
    MANAGER="$(find "$SDK/cmdline-tools" -type f -path '*/bin/sdkmanager' | sort -V | tail -1)"
  fi
  test -x "$MANAGER"
  "$MANAGER" --sdk_root="$SDK" --version
  "$MANAGER" --sdk_root="$SDK" 'platforms;android-35' 'build-tools;35.0.0'
fi
test -f "$SDK/platforms/android-35/android.jar"
test -x "$SDK/build-tools/35.0.0/apksigner"
echo "Android SDK 35 verified: $SDK"
gradle --version
