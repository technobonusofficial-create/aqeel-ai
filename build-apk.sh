#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
if ! command -v gradle >/dev/null; then
  echo "Install Gradle 8.9 (https://gradle.org/releases/) or use Android Studio / GitHub workflow." >&2
  exit 1
fi
gradle --no-daemon testDebugUnitTest assembleDebug
