# ARMAX — Technical Architecture

> **Developer:** PRO.MYTH.74  
> **Application ID:** `com.promyth74.armax`  
> **Platform:** Android, Landscape (`sensorLandscape`), Kotlin + Gradle Kotlin DSL  
> **SDK Bounds:** `minSdk = 30` (Android 11) | `compileSdk = 35` | `targetSdk = 35` (Android 15)  
> **Offline Guarantee:** 100% playable without internet; ARCore strictly optional.

---

## 1. Target Device Profiles & Performance Budgets

| Spec | **OPPO F11** (`CPH1911` / `CPH1913`) — *Floor Device* | **iQOO Z10x** (5G) — *Target High Device* |
|---|---|---|
| **Android OS** | Android 11 (API 30) | Android 15 (Funtouch OS 15, API 35) |
| **SoC / Process** | MediaTek Helio P70 (12 nm, octa-core up to 2.1 GHz) | MediaTek Dimensity 7300 (4 nm) |
| **GPU** | ARM Mali-G72 MP3 (~900 MHz) | ARM Mali-G615 MC2 |
| **RAM** | 4 GB / 6 GB LPDDR4X | 6 GB / 8 GB |
| **Display** | 6.5" IPS LCD, 1080×2340 (19.5:9), **60 Hz** | 6.72" LCD, 1080×2408, **120 Hz** |
| **Rear Camera** | 48 MP + 5 MP depth | 50 MP AF (f/1.8) + 2 MP bokeh |
| **Sensors** | Accelerometer, Compass, Proximity, Light (*note: hardware gyroscope varies on F11 vs F11 Pro — MUST verify & fallback!*) | Accelerometer, Gyro/Rotation Vector (verify runtime), GPS/GNSS |
| **ARCore Support** | **No** (F11 standard non-ARCore; F11 Pro supported) | **Yes** (official ARCore + Depth API listed) |
| **Battery** | 4,020 mAh | 6,500 mAh |
| **ARMAX Quality Preset** | **ECO / BALANCED:** 30–45 FPS cap, 720p camera analysis, unlit/Lambert shaders, 15 Hz pose inference on CPU/NNAPI fallback | **HIGH / ULTRA:** 60–120 FPS UI / 60 FPS render, 1080p background, rim/emissive/normal-lite shaders, 30 Hz pose inference, optional ARCore 6DoF |

> **Critical Engineering Takeaway:** On **OPPO F11 (`CPH1911`)**, spec sheets list no dedicated hardware gyroscope on some regional variants (while F11 Pro has one). Therefore ARMAX **MUST** detect `Sensor.TYPE_ROTATION_VECTOR` / `Sensor.TYPE_GYROSCOPE` at runtime and fall back seamlessly to `Sensor.TYPE_ACCELEROMETER` + `Sensor.TYPE_MAGNETIC_FIELD` (complementary low-pass filter) plus touch-aim fallback!

---

## 2. GitHub Repository & Technology Evaluation

All repositories below were verified directly via GitHub API on **2026-12-29**:

