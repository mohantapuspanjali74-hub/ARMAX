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
| FND-07 | Modular Android Gradle KTS project (`minSdk 30`, `targetSdk 35`, Landscape) | All 15 modules | `VERIFIED` | `./gradlew :core-common:test :core-game:test :core-network:test` & `:app:assembleDebug` passed (device smoke test Phase 1) |

## 2. Core Gameplay & Blaster Builder (`:core-game`)

| ID | Feature | Module(s) | Status | Verification / Notes |
|---|---|---|---|---|
| GMP-01 | Weapon catalog & stat data models (AR, SMG, Pistol, Shotgun, Sniper, Blaster) | `:core-game` | `UNIT_TESTED` | Target: unit tests in `WeaponCatalogTest` |
| GMP-02 | **Build Your Blaster** modular slot math (Frame, Optic, Emitter, Grip, Laser, Cell) | `:core-game` | `UNIT_TESTED` | Target: unit tests in `BlasterBuilderTest` |
| GMP-03 | Scope zoom levels & recoil/ADS sensitivity math (Iron, Red Dot, 2x, 4x, 8x) | `:core-game` | `UNIT_TESTED` | Core stat calculation; camera zoom hook Phase 2 |
| GMP-04 | Damage, Armor, Healing (Bandage/Medkit/Boost), DBNO, Revive & Recall state machine | `:core-game` | `UNIT_TESTED` | Target: unit tests in `SurvivalStateMachineTest` |
| GMP-05 | Battle Royale 5-phase Safe Zone shrinking math | `:core-game` | `UNIT_TESTED` | Target: unit tests in `SafeZoneControllerTest` |
| GMP-06 | Game mode rules (Solo Ops, FFA, TDM, BR, Beacon Carrier, Outbreak Tag) | `:core-game` | `SCAFFOLDED` | Enum & rule descriptors created; runtime loop Phase 1–5 |
| GMP-07 | Loot & inventory capacity/auto-pickup caps | `:core-game` | `PLANNED` | Phase 5 |
| GMP-08 | Local offline XP, badges & match history rewards | `:core-data`, `:core-game` | `PLANNED` | Phase 3 |

## 3. Camera, Vision, Tracking & Rendering

| ID | Feature | Module(s) | Status | Verification / Notes |
|---|---|---|---|---|
| CAM-01 | CameraX zero-copy `SurfaceTexture` provider contract | `:core-camera` | `SCAFFOLDED` | Interface & lifecycle stub; live bind Phase 1 |
| CAM-02 | Dual stream (`Preview` + downscaled `ImageAnalysis` for AI) | `:core-camera` | `PLANNED` | Phase 1–2 |
| VIS-01 | MediaPipe `PoseLandmarker` offline wrapper (GPU→CPU fallback) | `:core-vision` | `SCAFFOLDED` | Contract + hit-zone mapper; `.task` bundle Phase 2 |
| VIS-02 | Head/Torso/Limb hit polygon classifier & HSV team-color check | `:core-vision` | `PLANNED` | Phase 2 |
| TRK-01 | 3DoF `SensorTrackingProvider` (`TYPE_ROTATION_VECTOR` → Accel+Mag fallback) | `:core-tracking` | `SCAFFOLDED` | Runtime provider interface + fallback math Phase 1 |
| TRK-02 | Optional `ArCoreTrackingProvider` (6DoF + Depth, never mandatory) | `:core-tracking` | `SCAFFOLDED` | Runtime availability seam; Phase 3 |
| RND-01 | OpenGL ES 3.0 `RenderEngine` + GLSL ES 3.0 shaders (`camera_oes`, `armax_lit`, `laser_beam`) | `:core-render`, `shaders/` | `SCAFFOLDED` | Standalone GLSL shaders created; live renderer loop Phase 1 |
| RND-02 | Lightweight `.glb` / `.obj` mesh loader for Kenney & Quaternius CC0 assets | `:core-render` | `PLANNED` | Phase 1 |
| RND-03 | Dynamic quality tiers (Eco / Balanced / High / Ultra + Thermal Guard) | `:core-render`, `:core-common` | `SCAFFOLDED` | `QualityProfile` enum ready; runtime hook Phase 1 |

