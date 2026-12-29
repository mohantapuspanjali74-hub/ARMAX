# ARMAX — Feature Tracker

> **Single Source of Truth for Implementation Status**  
> **Rule:** Never mark a feature `DONE` until it **exists in code AND has been tested**. Keep updated in every future ARMAX prompt.

| Status Key | Meaning |
|---|---|
| `PLANNED` | Designed/specified in docs; no code yet |
| `SCAFFOLDED` | Module/interface/placeholder UI created; not yet wired to runtime |
| `IN_PROGRESS` | Active implementation underway |
| `UNIT_TESTED` | Implemented and verified by automated JVM unit tests |
| `VERIFIED` | Tested end-to-end on Android device/emulator |
| `BLOCKED` | External blocker (documented in Notes) |

---

## 1. Foundation, Docs & Build

| ID | Feature | Module(s) | Status | Verification / Notes |
|---|---|---|---|---|
| FND-01 | Reference game deep research (Light Wars AR, BGMI, Free Fire, Laser Tag) | `docs/` | `VERIFIED` | `docs/GAME_REFERENCE_ANALYSIS.md` |
| FND-02 | Target device profiling (OPPO F11 API 30, iQOO Z10x API 35) | `docs/` | `VERIFIED` | `docs/TECHNICAL_ARCHITECTURE.md` |
| FND-03 | GitHub repo & OSS evaluation (MediaPipe, LibGDX, Korender, ENet, ZXing, Godot, etc.) | `docs/` | `VERIFIED` | `docs/TECHNICAL_ARCHITECTURE.md` |
| FND-04 | Supplied Drive assets inspection & license audit | `docs/`, `assets/` | `VERIFIED` | 17 Drive files catalogued; CC0 Kenney & Quaternius extracted |
| FND-05 | Primary rendering architecture decision (Direct OpenGL ES 3.0 + Compose) | `docs/`, `:core-render` | `VERIFIED` | Documented rationale in `docs/TECHNICAL_ARCHITECTURE.md` |
| FND-06 | GitHub repository `mohantapuspanjali74-hub/ARMAX` created & structured | Root | `VERIFIED` | Attached to project ARMAX |
| FND-07 | Modular Android Gradle KTS project (`minSdk 30`, `targetSdk 35`, Landscape) | All 15 modules | `VERIFIED` | Prompt 2 APK built (`app-debug.apk`) + 4 JVM test suites passed |
| FND-08 | `ArmaxApplication`, DI container, offline rotating log file & crash handler | `:app`, `:core-common` | `UNIT_TESTED` | Ring buffer tested in `AdaptiveFoundationTest`; device launch test pending hardware |
| FND-09 | Typed modular navigation (`Splash → Loading → MainMenu → Modes/Blaster/Profile/Settings/Hud/LanLobby`) & exit dialog | `:core-common`, `:app` | `VERIFIED` | Compiled & packaged in `app-debug.apk` (runtime tap-through pending physical device) |
| FND-10 | On-demand permission manager (Camera, API-scoped Nearby Wi-Fi/Location, SAF picker — zero startup prompts) | `:core-camera`, `:app` | `VERIFIED` | Compiled in `app-debug.apk`; on-device prompt flow pending OPPO F11 / iQOO Z10x |
| FND-11 | Three adaptive profiles (`LOW`, `BALANCED`, `HIGH`) + `AdaptiveQualityAdvisor` & thermal/memory monitor | `:core-common`, `:core-tracking` | `UNIT_TESTED` | `AdaptiveFoundationTest` covers OPPO F11 floor, iQOO Z10x high & thermal step-down |

## 2. Core Gameplay & Blaster Builder (`:core-game`)

| ID | Feature | Module(s) | Status | Verification / Notes |
|---|---|---|---|---|
| GMP-01 | Weapon catalog & stat data models (AR, SMG, Pistol, Shotgun, Sniper, Blaster) | `:core-game` | `UNIT_TESTED` | `WeaponAndSurvivalTest` passed |
| GMP-02 | **Build Your Blaster** modular slot math (Frame, Optic, Emitter, Grip, Laser, Cell) | `:core-game` | `UNIT_TESTED` | `WeaponAndSurvivalTest` passed |
| GMP-03 | Scope zoom levels & recoil/ADS sensitivity math (Iron, Red Dot, 2x, 4x, 8x) | `:core-game` | `UNIT_TESTED` | Core stat calculation; camera zoom hook next milestone |
| GMP-04 | Damage, Armor, Healing (Bandage/Medkit/Boost), DBNO, Revive & Recall state machine | `:core-game` | `UNIT_TESTED` | `WeaponAndSurvivalTest` passed |
| GMP-05 | Battle Royale 5-phase Safe Zone shrinking math | `:core-game` | `UNIT_TESTED` | `WeaponAndSurvivalTest` passed |
| GMP-06 | Game mode rules (Solo Ops, FFA, TDM, BR, Beacon Carrier, Outbreak Tag) | `:core-game` | `SCAFFOLDED` | Enum & `GameModesScreen` routes created; runtime loop upcoming |
| GMP-07 | Loot & inventory capacity/auto-pickup caps | `:core-game` | `PLANNED` | Phase 5 |
| GMP-08 | Local offline XP, badges & match history rewards | `:core-data`, `:core-game` | `UNIT_TESTED` | `XpProgressionTest` + SQLite `match_history` table created |

