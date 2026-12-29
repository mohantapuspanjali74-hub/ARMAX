#!/usr/bin/env bash
set -euo pipefail

echo "=== ARMAX Verification Pipeline ==="
echo "1. Unit tests (:core-common, :core-game, :core-network, :core-data)..."
./gradlew :core-common:test :core-game:test :core-network:test :core-data:testDebugUnitTest --no-daemon

echo "2. Android Debug APK assembly..."
./gradlew :app:assembleDebug --no-daemon

echo "=== Done ==="