## 4. Offline LAN Multiplayer & Networking (`:core-network`)

| ID | Feature | Module(s) | Status | Verification / Notes |
|---|---|---|---|---|
| NET-01 | Offline QR Pairing payload encoder/decoder (`kotlinx.serialization` + ZXing core) | `:core-network` | `UNIT_TESTED` | Target: `QrPairingCodecTest` |
| NET-02 | Binary/compact UDP packet header & sequence drop logic (ENet-inspired) | `:core-network` | `UNIT_TESTED` | Target: `LanPacketCodecTest` |
| NET-03 | TCP `50741` reliable control server/client | `:core-network` | `PLANNED` | Phase 4 |
| NET-04 | UDP `50742` 15–20 Hz state sync & `50743` subnet discovery | `:core-network` | `PLANNED` | Phase 4 |
| NET-05 | Wi-Fi Direct (`WifiP2pManager`) group helper & Low-Latency lock | `:core-network` | `PLANNED` | Phase 4 |
| NET-06 | Offline squad quick-callout pings | `:core-network`, `:feature-hud` | `PLANNED` | Phase 4 |

## 5. Audio, Haptics & Persistence

| ID | Feature | Module(s) | Status | Verification / Notes |
|---|---|---|---|---|
| AUD-01 | `SoundPool` low-latency SFX engine & BGM player contract | `:core-audio` | `SCAFFOLDED` | Interface ready; assets & playback Phase 1 |
| AUD-02 | Per-event `VibrationEffect` haptics controller | `:core-audio` | `SCAFFOLDED` | Toggleable contract ready; Phase 1 |
| AUD-03 | Optional `google/oboe` low-latency C++ backend | `:core-audio` | `PLANNED` | Phase 5 evaluation |
| DAT-01 | DataStore settings & HUD preset persistence | `:core-data` | `SCAFFOLDED` | Repository contract & default model |
| DAT-02 | Room DB schema (Profile, Loadouts, MatchHistory, CustomAssets) | `:core-data` | `PLANNED` | Phase 3 |

## 6. UI Screens & Tactical Design (`:core-theme`, `:feature-*`)

| ID | Feature | Module(s) | Status | Verification / Notes |
|---|---|---|---|---|
| UI-01 | Original ARMAX Tactical Dark + Crimson + Amber theme & procedural topo Canvas | `:core-theme` | `SCAFFOLDED` | Compose tokens & contour background |
| UI-02 | Landscape Main Lobby screen (mode list, squad slots, offline status, Deploy CTA) | `:feature-lobby` | `SCAFFOLDED` | Initial interactive Compose screen |
| UI-03 | Build Your Blaster / Loadout screen scaffold | `:feature-blaster` | `SCAFFOLDED` | Slot selector & live computed stats preview |
| UI-04 | In-match Tactical HUD overlay & Custom HUD Editor (2F/3F/4F Claw) | `:feature-hud` | `SCAFFOLDED` | HUD layout contract; live editor Phase 3 |
| UI-05 | 6-tab Settings screen (Graphics, Controls, AR & Tracking, Audio, Haptics, About) | `:feature-settings` | `SCAFFOLDED` | Interactive Compose tab & toggle scaffold |
| UI-06 | Safety reminder & Reduced Flash accessibility toggle | `:feature-settings`, `:app` | `PLANNED` | Phase 1 |
| UI-07 | Custom Asset Studio (SAF `.glb` / skin / SFX importer) | `:feature-settings`, `:core-data` | `PLANNED` | Phase 5 |

---

*Last updated: Prompt 1 (2026-12-29)*
