#!/usr/bin/env bash
set -euo pipefail
manager="$(command -v sdkmanager || true)"
if [[ -z "$manager" ]]; then
 manager="$(find "$ANDROID_HOME/cmdline-tools" -type f -path '*/bin/sdkmanager' | sort -V | tail -1)"
fi
test -x "$manager"
if [[ ! -f "$ANDROID_HOME/ndk/27.2.12479018/source.properties" || ! -x "$ANDROID_HOME/cmake/3.22.1/bin/cmake" ]]; then
 "$manager" --sdk_root="$ANDROID_HOME" 'ndk;27.2.12479018' 'cmake;3.22.1'
fi
test -f "$ANDROID_HOME/ndk/27.2.12479018/source.properties"
test -x "$ANDROID_HOME/cmake/3.22.1/bin/cmake"
