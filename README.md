# ARMAX

**Offline-first Android markerless AR FPS & LAN multiplayer game by `PRO.MYTH.74`.**

[![Platform](https://img.shields.io/badge/Platform-Android%2011%E2%80%9315%20(API%2030%E2%80%9335)-3DDC84?logo=android)](docs/TECHNICAL_ARCHITECTURE.md)
[![Orientation](https://img.shields.io/badge/Orientation-Landscape-FF3B47)](docs/TECHNICAL_ARCHITECTURE.md)
[![Offline](https://img.shields.io/badge/Internet-Not%20Required-2CE6D6)](docs/TECHNICAL_ARCHITECTURE.md)
[![ARCore](https://img.shields.io/badge/ARCore-Optional-F5B942)](docs/TECHNICAL_ARCHITECTURE.md)

---

## Overview

**ARMAX** (`com.promyth74.armax`) turns your Android phone into a tactical AR laser-tag & combat blaster with:

- **100% Offline Gameplay** — zero cloud servers, zero mandatory internet, zero ads.
- **Markerless AR FPS** — CameraX zero-copy background + MediaPipe Pose hit detection (Phase 2) + 3DoF IMU tracking (with accelerometer+magnetometer fallback for devices without a hardware gyroscope).
- **ARCore Strictly Optional** — runs on **OPPO F11** (Android 11, non-ARCore) and scales up on **iQOO Z10x** (Android 15, ARCore + Depth API optional).
- **Offline LAN Multiplayer** — Wi-Fi Direct / Portable Hotspot / local router using pure Kotlin TCP (`50741`) + UDP (`50742`) + subnet discovery (`50743`) + offline ZXing QR pairing.
- **Build Your Blaster** — modular Frame, Optic, Emitter/Barrel, Grip, Laser, and Cell slots powered by verified CC0 Kenney & Quaternius low-poly packs.
- **Battle Royale & Laser-Tag Modes** — Solo Ops, FFA, TDM, Battle Royale (5-phase shrinking Safe Zone, DBNO/Revive/Recall), Beacon Carrier (VIP), and Outbreak Tag.

---

## Documentation Hub

| Document | Purpose |
|---|---|
| [`docs/GAME_REFERENCE_ANALYSIS.md`](docs/GAME_REFERENCE_ANALYSIS.md) | Deep research into Light Wars AR, BGMI, Free Fire, Laser Tag & UI synthesis |
| [`docs/TECHNICAL_ARCHITECTURE.md`](docs/TECHNICAL_ARCHITECTURE.md) | Hardware profiles, GitHub repo evaluations, OpenGL ES 3.0 rendering decision & module architecture |
| [`docs/DEVELOPMENT_ROADMAP.md`](docs/DEVELOPMENT_ROADMAP.md) | Phased milestone plan (Phase 0 → Phase 5) |
| [`docs/FEATURE_TRACKER.md`](docs/FEATURE_TRACKER.md) | Live status of every feature (`PLANNED` → `SCAFFOLDED` → `UNIT_TESTED` → `VERIFIED`) |
| [`docs/SUPPLIED_ASSET_INVENTORY.md`](docs/SUPPLIED_ASSET_INVENTORY.md) | Exact catalogue of all 17 supplied Google Drive files |
| [`docs/ASSET_LICENSES.md`](docs/ASSET_LICENSES.md) | CC0 verified, quarantined & non-shippable asset ledger |
| [`ARCHITECTURE.md`](ARCHITECTURE.md) · [`ROADMAP.md`](ROADMAP.md) · [`CHANGELOG.md`](CHANGELOG.md) · [`CONTRIBUTING.md`](CONTRIBUTING.md) | Root repository quick-links |

---

## Module Structure

```
ARMAX/
├── app/                   # Landscape MainActivity, navigation host, optional ARCore manifest
├── core-common/           # Shared identity constants, GameMode, DeviceProfile, QualityProfile
├── core-theme/            # Tactical Dark + Crimson + Amber theme & procedural topo Canvas
├── core-game/             # Pure Kotlin weapons, Build Your Blaster math, survival/DBNO, Safe Zone
├── core-data/             # Offline DataStore/Room repository contracts
├── core-camera/           # CameraX zero-copy SurfaceTexture contract
├── core-vision/           # Offline MediaPipe Pose hit-zone contract
├── core-tracking/         # 3DoF IMU (+ Accel/Mag fallback) & optional ARCore seam
├── core-render/           # Primary OpenGL ES 3.0 renderer & GLSL shaders
├── core-audio/            # SoundPool SFX & VibrationEffect haptics contracts
├── core-network/          # Offline LAN protocol, UDP packet codec, ZXing QR pairing codec
├── feature-lobby/         # Landscape tactical main lobby screen
├── feature-blaster/       # Build Your Blaster modular workshop screen
├── feature-hud/           # In-match tactical HUD overlay scaffold
├── feature-settings/      # 6-tab Settings screen scaffold
├── assets/                # Verified CC0 Kenney GLBs/icons & Quaternius OBJ/MTL packs
├── shaders/               # Standalone GLSL ES 3.0 shaders
├── docs/                  # Deep research, architecture, roadmap, tracker, asset inventory
└── scripts/               # Repo & asset helper scripts
```

---

## Native Foundation Highlights (`0.2.0-native-foundation`)

- **Three Adaptive Performance Profiles (`LOW` / `BALANCED` / `HIGH`)** with live **Thermal Guard**, RAM/GPU/Camera2/Sensor probing, and automatic step-down on OPPO F11 / low-RAM or hot states.
- **Real Offline Persistence:** AndroidX DataStore Preferences (settings + active blaster build) + local SQLite database (`player_profile`, `blaster_loadouts`, `match_history`, `custom_assets`) + SAF custom asset manager.
- **On-Demand Permissions:** Zero startup prompts; Camera requested only on HUD/AR entry, API-scoped `NEARBY_WIFI_DEVICES`/`ACCESS_FINE_LOCATION` requested only on LAN lobby entry, modern SAF picker for storage.
- **Landscape Screen Flow:** `Splash → Loading (async init) → Main Menu → Game Modes / Build Your Blaster / Profile (+ hardware diagnostics & offline logs) / Settings / HUD Preview / LAN Lobby placeholder` with graceful error recovery & exit dialog.

---

## Camera & Universal AR Highlights (`0.3.0-camera-universal-ar`)

- **Zero-Copy CameraX + OpenGL ES 3.0:** Full-screen landscape rear camera feed rendered via `GL_TEXTURE_EXTERNAL_OES` with 720p default processing cap, frame throttling, focus/exposure/torch controls, and live digital scope zoom.
- **Explicit AR Backend Separation:** `AUTO` / `UNIVERSAL AR` (`2D SCREEN` / `3DoF CAM-REL` — zero fake depth claims) / `ENHANCED ARCORE` (optional `6DoF WORLD` seam with instant fallback).
- **Live AR Combat HUD:** Dynamic crosshair, weapon sway/recoil, hit markers, directional edge arrows, muzzle flash (Reduced Flash safe), target brackets, damage vignette, and touch-aim fallback.

---

## Markerless Pose & Hit Registration (`0.4.0-markerless-pose-combat`)

- **100% Offline MediaPipe Pose:** Bundles `pose_landmarker_lite.task` (float16, 5.78 MB, Apache-2.0) directly inside the APK (`noCompress += "task"`), with `RunningMode.LIVE_STREAM` and automatic GPU→CPU delegate fallback.
- **33 Landmarks & Screen-Space Hitboxes:** Head/Torso/Limb region estimation, EMA smoothing, multi-person ID tracking, 9-step hit registration, explicit-first team policy + optional HSV torso heuristic (never raw RGB), friendly fire toggle, and elimination alerts. Strictly labeled `SCREEN_SPACE_2D` (never claims metric world depth).

---

## 3D Engine, Meshy & Asset Pipeline (`0.5.0-3d-asset-pipeline`)

- **Real OpenGL ES 3.0 3D Rendering:** Pure-Kotlin `.glb`/`.gltf`/`.obj`/`.mtl` loader (`MeshPipeline.kt`) powering both the drag-to-orbit **Build Your Blaster** turntable (`ArmaxBlaster3dSurfaceView`) and a single-context first-person 3D blaster overlay directly over the CameraX OES feed (`ArmaxCameraGlRenderer`).
- **CC0 3D Asset Bundle:** Ships Kenney Blaster Kit `.glb` frames/targets/clips/projectiles and 8 Quaternius `.obj`/`.mtl` weapon attachments (`Scope`, `Silencer`, `Grip`, `Flashlight`) directly inside `app/src/main/assets/models/`.
- **Meshy Source-Only Pipeline:** Documented in [`docs/MESHY_AND_ASSET_PIPELINE.md`](docs/MESHY_AND_ASSET_PIPELINE.md) with mandatory 9-step post-processing checklist and LOD budgets (`LOD0` 30k / `LOD1` 15k / `LOD2` 6k).
- **2.5D FX & Pooled Particles:** Allocation-free `ParticleSystemEngine` (sparks, energy projectiles, motion trails, smoke, shockwaves) capped by `QualityProfile.maxParticles`, plus `TacticalParallaxLayer`, `HolographicPanel`, and `DepthGridFloor`.
- **Validated SAF `AssetCatalogue`:** Supports future `.glb`/`.gltf`/`.obj`, textures (including `.ktx2` seam), skins, fonts, audio, and UI theme JSONs via Storage Access Framework — blocks executable/script files and **never executes imported scripts**.

---

## Complete Weapon & Combat System (`0.6.0-weapon-combat-system`)

- **30 Unique Data-Driven Weapons:** 6 Assault Rifles (`AR-01`..`AR-06`), 5 SMGs, 4 Pistols, 4 Shotguns, 4 Snipers, and 7 Special/Sci-Fi blasters (incl. RPG-inspired launcher, Energy, Plasma, Laser Cannon, Rail Blaster, Heavy Blaster, Arc Carbine) — **every weapon has its own unique CC0 3D model** (`23` Quaternius `.obj`/`.mtl` + `7` Kenney `.glb`).
- **90 Procedural Weapon Skins (3 per Weapon, 10 Themes):** `Neon Cyber`, `Holographic`, `Arctic`, `Lava`, `Military`, `Golden`, `Shadow`, `Plasma`, `Retro`, and `Legendary` rendered live via GLSL ES 3.0 pattern shaders (`armax_lit.frag`).
- **Full Combat Mechanics (`CombatSessionEngine`):** Primary/secondary switching, RPM fire-rate gating, 3-round burst queues, multi-pellet shotguns, AoE launcher splash, mag + reserve ammo, timed reload (canceled on switch), recoil accumulation/recovery, idle/fire/reload/switch animations, and virtual survival Death & Respawn integration.
- **Offline Synthesized SFX (`ProceduralSoundPoolEngine`):** Distinct in-memory PCM sound effects for every weapon class, reload, switch, dry-fire, hit, headshot, and elimination — zero external copyrighted audio.

---

## Build Your Blaster — 3D Weapon Workshop (`0.7.0-build-your-blaster`)

- **Light Wars AR Research:** Documented in [`docs/BUILD_YOUR_BLASTER_RESEARCH.md`](docs/BUILD_YOUR_BLASTER_RESEARCH.md) — own-once modularity, strict cosmetic vs. mechanical balance, one-change stat diffing, and instant AR transition.
- **Interactive 3D Workbench:** **360° orbit**, **pinch/button zoom (`0.55x–3.2x`)**, **pan mode / 2-finger pan**, **reset view**, **animated `INSPECT`**, **`FIRE` / `RELOAD` animations**, and one-tap **`AR PREVIEW`**.
- **9 Real Modular Systems:** Swap `BODY` shell (`blaster{C,D,G,L}.glb`), `BARREL` (`Silencer_{1,2,3,long,Short}.obj`), `STOCK` (`Stock.obj`), `OPTIC` (Red Dot / Holo 2x / 4x / 8x), `MAG` (`clipA.glb`), `GRIP` (`Grip.obj`), `LASER` (`Flashlight.obj` + beam), and `DECOR` (`Bayonet`/`Bayonet_2`/`Bipod`/`Tripod`/`foamBulletB.glb`), plus **6 Materials**, **8 Colour Swatches**, and **90 Skins**.
- **Offline Build CRUD & Sharing:** Save, Rename, Duplicate, Delete, Equip, Compare (8 balanced stats with signed `+`/`−` deltas), Reset, and Export/Import offline `ARMAX-B1:` codes via SQLite & Android Share Sheet.

---

## Advanced Scope & Aiming System (`0.8.0-advanced-scope-system`)

- **11 Real Scopes & Optics:** `Iron`, `Red Dot` (1.25x), `Holographic` (1.5x), `2x`, `3x`, `4x`, `6x` variable (3–6x), `8x` variable (4–8x), `Apex 10x Sniper` variable (5–10x), `ARX Cyber Optic` (1.5–4.5x), and `Ion Visor` (2–6x) with weapon-category compatibility enforcement (`computeEffectiveStats` + workshop filter).
- **Camera-Space Magnification & Adaptive Blur:** Zero-copy GLES 3.0 `camera_oes.frag` crop magnification up to `10x` with `uBlurQuality` (`0` OFF on `LOW`/OPPO F11, `1` 4-tap on `BALANCED`, `2` 8-tap on `HIGH`/iQOO Z10x), inner glass tint, and optical tube vignette.
- **Custom Reticles, Skins & Controls:** 6 reticle styles (`DOT`, `CROSS`, `CHEVRON`, `RING_DOT`, `MIL_DOT`, `CYBER_HEX`), 6 colours, size & brightness sliders, 6 housing skins, `TAP`/`HOLD`/`HYBRID` ADS modes, variable zoom stepper pill, `SCOPE_IN`/`SCOPE_OUT`/`SCOPE_ZOOM_TICK` PCM audio, and per-scope sensitivity curves persisted in DataStore.
- **Exact Scoped Hit Registration:** `TrackedPersonPose.magnifiedForZoom()` aligns MediaPipe pose skeletons, hitboxes, and `CombatHitResolver.resolveShot()` with the exact GLSL camera magnification crop.

---

## Offline LAN Multiplayer (`0.9.0-offline-lan-multiplayer`)

- **3 Offline Connection Modes:** Shared Mobile Hotspot, existing Wi-Fi router, and best-effort Android **Wi-Fi Direct** (`WifiP2pManager`) — zero internet, zero cloud matchmaking, zero signaling servers.
- **Host-Authoritative TCP + UDP:** Reliable TCP `50741` control channel + compact ENet-inspired 20 Hz UDP `50742` state sync + UDP `50743` broadcast discovery, secured with ephemeral **HMAC-SHA256** session tags, sequence ordering, `LanSnapshotInterpolator`, `ClientPredictionBuffer`, reconnect tokens, and deterministic **host migration**. Host never trusts client-declared damage or kills.
- **QR Pairing & Lobby UI:** Generate and scan `ARMAX1:` QR codes offline (ZXing `QRCodeWriter` + CameraX Y-plane `MultiFormatReader`, zero private credentials), configurable 2–8 player cap, Ready/Team/Kick/Lock/Start controls, Manual IP connect, and live player ping/status.
- **Squad Comms:** Team/All chat plus quick callouts (`Enemy spotted`, `Need assist`, `Need ammo`, `Need heal`, `Follow me`, `Revive`, `Tactical ping`) integrated inside both the LAN Lobby and `LanCombatOverlay`.

---

## All Game Modes, AI Bots & Modular Maps (`0.10.0-all-game-modes`)

- **7 Playable Game Modes:** `Free For All`, `Team Deathmatch` (Red vs Blue, balancing, FF block, MVP), `Battle Royale` (compact map, Solo/Duo/Squad, drop phase, loot, 5-phase safe zone, spectator mode), `Solo Survival`, `Zombie Survival` (`WALKER`/`RUNNER`/`BRUTE`/`JUGGERNAUT` boss), `Drone Combat` (4 flying movement patterns + `VALKYRIE` boss), and `Private Custom Match` (full rule customization).
- **AI Bot Parity (`EASY`/`NORMAL`/`HARD`/`EXPERT`):** Bots use real `WeaponCatalog` weapons and strictly obey the exact same weapon restrictions, damage, and team rules as human players.
- **6 Compact Modular Arenas (`MapCatalog`):** `Cyber Bunker` (Indoor), `Outpost Yard` (Outdoor), `Tactical Range` (Training), `Quarantine Lab` (Zombie), `Sky Deck` (Drone), and `Ashford Sector` (120×120m Battle Royale) with spawns, loot, cover, boundaries, and environment FX (`Night Ops`, `Fog`, `Dust Storm`, `Cyber Haze`).

---

## Inventory, Healing, Revive & Survival (`0.11.0-inventory-survival`)

- **Layered Vitals & 6 Timed Medical Items:** `Shield → Armor (50%) → HP → Boost` damage model with `Medical Kit`, `First-Aid Kit`, `Bandages`, `Energy Drink`, `Shield Cell`, and `Armor Repair Kit` — channeled with live progress bars, damage/cancel interruption safety (never consumed unless completed), and passive Boost HP regen.
- **Interactive Backpack & Crates (`InventoryDrawerOverlay`):** `LV1` (`50`), `LV2` (`75`), and `LV3` (`105`) backpacks, Helmet/Vest/Beacon equipment slots, primary/secondary weapon swap, rarity tiers (`COMMON`..`LEGENDARY`), working `Pickup`/`Drop`/`Use`/`Discard`, Battle Royale `LOOT_CRATE`s, and enemy/player `DEATH_CRATE`s.
- **DBNO, Revive & Recall (`ModeSurvivalRules`):** Squad-mode `DBNO` bleed-out, `5.0s` teammate revive (interruptible by damage + `2.0s` post-revive grace), arena **Recall Stations** with cooldowns/charges, and Battle Royale **Recall Beacons**.
- **Host-Authoritative Security & Persistence:** `HostAuthoritativeEngine` rejects duplicate pickups, duplicate death-crate claims, duplicate match rewards, invalid heals, and cross-team revives/recalls. Offline SQLite `survival_stats` records `meds_used`, `revives_completed`, `recalls_used`, and `crates_looted`.

---

## Premium UI, HUD Editor & Customization (`0.12.0-premium-ui`)

- **33 Complete Screens:** Splash, animated Loading, Main Lobby (Wallet & quick-hub dock), Game Modes, Multiplayer Lobby, Friends & Squad, Profile, Inventory Vault, 30-Weapon Collection, Build Your Blaster, 3D Weapon Inspection, Scope Customization, 90-Skin Collection, Character Customization, offline Store, Currency Wallet, Missions, Rewards, 20-Tier Battle Pass, 9-Tab Settings (Audio, Graphics, Controls, Theme & Fonts, GPS & Radar, AR, Haptics, Storage, About), HUD Editor, Match Loading, Pre-Match Waiting, In-Match HUD, Pause Menu, Victory, Defeat, Match Stats, and Results & Rewards.
- **Themes, Fonts & Scaling:** 5 menu themes, 6 accent colours, 4 bundled font presets + safe SAF `.ttf`/`.otf` custom font import, Font Size (`0.85x–1.25x`), UI Scale (`0.85x–1.15x`), and 5-style custom crosshairs.
- **Drag-and-Drop HUD Editor:** Configure all **18 live controls** (`FIRE`, `ADS`, `RELOAD`, `SWAP`, `JUMP`, `CROUCH`, `SPRINT`, `HEAL`, `BAG`, `MAP`, `RADAR`, `HP`, `SHD`, `AMMO`, `FEED`, `SCORE`, `TIMER`, `COMPASS`) with drag/drop, resize, transparency, Left/Right-Handed mirror, 4 presets, custom named layout saves, and restore defaults.

---

## Audio, Music Import & Haptics (`0.13.0-audio-music-haptics`)

- **Offline SAF Audio Import:** Import your own **MP3, WAV, OGG, and FLAC** (where device codec supported) through Android Storage Access Framework — stored in app-private storage with strict script blocking and automatic fallback to built-in procedural PCM if a file is missing or unsupported.
- **6-Bus Mixer & Mode Profiles:** Master, Music, Combat SFX, UI, Weapon, Environment, and per-event volume sliders plus automatic `ModeAudioProfiles` tuning for Battle Royale, Zombie Survival, Drone Combat, TDM, FFA, Solo Ops, and Custom LAN.
- **5 Custom Music Slots:** `Main Menu`, `Lobby`, `Match BGM`, `Victory`, and `Defeat` with Import/Replace, Play/Preview, Pause, Loop toggle, Slot Volume, and Reset — route-synced in `MainActivity` with `AudioFocusRequest` ducking/pause and live `AudioDeviceCallback` output badge (`SPEAKER`, `HEADPHONES`, `BLUETOOTH`, `USB AUDIO`).
- **18 Custom SFX Slots & Overlap Cap:** Hybrid `ProceduralSoundPoolEngine` (`32` synthesized PCM cues + bounded `16`-sample LRU `SoundPool` and `6`-voice overlap cap).
- **10-Event Patterned Haptics:** `Weapon Fire`, `Hit Confirm`, `Critical Hit`, `Take Damage`, `Explosion`, `Reload Complete`, `UI Button`, `Victory`, `Defeat`, and `Countdown` with Master toggle, Intensity (`20%–100%`), 6 waveform patterns, `TEST` button, and runtime vibrator/amplitude detection.

---

## Economy, Currency & Progression (`0.14.0-economy-progression`)

- **3 Original Offline Currencies (Zero Real Money):** **AR Coins (`ARC`)**, **Diamonds (`DMD`)**, and **Blaster Tokens (`BTK`)** rendered with custom Compose Canvas vector emblems.
- **Dual Passes:** **Elite Pass** (20-tier seasonal free track driven by XP) and **Unique ARMAX Pass** (10-tier collectible track driven by Pass Points with exclusive unlocks).
- **Full Progression Loop:** Player Level/XP, **10-level Weapon Mastery**, **7-day Login Streak**, **Daily & Weekly Missions**, **6 Kill/Survival Milestones**, **12 Achievements**, **4 Reward Crates** (`AR Supply`, `Blaster Core`, `Diamond Vault`, `Apex Mythic`), and **Offline Leaderboard** vs AI rivals.
- **Transactional Local Store & Integrity:** **26 Store items across 7 categories** (skins, operator suits, attachments, scopes, UI themes, crosshairs, crates). All mutations run inside SQLite transactions with negative-balance/overflow guards, duplicate-claim protection, and SHA-256 save integrity checksums.

---

## Final Release (`v1.0.0` — `versionCode 15`)

- **New in v1.0.0:** Signed JSON **Local Save Backup & Restore**, offline **QR Player Profile Card (`ARMAX-P1:`)**, **Power-Saving Mode** (forces `LOW` 30 FPS), **High-Contrast Accessibility HUD**, full **`PRO.MYTH.74` Credits & OSS Licenses**, `app/proguard-rules.pro`, and optional env-based release signing (`ARMAX_KEYSTORE_*`).
- **Release Docs:** [`docs/INSTALLATION_AND_BUILD_GUIDE.md`](docs/INSTALLATION_AND_BUILD_GUIDE.md) · [`docs/FEATURE_COMPLETION_AND_QA_REPORT.md`](docs/FEATURE_COMPLETION_AND_QA_REPORT.md) · [`docs/ECONOMY_AND_PROGRESSION.md`](docs/ECONOMY_AND_PROGRESSION.md) · [`docs/AUDIO_MUSIC_AND_HAPTICS.md`](docs/AUDIO_MUSIC_AND_HAPTICS.md) · [`docs/UI_AND_CUSTOMIZATION_SYSTEM.md`](docs/UI_AND_CUSTOMIZATION_SYSTEM.md)
- **Verified Outputs:** **26 test classes / 83 tests / 0 failures**, `ARMAX-v1.0.0-debug.apk` (`121,022,770` B), `ARMAX-v1.0.0-release-unsigned.apk` (`102,928,111` B).

---

## Build & Test (Developer Setup)

Requires **JDK 21** and **Android SDK API 35** (`ANDROID_HOME` configured):

```bash
# Run all unit tests
./gradlew --no-daemon :core-common:test :core-game:test :core-network:test testDebugUnitTest

# Assemble debug & release APKs
./gradlew --no-daemon :app:assembleDebug :app:assembleRelease
```

*Created and maintained by **PRO.MYTH.74**.*
