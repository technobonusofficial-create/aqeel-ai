#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
cp tools/CoreChecks.java.txt "$TMP/AqeelCoreChecks.java"
for CLASS in ExplicitActions TargetNames BackgroundCommands DirectCommand QueryText AppNames TranscriptBuffer FeedEndTracker WakeClip AvatarRig PlaybackMeter GeminiErrors LaunchPolicy; do
  sed -n '/^final class /,$p' "app/src/main/java/com/aqeel/ai/$CLASS.java" >> "$TMP/AqeelCoreChecks.java"
done
java "$TMP/AqeelCoreChecks.java"
