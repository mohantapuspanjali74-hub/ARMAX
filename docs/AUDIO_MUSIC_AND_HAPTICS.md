# ARMAX — Audio, Music Import & Haptics Architecture (`0.13.0-audio-music-haptics`)

**Developer:** `PRO.MYTH.74`  
**Target Devices:** OPPO F11 (Android 11 / API 30 floor) & iQOO Z10x (Android 15 / API 35 high)  
**Offline-First Guarantee:** Zero network audio streaming, zero cloud codecs, zero legacy storage permissions, and zero script execution.

## 1. Supported Audio Import Formats (SAF)
All custom audio imports use Android's **Storage Access Framework (`ActivityResultContracts.OpenDocument`)** and pass through `AssetSecurityValidator` and `ArmaxAssetManager.importFromSafUri(uri, "audio")` before being copied into app-private storage (`filesDir/custom_assets/audio/audio/`):

| Format | Extension | Support & Fallback Policy |
|---|---|---|
| MP3 | `.mp3` | Supported natively on Android 11–15 |
| WAV | `.wav` | Supported natively (recommended for low-latency SFX) |
| OGG Vorbis | `.ogg` | Supported natively (recommended for looping BGM) |
| FLAC | `.flac` | Allowed via SAF with a codec warning; falls back safely to built-in procedural PCM (or silent standby for BGM) if a device codec rejects playback |

Executable/script extensions (`.js`, `.py`, `.sh`, `.exe`, `.dex`, `.so`, `.apk`, `.lua`) are strictly rejected before reading stream bytes.

## 2. 6-Bus Offline Audio Mixer & Game-Mode Profiles
`AudioMixConfig` (persisted via DataStore JSON key `audio_mix_json`) manages:
- **Master Volume** (`0–100%`)
- **Music Volume** (`0–100%`)
- **Combat SFX Volume** (`0–100%`)
- **UI Volume** (`0–100%`)
- **Weapon Volume** (`0–100%`)
- **Environment Volume** (`0–100%`)
- **Per-Event Volume** for all 18 SFX slots

Mode-specific balancing is provided by `ModeAudioProfiles.forMode(GameMode)`:
- **Battle Royale:** Lower BGM (`0.70x`), boosted environmental/footstep cues (`1.25x`).
- **Zombie Survival:** Ambient tension (`1.20x` env), heavier weapon pitch (`0.92x`).
- **Drone Combat:** Crisp energy/drone focus (`1.15x` env, `1.06x` weapon pitch).
- **TDM / FFA / Solo Ops / Custom LAN:** Competitive balanced mixes.

## 3. Custom Music System (5 Slots)
Managed by `ArmaxMusicPlayer` (`MediaPlayer` with `USAGE_GAME` / `CONTENT_TYPE_MUSIC`):
1. `MAIN_MENU` (default loop: ON)
2. `LOBBY` (default loop: ON — active on LAN Lobby, Match Loading, Pre-Match Waiting)
3. `MATCH_BGM` (default loop: ON — active in combat)
4. `VICTORY` (default loop: OFF — triggered on win outcome)
5. `DEFEAT` (default loop: OFF — triggered on loss outcome)

Each slot supports **Import / Replace, Play / Preview, Pause, Loop toggle, Slot Volume, and Reset**.

## 4. Custom SFX System (18 Slots) & Overlap Protection
`ProceduralSoundPoolEngine` combines procedural PCM fallback synthesis (`AudioTrack.MODE_STATIC`, 22.05 kHz mono) with a bounded LRU `SoundPool` for imported custom SFX:
- **Voice Overlap Cap:** `MAX_CONCURRENT_SFX = 6` (`AtomicInteger` gate + fixed 3-thread SFX pool).
- **Memory Cache Cap:** `MAX_CACHED_CUSTOM_SFX = 16` (LRU automatically calls `SoundPool.unload(...)` on eviction).
- **Automatic Fallback:** On first async load or if a custom file is missing/corrupt/unsupported, playback immediately falls back to procedural PCM so combat never suffers silent gaps or crashes.

Slots (18): `WEAPON_FIRE`, `RELOAD`, `WEAPON_SWITCH`, `HIT_MARKER`, `HEADSHOT`, `KILL_NOTIFY`, `FOOTSTEPS`, `ENEMY_SOUND`, `ZOMBIE_SOUND`, `DRONE_SOUND`, `EXPLOSION`, `UI_INTERACTION`, `COUNTDOWN`, `MATCH_START`, `MATCH_END`, `HEALING`, `REVIVING`, `ITEM_PICKUP`.

## 5. Audio Focus & Headphone / Bluetooth Routing
`ArmaxAudioRouterAndFocus`:
- Requests `AudioFocusRequest` (`AUDIOFOCUS_GAIN`) on start/resume; pauses BGM on transient/permanent loss, ducks BGM to `25%` on `AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK`, and resumes cleanly on `AUDIOFOCUS_GAIN` / `onResume()`.
- Registers `AudioDeviceCallback` and surfaces the live output route badge (`SPEAKER`, `HEADPHONES`, `BLUETOOTH`, `USB AUDIO`) in **Settings → Audio**.
- Releases `MediaPlayer`, `SoundPool`, `AudioDeviceCallback`, and audio focus cleanly in `MainActivity.onDestroy()` / `DisposableEffect`.

## 6. Patterned Haptics Controller (10 Events × 6 Patterns)
Uses declared `android.permission.VIBRATE` and probes `Vibrator.hasVibrator()` + `hasAmplitudeControl()` at runtime (safe fallback to timing-only waveforms on hardware without amplitude scaling):
- **Events (10):** `WEAPON_FIRE`, `HIT_CONFIRM`, `CRITICAL_HIT`, `TAKE_DAMAGE`, `EXPLOSION`, `RELOAD_COMPLETE`, `UI_BUTTON`, `VICTORY`, `DEFEAT`, `COUNTDOWN`.
- **Patterns (6):** `CRISP`, `HEAVY`, `DOUBLE_TAP`, `RHYTHMIC`, `HEARTBEAT`, `FANFARE`.
- **Controls:** Master toggle, Global Intensity (`20%–100%`), per-event ON/OFF toggle, per-event pattern picker, `TEST` button, and Reset.
- **Persistence:** Stored in DataStore JSON key `haptics_config_json`.

## 7. Verification Scope
- **Verified in headless VM:** Pure-Kotlin unit tests in `AudioAndHapticsModelsTest` (5 music slots, 18 SFX slots, 6-bus math, mode profiles, clamping, JSON round-trip, 10 haptic events × 6 patterns, SAF `.mp3`/`.wav`/`.ogg`/`.flac` validation & script blocking), full multi-module Gradle build, and debug APK packaging.
- **Pending physical device hardware testing (OPPO F11 & iQOO Z10x):** Real speaker/Bluetooth/wired headset routing transitions, phone-call audio focus interruptions, vendor FLAC codec decoding, and tactile motor feel/amplitude scaling.
