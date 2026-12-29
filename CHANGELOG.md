# Changelog

All notable changes to **ARMAX** by `PRO.MYTH.74` are recorded here.

## [0.3.0-camera-universal-ar] — 2026-12-29 (Prompt 3)

### Added
- **CameraX Rear-Camera Engine (`:core-camera`):** `CameraXArmaxController` with landscape full-screen `Preview` → `SurfaceTexture` zero-copy pipeline, 720p default processing cap, adaptive resolution from `QualityProfile`, throttled async `YUV_420_888` `ImageAnalysis` (`FrameThrottleGate`), `CoordinateTransform` (0°/90°/180°/270° + mirroring), tap-to-focus (`FocusMeteringAction`), exposure compensation, torch control, and clean lifecycle unbind.
- **Zero-Copy OpenGL ES 3.0 Camera Pass (`:core-render`):** `ArmaxCameraGlSurfaceView` & `ArmaxCameraGlRenderer` using `GL_TEXTURE_EXTERNAL_OES` shaders (`camera_oes.vert/frag`) with live digital scope zoom (`uZoom`) and dim factor (`uDimFactor`).
- **Lightweight Screen-Space CV (`:core-vision`):** `ScreenSpaceLuminanceTracker` analyzing Y-plane brightness, low-light status, center contrast, and 8×4 motion saliency strictly labeled `TrackingSpace.SCREEN_SPACE_2D`.
- **Universal AR vs Optional ARCore Backends (`:core-common`, `:core-tracking`):**
  - `ArMode` (`AUTO`, `UNIVERSAL_AR`, `ENHANCED_ARCORE`) + explicit `TrackingSpace` (`SCREEN_SPACE_2D`, `ANGULAR_3DOF`, `WORLD_SPACE_6DOF`) so Universal AR never claims depth-accurate 3D world positioning.
  - `ImuTrackingProvider` (`TYPE_ROTATION_VECTOR` → `Accel+Mag` complementary filter fallback → touch-drag aim).
  - `AngularTargetProjector` + `UniversalArBackend` + separate optional `OptionalArCoreBackend` seam + `ArBackendResolver` with immediate non-fatal fallback.
- **Live AR Combat HUD (`:feature-hud`):** `UniversalArCombatScreen` featuring dynamic crosshair/scope ring, camera-relative swaying weapon silhouette, hit markers, off-screen directional edge arrows, muzzle flash (respects Reduced Flash), target brackets + HP bars, damage vignette + floating crit popups, torch/EV/focus controls, AR backend honesty badge, and fallback grid when camera permission is denied.
- **Settings Persistence:** Added `arMode` DataStore preference and `AUTO / UNIVERSAL AR / ARCORE` selector in Settings → AR & Tracking.
- **Unit Tests:** Added `ArBackendResolverTest`, `CameraMathTest`, `ScreenSpaceVisionTest`, and `AngularTargetProjectorTest`.

### Verified
- All 7 unit test suites (`:core-common`, `:core-game`, `:core-network`, `:core-data`, `:core-camera`, `:core-vision`, `:core-tracking`) passed.
- `:app:assembleDebug` built cleanly (`app/build/outputs/apk/debug/app-debug.apk`).
- Physical camera/sensor testing on OPPO F11 and iQOO Z10x could not run in this headless VM (0 ADB devices attached).

## [0.2.0-native-foundation] — 2026-12-29 (Prompt 2)

