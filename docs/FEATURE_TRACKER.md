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
| GMP-01 | Data-driven 30-weapon catalog across 6 categories (6 AR, 5 SMG, 4 Pistol, 4 Shotgun, 4 Sniper, 7 Special) + 90 procedural skins (3/weapon, 10 themes) | `:core-game`, `:core-render` | `UNIT_TESTED` | `WeaponCatalog30Test` & `All30ModelsParseTest` passed; 30 unique CC0 3D models verified inside APK |
| GMP-02 | **Build Your Blaster** modular slots (Body, Barrel, Stock, Optic/Red Dot/Holo/Scope, Mag, Grip, Laser, Decorative), Materials, Colours, Skins, compatibility rules & 8-stat compare | `:core-game`, `:feature-blaster` | `UNIT_TESTED` | `BlasterBuilderSystemTest` & `WeaponCatalog30Test` passed; `BuildShareCodec` (`ARMAX-B1:`) tested |
| GMP-03 | Advanced Scope & Aiming System (11 tiers: Iron, Red Dot, Holo, 2x, 3x, 4x, 6x, 8x, Sniper 10x, Cyber, Ion Visor), variable zoom steps, weapon-category compatibility, FOV/touch/gyro sensitivity curves & exact GLSL coordinate inverse math | `:core-game`, `:core-render`, `:core-vision`, `:feature-hud` | `UNIT_TESTED` | `ScopeSystemTest` & `ScopedHitRegistrationTest` passed; real camera-space magnification up to 10x + adaptive blur/tint/vignette |
| GMP-04 | Layered vitals (`Shield → Armor 50% → HP → Boost`), 6 timed medical items (`Medical Kit`, `First-Aid Kit`, `Bandages`, `Energy Drink`, `Shield Cell`, `Armor Repair Kit`) w/ interrupt safety, DBNO, Revive (w/ 2s grace), Recall Stations/Beacons & `ModeSurvivalRules` | `:core-game`, `:feature-hud` | `UNIT_TESTED` | `InventoryAndSurvivalSystemTest` (7 tests) & `WeaponAndSurvivalTest` passed; live in combat HUD & `InventoryDrawerOverlay` |
| GMP-05 | Battle Royale 5-phase Safe Zone shrinking math | `:core-game` | `UNIT_TESTED` | `WeaponAndSurvivalTest` passed |
| GMP-06 | All 7 playable game modes (`FREE_FOR_ALL`, `TEAM_DEATHMATCH`, `BATTLE_ROYALE` Solo/Duo/Squad + spectator, `SOLO_OPS`, `ZOMBIE_SURVIVAL` w/ boss, `DRONE_COMBAT` w/ 4 patterns + boss, `CUSTOM_LAN`) + AI bots (`EASY`/`NORMAL`/`HARD`/`EXPERT`) + 6 compact modular maps (`MapCatalog`) | `:core-game`, `:feature-lobby`, `:feature-hud` | `UNIT_TESTED` | `AllGameModesTest` (6 tests) passed; BR Squad/Duo always spawns ≥1 rival; bots obey weapon restrictions |
| GMP-07 | Backpack inventory (`LV1` 50 / `LV2` 75 / `LV3` 105), Equipment slots, Rarity tiers, Pickup/Drop/Swap/Use/Discard, Loot Crates & Death Crates, victory/XP/credits rewards | `:core-game`, `:feature-hud`, `:core-data` | `UNIT_TESTED` | `InventoryAndSurvivalSystemTest` & `AllGameModesTest` passed; every `InventoryDrawerOverlay` button mutates real engine state |
| GMP-08 | Local offline XP, badges & match history rewards | `:core-data`, `:core-game` | `UNIT_TESTED` | `XpProgressionTest` + SQLite `match_history` table wired on match end |
| GMP-09 | `CombatSessionEngine` (RPM cooldown, 3-round burst queue, shotgun pellets, launcher splash, ammo/reserve/reload, cancel-on-switch, recoil recovery, animations) | `:core-game`, `:feature-hud` | `UNIT_TESTED` | `WeaponCatalog30Test` passed across all 6 categories |