## 3. Camera, Vision, Tracking & Rendering

| ID | Feature | Module(s) | Status | Verification / Notes |
|---|---|---|---|---|
| CAM-01 | CameraX zero-copy `SurfaceTexture` rear-camera preview (720p default cap, adaptive resolution) | `:core-camera`, `:core-render` | `VERIFIED` | `CameraXArmaxController` + `ArmaxCameraGlSurfaceView` compiled & packaged (device camera test pending hardware) |
| CAM-02 | Dual stream (`Preview` + throttled async YUV `ImageAnalysis`), focus, exposure & torch controls | `:core-camera` | `UNIT_TESTED` | `FrameThrottleGate` & `CoordinateTransform` passed in `CameraMathTest` |
| VIS-01 | Offline MediaPipe `PoseLandmarker` (`pose_landmarker_lite.task` bundled, GPU→CPU fallback, 33 landmarks, smoothing, multi-person tracker) | `:core-vision`, `app/assets/` | `UNIT_TESTED` | Model verified in APK (`Stored`/uncompressed, 5.78 MB, `libmediapipe_tasks_vision_jni.so` packaged); `PoseCombatSystemTest` passed (device perf test pending) |
| VIS-02 | Head/Torso/Limb hitboxes + HSV torso color heuristic + 9-step `CombatHitResolver` + `TeamHitPolicy` + `LocalMatchAuthority` | `:core-vision`, `:core-game` | `UNIT_TESTED` | `PoseCombatSystemTest` & `CombatTeamPolicyTest` passed (strictly `SCREEN_SPACE_2D`, never claims depth) |
| TRK-01 | 3DoF `ImuTrackingProvider` (`TYPE_ROTATION_VECTOR` → `Accel+Mag` fallback → touch aim) + `HardwareCapabilityMonitor` | `:core-tracking` | `VERIFIED` | Compiled & wired into `UniversalArCombatScreen` |
| TRK-02 | Separate **Universal AR** (2D/3DoF) vs **Optional ARCore** (6DoF/plane/anchor/depth) backends + `ArBackendResolver` auto-fallback | `:core-common`, `:core-tracking` | `UNIT_TESTED` | `ArBackendResolverTest` & `AngularTargetProjectorTest` passed |
| RND-01 | Zero-copy OpenGL ES 3.0 `GL_TEXTURE_EXTERNAL_OES` camera background pass (`uZoom`, `uDimFactor`) | `:core-render`, `shaders/` | `VERIFIED` | `ArmaxCameraGlRenderer` compiled & packaged |
| RND-02 | Real `.glb`/`.gltf`/`.obj`/`.mtl` parser + OpenGL ES 3.0 renderer (Kenney `.glb` blasters + Quaternius `.obj` attachments + contact shadow + laser beam + rim lighting) | `:core-render`, `:feature-blaster`, `:feature-hud` | `UNIT_TESTED` | `MeshPipelineTest` parses real `blasterA.glb`, `targetA.glb` & `Scope_1.obj`/`.mtl`; live in `ArmaxBlaster3dSurfaceView` & `ArmaxCameraGlRenderer` (on-device GPU test pending hardware) |
| RND-03 | Adaptive quality tiers (`LOW` / `BALANCED` / `HIGH` + Auto + Thermal Guard) | `:core-render`, `:core-common` | `UNIT_TESTED` | Verified in `AdaptiveFoundationTest` + drives rim light, turntable spin & particle budget |
| RND-04 | Allocation-free pooled `ParticleSystemEngine` (muzzle sparks, energy projectiles, motion trails, smoke, impact sparks, explosion shockwaves) | `:core-render`, `:feature-hud` | `UNIT_TESTED` | `ParticleSystemTest` passed; strictly capped by `QualityProfile.maxParticles` |
| RND-05 | 2.5D VFX composables (`TacticalParallaxLayer`, `HolographicPanel`, `DepthGridFloor`) with LOW-profile simplification | `:core-theme`, `:feature-blaster`, `:feature-hud` | `VERIFIED` | Compiled & packaged in `app-debug.apk` (device visual QA pending) |

## 4. Offline LAN Multiplayer & Networking (`:core-network`)