### Added
- **Application Lifecycle & DI:** `ArmaxApplication`, `ArmaxAppContainer`, `onTrimMemory` hook, rotating local file logger (`filesDir/logs/armax.log`), and uncaught exception crash reporter (`filesDir/logs/crash_*.log`).
- **Three Adaptive Performance Profiles:** `LOW` (480p/540p, 30 FPS, light AI), `BALANCED` (720p, 30–45 FPS), `HIGH` (enhanced 720p/1080p, up to 60 FPS) + pure-Kotlin `AdaptiveQualityAdvisor` with automatic thermal & low-RAM step-down.
- **Hardware Capability Monitoring:** Live `HardwareCapabilityMonitor` probing RAM (`MemoryInfo`), Thermal status (`PowerManager.OnThermalStatusChangedListener`), GPU OpenGL ES version, Camera2 hardware levels, sensors (gyro/rotation vector/accel/mag), display refresh rate, and optional ARCore availability.
- **Persistent Offline Storage:** `DataStoreArmaxSettingsStore` (settings + JSON-serialized active blaster build) and local SQLite database (`ArmaxLocalDatabase` v1: `player_profile`, `blaster_loadouts`, `match_history`, `custom_assets`) with `XpProgression` helper.
- **Modern Asset & Permission Foundations:** `ArmaxAssetManager` (bundled CC0 `.glb` + GLSL shader scanner + SAF importer to app-private `filesDir/custom_assets/`) and on-demand `ArmaxPermissionHelper` (Camera, API-scoped `NEARBY_WIFI_DEVICES` vs `ACCESS_FINE_LOCATION` maxSdk 32, zero startup prompts, zero legacy storage permissions).
- **Initial Functional Screens & Typed Navigation:** Animated `SplashScreen`, async initializing `LoadingScreen`, enhanced `MainMenu` (`LobbyScreen`), `GameModesScreen`, `ProfileScreen` (callsign edit, XP, match history, hardware diagnostics, offline log viewer), 7-tab `SettingsScreen` (with Auto Adaptive & Storage/SAF tab), structured `LanLobbyPlaceholderScreen`, recoverable `ArmaxError` dialogs, and back/exit confirmation dialog.
- **Bundled Shaders:** Copied GLSL ES 3.0 shaders into `app/src/main/assets/shaders/` for runtime asset verification.
- **Unit Tests:** Added `AdaptiveFoundationTest` (`:core-common`) and `XpProgressionTest` (`:core-data`).

### Verified
- `./gradlew :core-common:test :core-game:test :core-network:test :core-data:testDebugUnitTest :app:assembleDebug --offline --no-daemon` passed.
- Physical OPPO F11 and iQOO Z10x launch testing not possible in headless remote VM (no ADB devices attached).

## [0.1.0-foundation] — 2026-12-29 (Prompt 1)

### Added
- Deep research docs covering Light Wars AR, BGMI, Free Fire, and Laser Tag games (`docs/GAME_REFERENCE_ANALYSIS.md`).
- Hardware profiling for OPPO F11 (Android 11, API 30) and iQOO Z10x (Android 15, API 35) and verified GitHub OSS evaluation (`docs/TECHNICAL_ARCHITECTURE.md`).
- Complete Drive asset inspection across all 17 supplied files (`docs/SUPPLIED_ASSET_INVENTORY.md`) and licensing ledger (`docs/ASSET_LICENSES.md`).
- Extracted & committed verified **CC0 1.0** Kenney Blaster Kit (19 GLB models + 19 Side PNG icons) and Quaternius Ultimate Gun Pack (55 OBJ/MTL weapons & accessories) with original `License.txt` files.
- Standalone GLSL ES 3.0 shaders (`shaders/camera/`, `shaders/weapon/`, `shaders/fx/`).
- Modular native Kotlin Android project (Gradle Kotlin DSL + `libs.versions.toml`):
  - `:app`, `:core-common`, `:core-theme`, `:core-game`, `:core-data`, `:core-camera`, `:core-vision`, `:core-tracking`, `:core-render`, `:core-audio`, `:core-network`, `:feature-lobby`, `:feature-blaster`, `:feature-hud`, `:feature-settings`.
- Implemented & unit-tested pure-Kotlin weapon catalog, Build Your Blaster modular stat calculator, DBNO/Revive/Recall & Healing survival state machine, 5-phase Safe Zone controller, offline QR pairing codec, and ENet-inspired UDP packet codec.
- Created living `docs/FEATURE_TRACKER.md`, `ROADMAP.md`, `ARCHITECTURE.md`, `ASSET_LICENSES.md`, and `CONTRIBUTING.md`.