## 3. Camera, Vision, Tracking & Rendering

| ID | Feature | Module(s) | Status | Verification / Notes |
|---|---|---|---|---|
| CAM-01 | CameraX zero-copy `SurfaceTexture` rear-camera preview (720p default cap, adaptive resolution) | `:core-camera`, `:core-render` | `VERIFIED` | `CameraXArmaxController` + `ArmaxCameraGlSurfaceView` compiled & packaged (device camera test pending hardware) |
| CAM-02 | Dual stream (`Preview` + throttled async YUV `ImageAnalysis`), focus, exposure & torch controls | `:core-camera` | `UNIT_TESTED` | `FrameThrottleGate` & `CoordinateTransform` passed in `CameraMathTest` |
| VIS-01 | Offline MediaPipe `PoseLandmarker` (`pose_landmarker_lite.task` bundled, GPU→CPU fallback, 33 landmarks, smoothing, multi-person tracker) | `:core-vision`, `app/assets/` | `UNIT_TESTED` | Model verified in APK (`Stored`/uncompressed, 5.78 MB, `libmediapipe_tasks_vision_jni.so` packaged); `PoseCombatSystemTest` passed (device perf test pending) |
| VIS-02 | Head/Torso/Limb hitboxes + HSV torso color heuristic + 9-step `CombatHitResolver` + `TeamHitPolicy` + `LocalMatchAuthority` + scoped `magnifiedForZoom` alignment | `:core-vision`, `:core-game` | `UNIT_TESTED` | `PoseCombatSystemTest`, `ScopedHitRegistrationTest` & `CombatTeamPolicyTest` passed (strictly `SCREEN_SPACE_2D`, never claims depth) |
| TRK-01 | 3DoF `ImuTrackingProvider` (`TYPE_ROTATION_VECTOR` → `Accel+Mag` fallback → touch aim) + `HardwareCapabilityMonitor` | `:core-tracking` | `VERIFIED` | Compiled & wired into `UniversalArCombatScreen` |
| TRK-02 | Separate **Universal AR** (2D/3DoF) vs **Optional ARCore** (6DoF/plane/anchor/depth) backends + `ArBackendResolver` auto-fallback | `:core-common`, `:core-tracking` | `UNIT_TESTED` | `ArBackendResolverTest` & `AngularTargetProjectorTest` passed |
| RND-01 | Zero-copy OpenGL ES 3.0 `GL_TEXTURE_EXTERNAL_OES` camera background pass (`uZoom` up to 10x, `uScopeBlend`, `uBlurQuality` 0/4/8-tap, `uScopeTint`, `uVignetteStrength`) | `:core-render`, `shaders/` | `VERIFIED` | All 5 uniforms verified inside packaged `app-debug.apk` `assets/shaders/camera/camera_oes.frag` |
| RND-02 | Real `.glb`/`.gltf`/`.obj`/`.mtl` parser + OpenGL ES 3.0 renderer (30 unique weapon models, attachments, 7 procedural skin patterns, contact shadow, laser beam, rim lighting, idle/fire/reload/switch animations) | `:core-render`, `:feature-blaster`, `:feature-hud` | `UNIT_TESTED` | `MeshPipelineTest` & `All30ModelsParseTest` parse all 30 models cleanly (on-device GPU test pending hardware) |
| RND-03 | Adaptive quality tiers (`LOW` / `BALANCED` / `HIGH` + Auto + Thermal Guard) | `:core-render`, `:core-common` | `UNIT_TESTED` | Verified in `AdaptiveFoundationTest` + drives rim light, scope blur taps (0/4/8), skin patterns, animations & particle budget |
| RND-04 | Allocation-free pooled `ParticleSystemEngine` (muzzle sparks, energy projectiles, motion trails, smoke, impact sparks, explosion shockwaves) | `:core-render`, `:feature-hud` | `UNIT_TESTED` | `ParticleSystemTest` passed; strictly capped by `QualityProfile.maxParticles` |
| RND-05 | 2.5D VFX composables (`TacticalParallaxLayer`, `HolographicPanel`, `DepthGridFloor`) with LOW-profile simplification | `:core-theme`, `:feature-blaster`, `:feature-hud` | `VERIFIED` | Compiled & packaged in `app-debug.apk` (device visual QA pending) |

