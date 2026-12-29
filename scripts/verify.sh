#!/usr/bin/env bash
set -euo pipefail

echo "=== ARMAX Verification Pipeline ==="
echo "1. Pure-Kotlin JVM unit tests..."
./gradlew :core-common:test :core-game:test :core-network:test --no-daemon

echo "2. Android Debug APK assembly..."
./gradlew :app:assembleDebug --no-daemon

echo "=== Done ==="