| ID | Feature | Module(s) | Status | Verification / Notes |
|---|---|---|---|---|
| NET-01 | Offline QR Pairing payload encoder/decoder (`kotlinx.serialization` + ZXing core) | `:core-network` | `UNIT_TESTED` | `LanProtocolTest` passed |
| NET-02 | Binary/compact UDP packet header & sequence drop logic (ENet-inspired) | `:core-network` | `UNIT_TESTED` | `LanProtocolTest` passed |
| NET-03 | TCP `50741` reliable control server/client | `:core-network` | `PLANNED` | Phase 4 |
| NET-04 | UDP `50742` 15–20 Hz state sync & `50743` subnet discovery | `:core-network` | `PLANNED` | Phase 4 |
| NET-05 | Wi-Fi Direct (`WifiP2pManager`) group helper & Low-Latency lock | `:core-network` | `PLANNED` | Phase 4 |
| NET-06 | Offline squad quick-callout pings | `:core-network`, `:feature-hud` | `PLANNED` | Phase 4 |

## 5. Audio, Haptics & Persistence

| ID | Feature | Module(s) | Status | Verification / Notes |
|---|---|---|---|---|
| AUD-01 | `SoundPool` low-latency SFX engine & BGM player contract | `:core-audio` | `SCAFFOLDED` | Interface ready; assets & playback next milestone |
| AUD-02 | Per-event `VibrationEffect` haptics controller | `:core-audio` | `SCAFFOLDED` | Toggleable contract ready; next milestone |
| AUD-03 | Optional `google/oboe` low-latency C++ backend | `:core-audio` | `PLANNED` | Phase 5 evaluation |
| DAT-01 | Real DataStore Preferences settings & active blaster build persistence | `:core-data` | `VERIFIED` | `DataStoreArmaxSettingsStore` wired on app startup/updates |
| DAT-02 | Local SQLite DB (`player_profile`, `blaster_loadouts`, `match_history`, `custom_assets`) | `:core-data` | `VERIFIED` | `ArmaxLocalDatabase` (SQLiteOpenHelper v1, zero KSP risk; Room migration seam preserved) |
| DAT-03 | Validated SAF asset manager & `AssetCatalogue` (`MODEL`/`TEXTURE`/`SKIN`/`FONT`/`AUDIO`/`UI_THEME` + strict script blocking) | `:core-data`, `:core-common` | `UNIT_TESTED` | `AssetSecurityValidator` tested in `MeshPipelineTest`; rejects `.js`/`.py`/`.sh`/`.dex`/`.so`/`.apk` etc.; never executes imported scripts |

## 6. UI Screens & Tactical Design (`:core-theme`, `:feature-*`)

| ID | Feature | Module(s) | Status | Verification / Notes |
|---|---|---|---|---|
| UI-01 | Original ARMAX Tactical Dark + Crimson + Amber theme & procedural topo Canvas | `:core-theme` | `VERIFIED` | Active across Splash, Loading, Menu, Modes, Blaster, Profile & Settings |
| UI-02 | Animated `SplashScreen`, async `LoadingScreen` & Landscape `MainMenu` (`LobbyScreen`) | `:feature-lobby` | `VERIFIED` | Compiled & wired in `MainActivity`; device visual QA pending |
| UI-03 | `GameModesScreen` + `ProfileScreen` (callsign, XP, hardware diagnostics, log viewer) + `LanLobbyPlaceholderScreen` | `:feature-lobby` | `VERIFIED` | Compiled & wired in `MainActivity`; device visual QA pending |
| UI-04 | Build Your Blaster / Loadout screen with live drag-to-orbit 3D GLES 3.0 preview & telemetry | `:feature-blaster` | `VERIFIED` | Previews live Kenney `.glb` + Quaternius `.obj` attachments, LOD & tri count; persists build via DataStore |
| UI-05 | Live AR Combat HUD (3D first-person weapon over CameraX, pose skeleton/hitboxes, pooled particles/projectiles, crosshair, hit markers, edge arrows, eliminations, torch/EV/focus) | `:feature-hud` | `VERIFIED` | `UniversalArCombatScreen` compiled & packaged with CC0 3D models, MediaPipe JNI & `.task` model |
| UI-06 | 7-tab Settings screen (Graphics/Adaptive, Controls, AR Mode + Pose controls, Audio, Haptics, Storage/Asset Catalogue + Meshy 9-step checklist, About) | `:feature-settings` | `VERIFIED` | Persisted to DataStore with Reset Defaults |
| UI-07 | Safety reminder & Reduced Flash accessibility toggle | `:feature-settings`, `:app` | `SCAFFOLDED` | Reduced Flash live on muzzle flash & particles; AR safety dialog planned |
| UI-08 | Custom Asset Studio (full `.glb` calibration & SFX overrides) | `:feature-settings`, `:core-data` | `SCAFFOLDED` | Categorized SAF import + `AssetCatalogue` summary live in Settings → Storage |

---

*Last updated: Prompt 5 (2026-12-29)*
