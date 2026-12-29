#!/usr/bin/env bash
set -euo pipefail

echo "=== ARMAX Verification Pipeline ==="
echo "1. Unit tests across all core modules..."
./gradlew \
  :core-common:test \
  :core-game:test \
  :core-network:test \
  :core-data:testDebugUnitTest \
  :core-camera:testDebugUnitTest \
  :core-vision:testDebugUnitTest \
  :core-tracking:testDebugUnitTest \
  :core-render:testDebugUnitTest \
  --no-daemon

echo "2. Android Debug APK assembly..."
./gradlew :app:assembleDebug --no-daemon

echo "=== Done ==="
