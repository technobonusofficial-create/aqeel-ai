#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
cp tools/CoreChecks.java.txt "$TMP/MyraV4Test.java"
for CLASS in ExplicitActions TargetNames BackgroundCommands DirectCommand QueryText AppNames TranscriptBuffer FeedEndTracker WakeClip AvatarRig PlaybackMeter GeminiErrors LaunchPolicy; do
  sed -n '/^final class /,$p' "app/src/main/java/com/cybertitanium/myra/$CLASS.java" >> "$TMP/MyraV4Test.java"
done
java "$TMP/MyraV4Test.java"
