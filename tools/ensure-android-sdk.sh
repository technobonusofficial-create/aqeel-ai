#!/usr/bin/env bash
# GitHub-hosted Ubuntu provides an Android SDK, including command-line tools.
# Never ask sdkmanager for the removed "tools" package.
set -euo pipefail
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}}"
if [[ ! -d "$sdk" ]]; then
  echo "::error::Android SDK not found at $sdk. Configure ANDROID_HOME or ANDROID_SDK_ROOT." >&2
  exit 1
fi
export ANDROID_HOME="$sdk"
export ANDROID_SDK_ROOT="$sdk"
if [[ -n "${GITHUB_ENV:-}" ]]; then
  printf 'ANDROID_HOME=%s\nANDROID_SDK_ROOT=%s\n' "$sdk" "$sdk" >> "$GITHUB_ENV"
fi
missing=()
[[ -f "$sdk/platforms/android-35/android.jar" ]] || missing+=("platforms;android-35")
[[ -x "$sdk/build-tools/35.0.0/aapt2" ]] || missing+=("build-tools;35.0.0")
if (( ${#missing[@]} > 0 )); then
  manager=""
  if [[ -x "$sdk/cmdline-tools/latest/bin/sdkmanager" ]]; then
    manager="$sdk/cmdline-tools/latest/bin/sdkmanager"
  elif command -v sdkmanager >/dev/null 2>&1; then
    manager="$(command -v sdkmanager)"
  else
    shopt -s nullglob
    candidates=("$sdk"/cmdline-tools/*/bin/sdkmanager)
    for candidate in "${candidates[@]}"; do
      [[ -x "$candidate" ]] && manager="$candidate"
    done
  fi
  if [[ -z "$manager" ]]; then
    echo "::error::Android command-line SDK manager unavailable; install current cmdline-tools once." >&2
    exit 1
  fi
  echo "Installing missing SDK packages: ${missing[*]}"
  "$manager" --sdk_root="$sdk" --install "${missing[@]}"
fi
[[ -f "$sdk/platforms/android-35/android.jar" ]] || { echo "::error::Android platform 35 missing"; exit 1; }
[[ -x "$sdk/build-tools/35.0.0/aapt2" ]] || { echo "::error::Android build-tools 35.0.0 missing"; exit 1; }
echo "Android platform 35 and build-tools 35.0.0 ready."