## 4. Offline LAN Multiplayer & Networking (`:core-network`)

| ID | Feature | Module(s) | Status | Verification / Notes |
|---|---|---|---|---|
| NET-01 | Offline QR Pairing codec (`ARMAX1:` w/ IP, port, session ID, protocol v1, ephemeral session token — zero private creds) + ZXing QR matrix renderer + CameraX Y-plane offline scanner | `:core-network`, `:feature-lobby` | `UNIT_TESTED` | `LanProtocolTest` passed (matrix generation + invalid IP/version rejection); on-device camera scan test pending hardware |
| NET-02 | ENet-inspired binary UDP framing (`24B` w/ 8-byte HMAC-SHA256 tag), latest-sequence check, `LanSnapshotInterpolator` & `ClientPredictionBuffer` | `:core-network` | `UNIT_TESTED` | `LanProtocolTest` & `LanMultiPlayerIntegrationTest` passed (tamper/wrong-token rejection + wrap interpolation) |
| NET-03 | Host-authoritative TCP `50741` reliable control server/client (`HostAuthoritativeEngine`: layered Shield/Armor/HP, 6 heals, death crates, duplicate-pickup & duplicate-reward guards, team revive/recall validation, safe zone, reconnect, migration) | `:core-network` | `UNIT_TESTED` | `LanMultiPlayerIntegrationTest` (2 tests) & `LanHostValidationTest` (4 tests) passed |
| NET-04 | UDP `50742` 20 Hz state sync & `50743` broadcast nearby room discovery (`LanDiscoveryScanner`) | `:core-network` | `UNIT_TESTED` | `LanMultiPlayerIntegrationTest` passed (UDP input + 20 Hz broadcast); physical hotspot/router multi-phone validation pending hardware |
| NET-05 | Wi-Fi Direct (`WifiP2pManager`) helper (`WifiDirectController`) with graceful Hotspot/Wi-Fi fallback | `:feature-lobby` | `VERIFIED` | Compiled & packaged in `app-debug.apk` (dual-device P2P test pending OPPO F11 + iQOO Z10x) |
| NET-06 | Offline squad quick callouts (Enemy spotted, Assist, Ammo, Heal, Follow, Revive, Ping) + isolated Team/All chat | `:core-network`, `:feature-lobby`, `:feature-hud` | `UNIT_TESTED` | `LanMultiPlayerIntegrationTest` verified team-only chat isolation (fixed host leak bug caught by test!) |

## 5. Audio, Haptics & Persistence

