# ARMAX — Development Roadmap

> **Developer:** PRO.MYTH.74  
> **Strategy:** Milestone-driven, build-and-test at every phase, reversible Git commits on `main` / feature branches. Never claim a feature complete until implemented and verified.

---

## Phase 0 — Foundation & Deep Research *(CURRENT — Prompt 1)*
- [x] Research Light Wars AR, BGMI, Free Fire, Laser Tag games.
- [x] Inspect supplied Google Drive assets (17 files) and license status.
- [x] Verify candidate GitHub repositories & licenses.
- [x] Select primary rendering architecture (Direct OpenGL ES 3.0 + CameraX OES + Compose UI).
- [x] Create & initialize `mohantapuspanjali74-hub/ARMAX` repository.
- [x] Write core documentation suite (`docs/*` + root README/ARCHITECTURE/ROADMAP/CHANGELOG/ASSET_LICENSES/CONTRIBUTING).
- [x] Scaffold modular native Kotlin Android project (Gradle Kotlin DSL + version catalog).
- [x] Implement core domain models, weapon & Build Your Blaster stat engine, LAN QR/packet codec, GLES 3.0 shader assets, tactical theme, and Lobby/Blaster/Settings/HUD scaffolds.
- [x] Verify JVM unit tests and Android compilation (where Maven/network allows).

## Phase 1 — Vertical Slice: Live Camera + GLES 3.0 Blaster + 3DoF Aim
- [ ] Bind CameraX `Preview` → `SurfaceTexture` → `GL_TEXTURE_EXTERNAL_OES` zero-copy background pass.
- [ ] Implement lightweight `.glb` (glTF 2.0) / `.obj` parser in `:core-render` to load **CC0 Kenney Blaster Kit** (`blasterA.glb`, `blasterE.glb`, `blasterK.glb`) + **Quaternius accessories** (`Scope_1.obj`, `Silencer_1.obj`, `Grip.obj`).
- [ ] Hook `SensorTrackingProvider` (`TYPE_ROTATION_VECTOR` → Accel+Mag fallback for OPPO F11) to view-model sway and 360° Solo Drone target arena.
- [ ] Wire `SoundPool` gunfire/reload SFX + `VibrationEffect` haptics + muzzle flash shader.
- [ ] Add safety reminder gate & Reduced Flash accessibility toggle.
- [ ] Benchmark frame time & memory on **OPPO F11** (Eco) and **iQOO Z10x** (High/Ultra).

## Phase 2 — Markerless Hit Detection & Solo Ops
- [ ] Bundle MediaPipe `pose_landmarker_lite.task` locally in `app/src/main/assets/models/`.
- [ ] Wire `ImageAnalysis` (downscaled YUV) → MediaPipe `PoseLandmarker` (GPU→CPU fallback).
- [ ] Map Head / Torso / Limb hit polygons + HSV median torso color sampling for TDM team filter.
- [ ] Build **Solo Ops Mode:** 360° escalating drone waves, weak points, boss wave every 3rd wave, scoring & local XP.
- [ ] Implement **Scope Overlay & Ballistics:** Iron Sight, Red Dot, 2x, 4x, 8x reticle + digital zoom + independent ADS/Gyro sensitivity sliders.

## Phase 3 — Build Your Blaster, Loadouts, HUD Editor & Persistence
- [ ] Persist `PlayerProfile`, `BlasterLoadout`, `MatchHistory`, and custom HUD layouts in Room + DataStore.
- [ ] Full **Build Your Blaster** workshop UI with live 3D rotating preview + 6 modular slots (Frame, Optic, Emitter/Barrel, Grip, Laser, Cell).
- [ ] Interactive **Custom HUD Editor** (drag, resize 50–180%, opacity 20–100%) across 3 presets (`2-Finger`, `3-Finger Claw`, `4-Finger Claw`) with Undo/Reset.
- [ ] Complete 6-tab Settings screen (Graphics + Thermal Guard, Controls, AR & Tracking, Audio, Haptics, About).
- [ ] Integrate **optional ARCore** (`ArCoreTrackingProvider`) behind runtime availability check (zero blocking on non-ARCore devices).

## Phase 4 — Offline LAN Multiplayer & QR Pairing
- [ ] Implement TCP `50741` control channel + UDP `50742` 15–20 Hz real-time state sync with ENet-inspired sequence/ack handling.
- [ ] Implement UDP subnet discovery (`50743`) + **Wi-Fi Direct (`WifiP2pManager`)** peer group helper.
- [ ] Offline **QR Host & Join** using ZXing Core + CameraX `ImageAnalysis` (zero internet).
- [ ] **FFA Mode (2–8P)** and **Team Deathmatch Mode (Red vs Blue)** with HSV friendly-fire shield & quick-callout pings (`Enemy`, `Loot`, `Revive`, `Push`, `Hold`).

## Phase 5 — Battle Royale Survival, Audio Polish & Custom Asset Studio
- [ ] **Battle Royale Mode:** 5-phase shrinking Safe Zone, blue-zone tick damage, offline supply crates/loot pickups, Healing Wheel (Bandage, Medkit, Energy Drink), **DBNO 30s bleed-out, 5s Hold Revive, Recall Beacon**.
- [ ] Laser-tag party modes: **Beacon Carrier (VIP)** & **Outbreak Tag (Infection)**.
- [ ] Evaluate **Google Oboe** audio upgrade if `SoundPool` shows jitter on rapid SMG bursts.
- [ ] Add **Audio Integration** using cleared/verified SFX pack (only after license sign-off) or original synthesized/CC0 SFX.
- [ ] Finalize **Custom Asset Studio** (SAF import for user `.glb` models, skins, loading wallpapers, SFX overrides).
- [ ] Release QA pass on OPPO F11 (Android 11) and iQOO Z10x (Android 15), thermal stress test (30 min), signed release APK.