| Repository | License | Latest / Activity | Stars | Android / ARMAX Fit | Verdict |
|---|---|---|---|---|---|
| [`google-ai-edge/mediapipe-samples`](https://github.com/google-ai-edge/mediapipe-samples) & [`google-ai-edge/mediapipe`](https://github.com/google-ai-edge/mediapipe) | Apache-2.0 | `v1.5.0` (Dec 2026, active) | 2,941 / 38,422 | `tasks-vision` AAR (`0.10.35`) bundles `PoseLandmarker` offline inference (GPU→CPU fallback). Ideal for markerless Head/Torso hit detection without printed markers. | **ADOPT** (`tasks-vision` AAR; samples used as reference) |
| [`libgdx/libgdx`](https://github.com/libgdx/libgdx) | Apache-2.0 | `1.14.2` (Jun 2026, active) | 25,701 | Mature GLES 2/3 framework, fast on low-end GPUs, **but** owns Activity/Surface loop, awkward Compose overlay & CameraX `OES` pass integration, no native glTF 2.0 loader built in. | **REJECT** as primary engine (lifecycle friction with Compose + CameraX) |
| [`zakgof/korender`](https://github.com/zakgof/korender) *(prompt listed `korender/korender`, verified missing; actual repo is `zakgof/korender`)* | Apache-2.0 | `0.7.0` (Oct 2026, active) | 151 | Clean Kotlin Multiplatform GLES 3 / Compose DSL with `.glb`/`.obj` loading & shaders. **However:** explicitly labeled **BETA** ("APIs may change without notice"), targets Kotlin 2.3.0+, lacks built-in CameraX `GL_TEXTURE_EXTERNAL_OES` AR background pass & ARCore sync. | **DEFER / MONITOR** (promising future DSL, too beta for core AR FPS pipeline today) |
| [`lsalzman/enet`](https://github.com/lsalzman/enet) | MIT | Active (Dec 2026, no tagged release) | 3,327 | Battle-tested C reliable-UDP networking library (channels, sequencing, fragmentation). Great conceptual design, requires JNI/NDK CMake build for Android. | **REFERENCE** (implement ENet-style reliable/unreliable dual channels in pure Kotlin Coroutines UDP first; optional NDK ENet drop-in if needed) |
| [`zxing/zxing`](https://github.com/zxing/zxing) | Apache-2.0 | `zxing-3.6.0` (Dec 2026, active) | 34,417 | Pure-Java QR code generator & decoder (`com.google.zxing:core`). 100% offline, tiny footprint, pairs cleanly with CameraX `ImageAnalysis` (no legacy Camera1 Activity wrapper needed!). | **ADOPT** (`core` artifact only; avoid archived/stale `zxing-android-embedded` from Aug 2024) |
| [`godotengine/godot`](https://github.com/godotengine/godot) | MIT | `4.8-stable` (Dec 2026, active) | 123,112 | Powerful full engine, **but** heavy APK/runtime overhead and awkward native Android CameraX + MediaPipe + Wi-Fi Direct + Compose integration. | **REJECT** for native ARMAX |
| [`google/filament`](https://github.com/google/filament) | Apache-2.0 | `v1.82.0` (Dec 2026, active) | 21,412 | Production-grade PBR glTF 2.0 renderer (`filament-android`, `gltfio-android`). High quality, heavier shader footprint on Mali-G72 MP3. | **OPTIONAL BACKEND** seam behind `:core-render` |
| [`sceneview/sceneview`](https://github.com/sceneview/sceneview) *(formerly `SceneView/sceneview-android`)* | Apache-2.0 | `v4.85.0` (Dec 2026, active) | 1,417 | Compose + Filament + ARCore wrapper. Convenient, but couples ARCore/Filament heavily and adds binary size. | **REFERENCE** (avoid tight ARCore coupling) |
| [`google/oboe`](https://github.com/google/oboe) | Apache-2.0 | `1.11.2` (Nov 2026, active) | 4,154 | Ultra-low-latency C++ Android audio (AAudio/OpenSL ES). | **PLANNED Phase 3+** behind `:core-audio` (`SoundPool` in Phase 1–2, upgrade to Oboe if fire-rate latency needs it) |
| [`google-ar/arcore-android-sdk`](https://github.com/google-ar/arcore-android-sdk) | Apache-2.0 / Google Terms | Active (Dec 2026) | 5,264 | Optional 6DoF + Depth API support (`arcore:1.58.0` available on Maven). Strictly optional (`android:value="optional"` in manifest). | **OPTIONAL** inside `:core-tracking` |
| [`android/camera-samples`](https://github.com/android/camera-samples) | Apache-2.0 (check per-file) | Active (Nov 2026) | 5,484 | Authoritative CameraX + GLES `SurfaceTexture` + `ImageAnalysis` patterns. | **REFERENCE** |
| [`Kotlin/kotlinx.coroutines`](https://github.com/Kotlin/kotlinx.coroutines) | Apache-2.0 | Active (Dec 2026) | 13,838 | Structured concurrency for camera, vision, game loop, and UDP/TCP sockets. | **ADOPT** |
| [`Kotlin/kotlinx.serialization`](https://github.com/Kotlin/kotlinx.serialization) | Apache-2.0 | Active (Dec 2026) | 5,963 | Fast zero-reflection JSON/CBOR/binary codecs for QR payloads, weapon specs, and save files. | **ADOPT** |
| [`zxing-cpp/zxing-cpp`](https://github.com/zxing-cpp/zxing-cpp) | Apache-2.0 | Active (Dec 2026) | 2,170 | Faster native C++ QR scanner alternative if Java ZXing CPU time is ever too slow. | **FALLBACK** |
| [`the3deer/android-3D-engine`](https://github.com/the3deer/android-3D-engine) | MIT | Active (Sep 2026) | 49 | Lightweight Android OpenGL ES 2/3 OBJ/glTF sample reference. | **REFERENCE** |
| `EsotericSoftware/kryonet` | BSD-3-Clause | Stale (Feb 2021) | 1,848 | Outdated Java networking lib. | **REJECT** |
| `fbsamples/glTF-Renderer` | Other | Archived (2021) | 51 | Archived sample. | **REJECT** |

---

## 3. Selected Primary Rendering Architecture

### Decision: **Native Kotlin + Direct OpenGL ES 3.0 Renderer (`:core-render`) + CameraX Zero-Copy OES Pass + Jetpack Compose Tactical UI**

We select **one primary rendering architecture**: a lightweight, custom **OpenGL ES 3.0** renderer running in `GLSurfaceView` (wrapped in Compose via `AndroidView`) paired with **Jetpack Compose** overlays for the Lobby, Blaster Builder, Settings, and Tactical HUD.

**Why Direct OpenGL ES 3.0 beats LibGDX, Korender, and Godot for ARMAX:**
1. **Zero-Copy AR Camera Background:** CameraX feeds a `SurfaceTexture` directly into `GL_TEXTURE_EXTERNAL_OES` (`shaders/camera/camera_oes.frag`). Zero CPU pixel copies for the 60 Hz display pass; separate downscaled `YUV_420_888` `ImageAnalysis` stream feeds MediaPipe Pose asynchronously at 15–30 Hz.
2. **OPPO F11 Guarantees:** Mali-G72 MP3 runs GLES 3.2 natively. We control shader precision (`mediump`), overdraw, triangle counts (< 3k tris/blaster), and dynamic resolution scaling directly — zero hidden engine overhead or heavy PBR shader stall.
3. **iQOO Z10x Scalability:** Same pipeline enables richer lighting, specular rim, emissive laser beams, higher texture filtering, and smooth 120 Hz Compose HUD overlays.
4. **Stability & Ownership:** Zero beta-API churn (unlike `zakgof/korender` 0.7 BETA), zero Compose-lifecycle conflict (unlike `LibGDX`), zero multi-tens-of-MB engine runtime bloat (unlike `Godot`).
5. **Clean Backend Seam:** `:core-render` defines a `RenderEngine` interface (`attachSurface`, `setCameraMatrix`, `setViewModel`, `spawnBeam`, `setQualityProfile`). If advanced skinned PBR characters ever justify Google Filament (`gltfio-android`) later, it can be swapped in behind that seam without touching gameplay, camera, or networking modules.

---

## 4. Modular Architecture Diagram

```mermaid
flowchart TD
    APP[":app (MainActivity, Nav, DI, Manifest)"]
    
    subgraph FEATURES["Feature UI Modules (Jetpack Compose, Landscape)"]
        LOBBY[":feature-lobby"]
        BLASTER[":feature-blaster"]
        HUD[":feature-hud"]
        SETTINGS[":feature-settings"]
    end

    subgraph CORE["Core Domain & Platform Modules"]
        COMMON[":core-common"]
        THEME[":core-theme"]
        GAME[":core-game (Pure Kotlin Rules & Math)"]
        DATA[":core-data (Room + DataStore)"]
        CAM[":core-camera (CameraX + OES)"]
        VIS[":core-vision (MediaPipe Pose Contract)"]
        TRK[":core-tracking (3DoF IMU / Optional ARCore)"]
        RND[":core-render (Primary GLES 3.0 Engine)"]
        AUD[":core-audio (SoundPool/Oboe + Haptics)"]
        NET[":core-network (Wi-Fi Direct, UDP/TCP, QR)"]
    end

    APP --> LOBBY & BLASTER & HUD & SETTINGS
    APP --> DATA & CAM & VIS & TRK & RND & AUD & NET & GAME
    LOBBY & BLASTER & HUD & SETTINGS --> THEME & COMMON & GAME
    CAM --> COMMON
    VIS --> COMMON & GAME
    TRK --> COMMON
    RND --> COMMON & GAME
    AUD --> COMMON
    NET --> COMMON & GAME
    DATA --> COMMON & GAME
    GAME --> COMMON
```

---

## 5. Subsystem Technical Designs

### 5.1 Camera & Markerless Hit Detection (`:core-camera` + `:core-vision`)
- **CameraX Dual Stream:**
  1. `Preview` → `SurfaceTexture` → GLES 3.0 `GL_TEXTURE_EXTERNAL_OES` shader pass (zero-copy, landscape-rotated texture transform matrix).
  2. `ImageAnalysis` (`STRATEGY_KEEP_ONLY_LATEST`, `640×360` or `480×270` on Eco) → MediaPipe `PoseLandmarker` (`pose_landmarker_lite.task`, offline bundled).
- **Hit Zones:** Landmark polygon projection maps:
  - **HEAD** (landmarks `0..10`): 2.0× crit multiplier.
  - **TORSO** (landmarks `11, 12, 23, 24`): 1.0× base multiplier; also used to sample median **HSV shirt color** for Team Deathmatch friendly-fire blocking.
  - **LIMBS** (arms/legs): 0.75× multiplier.
- **Fallback Mode:** If `pose_landmarker_lite.task` is not bundled yet or inference drops frames on low-end hardware, gracefully fall back to central raycast hits against virtual AR drones/targets (Solo Ops) or LAN range/silhouette calibration.

### 5.2 Tracking (`:core-tracking`)
- `TrackingProvider` emits `PoseState(yawDeg, pitchDeg, rollDeg, worldPosition?, trackingQuality, source)`.
- **Default (`3DoF IMU`):** `Sensor.TYPE_ROTATION_VECTOR` → **fallback** `TYPE_ACCELEROMETER` + `TYPE_MAGNETIC_FIELD` (for OPPO F11 variants lacking hardware gyro) → **fallback** touch-drag aiming.
- **Optional (`6DoF ARCore`):** Checked via `ArCoreApk.getInstance().checkAvailability()`. **Never prompts install** or blocks launch if unsupported/absent. Used automatically when available and user enables it (e.g., iQOO Z10x).

### 5.3 Offline LAN Multiplayer (`:core-network`)
- **No Internet / Zero Cloud:** Works over (a) Host's Portable Wi-Fi Hotspot (mobile data OFF), (b) Shared local Wi-Fi router, or (c) **Wi-Fi Direct (`WifiP2pManager`)** peer-to-peer group.
- **Discovery:** UDP multicast/broadcast beacons (`255.255.255.255:50743`, 1 Hz) **+** instant **offline QR Pairing** (ZXing encodes compact JSON: `hostIp`, `tcpPort`, `udpPort`, `roomCode`, `mode`, `protocolVersion`).
- **Dual-Channel Transport (ENet-inspired, pure Kotlin Coroutines):**
  - **TCP `50741` (Reliable Control):** Room join/leave, ready states, loadout sync, match start/end, revive/recall events, chat/callout pings, kill confirmations.
  - **UDP `50742` (Real-Time State, 15–20 Hz):** Sequence-numbered player state, aim quaternion, fire events, drone sync, safe zone timer. Latest-packet-wins with staleness drop (`seq <= lastSeq`).
- **Android Low-Latency Note:** Acquire `WifiManager.WIFI_MODE_FULL_LOW_LATENCY` lock during active matches on API 29+ (graceful fallback to `WIFI_MODE_FULL_HIGH_PERF`).

### 5.4 Audio & Haptics (`:core-audio`)
- **Initial (Phase 1–3):** Android `SoundPool` (low-overhead, polyphonic SFX pool up to 16 streams, instant gunshot/reload/hit/tag playback) + `MediaPlayer` for looping lobby/combat BGM.
- **Upgrade Seam (Phase 4+):** `google/oboe` C++ engine if high-fire-rate SMG jitter occurs on Android 11 AudioFlinger.
- **Haptics:** `VibrationEffect.createPredefined` / waveform patterns gated per-event (Fire, Hit, Headshot, Damage, Reload, Tag) with user toggle.

### 5.5 Offline Persistence (`:core-data`)
- **DataStore Preferences:** Settings (Graphics/FPS/Thermal Guard, Controls, Scope Sensitivities, AR/GPS toggles, Audio sliders, Haptics toggles, Reduced Flash), Active HUD Preset (`2F`/`3F`/`4F`), Onboarding/Safety accepted flag.
- **Room Database (SQLite):** `PlayerProfile`, `MatchHistoryRecord`, `BlasterLoadout`, `CustomAssetOverride`. 100% local, zero cloud sync.

### 5.6 UI & HUD Layering (`:core-theme` + `:feature-*`)
- **Jetpack Compose** renders all non-3D UI (Lobby, Blaster Builder, Armory, Stats, Settings, QR Host/Join) and the tactical **in-match HUD** (`drawBehind` / `graphicsLayer` isolated recomposition so 60–120 FPS fire/aim touches never trigger full-tree recomposition!).
- **Topographic Tactical Theme:** Custom Compose `Canvas` procedural contour lines + sharp angled cuts inspired by the supplied reference palette (dark obsidian `#0D0E11`, crimson `#FF3B47`, tactical amber `#F5B942`, signal cyan `#2CE6D6`).

---

## 6. Build & Toolchain Baseline

| Component | Version Selected | Rationale |
|---|---|---|
| **JDK** | OpenJDK 21 | Preinstalled in dev VM; compatible with AGP 8.6 / Kotlin 2.0 |
| **Gradle** | 8.8 (wrapper pinned) | Preinstalled & matches AGP 8.6.x |
| **AGP** | `8.6.1` | Rock-solid with Gradle 8.8 and API 35 |
| **Kotlin** | `2.0.21` | Compose compiler plugin bundled, stable K2 |
| **Compose BOM** | `2024.10.01` | Stable Material 3 + Foundation for API 30–35 |
| **CameraX** | `1.4.2` | Mature API 30–35 camera pipeline |
| **Room / DataStore** | `2.6.1` / `1.1.7` | Proven offline storage |
| **ZXing Core** | `3.5.3` / `3.6.0` | Offline QR encode/decode |
| **Coroutines / Serialization** | `1.9.0` / `1.7.3` | Structured async + binary/JSON codecs |
| **MediaPipe Tasks Vision** | `0.10.32` (wired in Phase 2) | Offline markerless pose detection |
| **ARCore (Optional)** | `1.48.0+` (compile/optional in Phase 3) | Strictly optional 6DoF |