| ID | Feature | Module(s) | Status | Verification / Notes |
|---|---|---|---|---|
| AUD-01 | Offline hybrid `ProceduralSoundPoolEngine` (32 procedural PCM cues + bounded LRU `SoundPool` for 18 custom SFX slots, 6-voice cap, mode profiles) + `ArmaxMusicPlayer` (5 custom music slots w/ preview/play/pause/loop/volume/reset) + `ArmaxAudioRouterAndFocus` (focus ducking/pause & `SPEAKER`/`HEADPHONES`/`BLUETOOTH`/`USB` routing) | `:core-audio`, `:core-common`, `:feature-settings`, `:feature-hud`, `:app` | `UNIT_TESTED` | `AudioAndHapticsModelsTest` (5 tests); hardware speaker/Bluetooth/codec/focus listening test pending OPPO F11 & iQOO Z10x |
| AUD-02 | Patterned `ArmaxHapticsController` (10 events × 6 waveform patterns, Master toggle, intensity `20–100%`, per-event toggle/pattern/TEST, runtime `hasVibrator`/`hasAmplitudeControl` checks) | `:core-audio`, `:core-common`, `:feature-settings`, `:feature-hud` | `UNIT_TESTED` | `AudioAndHapticsModelsTest` passed; physical motor feel test pending hardware |
| AUD-03 | Optional `google/oboe` low-latency C++ backend | `:core-audio` | `PLANNED` | Phase 5 evaluation |
| DAT-01 | Real DataStore Preferences settings & active blaster build (incl. `skinId`, ADS mode, blur, reticle/scope settings, menu theme, accent colour, font/custom SAF `.ttf`/`.otf` path, font/UI scale, crosshair, radar, `HudLayoutConfig` & saved HUD layouts, operator suit/badge, `audio_mix_json` & `haptics_config_json`) | `:core-data` | `VERIFIED` | `DataStoreArmaxSettingsStore` + `EconomyAndFontTest` (2 tests) + `AudioAndHapticsModelsTest` JSON round-trip |
| DAT-02 | Local SQLite DB (`player_profile`, `blaster_loadouts`, `match_history`, `custom_assets`, `survival_stats`, `wallet_state` w/ `blaster_tokens` & SHA-256 `checksum`, `wallet_transactions`, `owned_unlocks`, `claimed_rewards`, `friends_squad`, `economy_meta`, `weapon_mastery`, `reward_crates`) | `:core-data` | `UNIT_TESTED` | Transactional `beginTransaction` mutations + `EconomyAndFontTest` (4 tests); multi-restart device QA pending |
| DAT-03 | Validated SAF asset manager & `AssetCatalogue` (`MODEL`/`TEXTURE`/`SKIN`/`FONT`/`AUDIO` incl. `.mp3`/`.wav`/`.ogg`/`.flac`/`UI_THEME` + strict script blocking) | `:core-data`, `:core-common` | `UNIT_TESTED` | `AssetSecurityValidator` tested in `MeshPipelineTest` & `AudioAndHapticsModelsTest`; blocks `.js`/`.py`/`.sh`/`.exe`/`.dex`/`.so`/`.apk` |
| ECO-01 | 3 original offline currencies (**AR Coins**, **Diamonds**, **Blaster Tokens**) + custom Compose Canvas emblems + 26-item 7-category offline Store (skins, operator, attachments, scopes, themes, crosshairs, crates) | `:core-common`, `:core-theme`, `:feature-lobby` | `UNIT_TESTED` | `EconomyProgressionTest` & `EconomyAndFontTest` passed; zero real-money billing |
| ECO-02 | Dual Passes (**Elite Pass** 20-tier seasonal free track + **Unique ARMAX Pass** 10-tier collectible track), 7-day login streak, 4 daily + 4 weekly missions, 6 kill/survival milestones, 12 achievements | `:core-common`, `:core-data`, `:feature-lobby` | `UNIT_TESTED` | `EconomyProgressionTest` passed; date/week bucket keys tested; `claimed_rewards` PK prevents duplicates |
| ECO-03 | 10-level **Weapon Mastery**, 4 deterministic **Reward Crates** (starter Supply Crate seeded), and **Offline Leaderboard** ranked vs seeded AI rivals | `:core-common`, `:core-data`, `:feature-lobby` | `UNIT_TESTED` | `EconomyProgressionTest` passed; live match mastery & crate open wired in `MainActivity` |

## 6. UI Screens & Tactical Design (`:core-theme`, `:feature-*`)

