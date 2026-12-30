# ARMAX v1.0.0 — Installation & Build Guide

**Developer:** `PRO.MYTH.74`  
**Package ID:** `com.promyth74.armax`  
**Version:** `1.0.0` (`versionCode = 15`)  
**Min Android:** Android 11 (`API 30`) • **Target:** Android 15 (`API 35`) • **Orientation:** Landscape only

---

## 1. Installing on Android (OPPO F11 / iQOO Z10x)

### Option A — Direct APK Install (Recommended for Offline Testing)
1. Download `app-debug.apk` from the **GitHub Release `v1.0.0`** (or locate `app/build/outputs/apk/debug/app-debug.apk` locally).
2. Transfer the APK to the phone via USB, Bluetooth, or local Wi-Fi.
3. Open the APK on the device and allow **Install unknown apps** for your file manager when prompted.
4. Launch **ARMAX**. No internet connection, no Google Play Services, and **no ARCore** are required.
5. On **OPPO F11 (Android 11)**, the app automatically selects the **LOW** or **BALANCED** profile and disables peripheral scope blur for stable frame rates. You can also enable **Settings → Graphics → Power-Saving Mode**.
6. On **iQOO Z10x (Android 15)**, the app enables enhanced graphics, 4/8-tap scope blur, and higher particle budgets automatically.

### Option B — Install via ADB
```bash
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.promyth74.armax/.MainActivity
```

---

## 2. Building from Source

### Prerequisites
- **JDK 21**
- **Android SDK** (`compileSdk 35`, `build-tools 35.x`)
- `ANDROID_HOME` configured in environment or `local.properties`

### Build Commands
```bash
# Run all JVM unit test suites across modules
./gradlew --no-daemon :core-common:test :core-game:test :core-network:test testDebugUnitTest

# Assemble installable Debug APK
./gradlew --no-daemon :app:assembleDebug

# Assemble unsigned Release APK (or signed if ARMAX_KEYSTORE_* env vars are set)
./gradlew --no-daemon :app:assembleRelease
```

### Signed Release APK (Production Signing)
Provide your private keystore strictly via environment variables (never commit `.jks`/`.keystore` files or passwords):
```bash
export ARMAX_KEYSTORE_PATH=/path/to/armax-release.jks
export ARMAX_KEYSTORE_PASSWORD="your-store-password"
export ARMAX_KEY_ALIAS="armax"
export ARMAX_KEY_PASSWORD="your-key-password"
./gradlew --no-daemon :app:assembleRelease
```
Output location:
- Debug: `app/build/outputs/apk/debug/app-debug.apk`
- Release (unsigned): `app/build/outputs/apk/release/app-release-unsigned.apk`
- Release (signed): `app/build/outputs/apk/release/app-release.apk`

---

## 3. Offline LAN Setup
- **Shared Hotspot (Recommended):** Host enables Android Portable Hotspot; clients join it, then tap **Join → Scan QR** or enter Host IP (`TCP 50741` / `UDP 50742` / Discovery `50743`).
- **Existing Wi-Fi:** Connect all phones to the same local router/AP (no internet required on the router).
- **Wi-Fi Direct:** Best-effort peer-to-peer mode supported inside the LAN Lobby with automatic fallback to Hotspot/Wi-Fi.