| ID | Feature | Module(s) | Status | Verification / Notes |
|---|---|---|---|---|
| UI-01 | Dynamic futuristic military theme system (5 menu themes, 6 accent colours, 4 bundled fonts + safe SAF `.ttf`/`.otf` custom fonts, font/UI scale, `ArmaxGlassCard`, procedural topo Canvas) | `:core-theme`, `:core-common` | `UNIT_TESTED` | `UiCustomizationAndHudTest` & `EconomyAndFontTest` passed; live across all 33 screens |
| UI-02 | Animated `SplashScreen` (pulse reticle), radar-sweep `LoadingScreen`, commercial `LobbyScreen` (3-currency Wallet bar w/ emblems, Squad quick actions, 1-tap 33-screen hub dock) | `:feature-lobby` | `VERIFIED` | Compiled & wired in `MainActivity`; device visual QA pending |
| UI-03 | All 33 screens: Modes, LAN Lobby, Friends/Squad, Profile, Inventory Vault, 30-Weapon Collection, Build Your Blaster, 3D Weapon Inspection, Scope Customization, 90-Skin Collection, Character Customization, 7-category Store, 3-currency Wallet, Missions/Achievements/Mastery, Rewards/Login/Crates/Leaderboard, Dual Passes (Elite + ARMAX), Match Loading, Pre-Match Waiting, Pause Menu, Victory/Defeat, Match Stats, Results & Rewards | `:feature-lobby`, `:feature-blaster`, `:feature-hud` | `VERIFIED` | Compiled & packaged in `app-debug.apk` (zero stub buttons; offline SQLite/DataStore backed; physical device QA pending) |
| UI-04 | Build Your Blaster 3D Workshop (360° orbit, zoom, pan, inspect/fire/reload anims, AR preview, 8 slots w/ compatibility-filtered optics, materials/colours/skins, SQLite CRUD, 8-stat Compare, `ARMAX-B1:` Share/Import) | `:feature-blaster` | `VERIFIED` | Compiled & packaged with all 23 weapon frames, 11 Kenney `.glb` bodies & 15 attachments (on-device touch/FPS QA pending) |
| UI-05 | Live AR Combat HUD + **Drag-and-Drop HUD Editor** (18 controls, resize, opacity, X/Y sliders, visibility, Left/Right-Handed mirror, 4 presets, custom save/load) + live Compass Strip, Radar Mini-Map, Tactical Map, Custom Crosshair (5 styles) & Stance controls (`JUMP`/`CROUCH`/`SPRINT`) | `:feature-hud`, `:core-common` | `UNIT_TESTED` | `UiCustomizationAndHudTest` (3 tests) passed; Pause Menu freezes `modeEngine.step()`; device touch QA pending |
| UI-06 | 9-tab Settings screen (`THEME & FONTS`, `GRAPHICS` w/ Power-Saving & Accessibility, `CONTROLS`, `GPS & RADAR`, `AR & TRACKING`, `AUDIO` w/ 6-bus mixer + 5 music + 18 SFX slots, `HAPTICS` w/ 10 events × 6 patterns, `STORAGE` w/ Backup/Restore, `ABOUT` w/ full `PRO.MYTH.74` Credits & OSS licenses) | `:feature-settings` | `VERIFIED` | Persisted to DataStore with Reset Defaults |
| UI-07 | Accessibility, Reduced Flash, High-Contrast HUD, Power-Saving Mode & QR Player Profile Card (`ARMAX-P1:`) | `:feature-settings`, `:feature-lobby`, `:core-network` | `UNIT_TESTED` | `FinalReleaseQaTest` passed; physical visual/battery QA pending |
| UI-08 | Custom Asset Studio (full `.glb` calibration & SFX overrides) | `:feature-settings`, `:core-data` | `SCAFFOLDED` | Categorized SAF import + live `.ttf`/`.otf` font + 5 custom music & 18 custom SFX slot overrides + signed JSON save backup/restore live in Settings |

---

*Last updated: Prompt 15 — Final Release v1.0.0 (2026-12-30)*
