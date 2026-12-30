# Changelog

All notable changes to **ARMAX** by `PRO.MYTH.74` are recorded here.

## [1.0.0] — 2026-12-30 (Prompt 15 — Final Integration & Release)

### Added
- **Local Save Backup & Restore (`ArmaxLocalDatabase.exportBackupJson` / `restoreBackupJson`):** Signed SHA-256 JSON backup/restore covering profile, XP, 3-currency wallet, pass points, login streak, survival stats, owned unlocks, claimed rewards, reward crates, and weapon mastery inside one atomic SQLite transaction. Wired in **Settings → Storage**.
- **QR-Based Player Profile (`ProfileQrCodec`, `ProfileScreen`):** Offline ZXing QR operator card (`ARMAX-P1:callsign|level|xp|kills|wins`) with zero private credentials.
- **Power-Saving Mode & Accessibility (`ArmaxSettings`, `SettingsScreen`):** Added `powerSavingMode` (locks quality to `LOW` 30 FPS to extend OPPO F11 battery life) and `highContrastHud` toggle in **Settings → Graphics**.
- **Full Credits & Open-Source Attribution (`SettingsTab.ABOUT`):** Prominent `ARMAX` / `Developed by PRO.MYTH.74` / `v1.0.0 (build 15)` branding and CC0/Apache-2.0 credits.
- **Release Packaging & ProGuard (`app/build.gradle.kts`, `app/proguard-rules.pro`):** Synced `versionCode = 15`, `versionName = "1.0.0"`, added optional env-based signing config (`ARMAX_KEYSTORE_*`), and wrote keep rules for `kotlinx.serialization`, MediaPipe JNI, ARCore, and ZXing.
- **Release Documentation:** Added `docs/INSTALLATION_AND_BUILD_GUIDE.md` and `docs/FEATURE_COMPLETION_AND_QA_REPORT.md`.
- **Final Release QA Tests:** Added `FinalReleaseQaTest` (`:core-common`, 3 tests).

### Fixed
- Cleared the API 34+ `TRIM_MEMORY_RUNNING_LOW` deprecation warning in `ArmaxApplication.kt` (`level >= 10` covers both API 30–33 and API 34+).
- Fixed missing `Modifier.size` import in `SecondaryLobbyScreens.kt`.

### Verified
- All module test suites (**26 test classes, 83 tests, 0 failures, 0 errors**).
- **Debug APK:** `ARMAX-v1.0.0-debug.apk` (`121,022,770` bytes, SHA-256 `6279bb146448cc7a94970ae83e8c8f98e8618e7b9e6bf56d2bfe747efb08e35a`).
- **Release APK (unsigned):** `ARMAX-v1.0.0-release-unsigned.apk` (`102,928,111` bytes, SHA-256 `04aa61a6d563b0cf6d6014b67ef61c09800d0f0200872de341b77814c9811570`). Built with `--offline -x lintVitalAnalyzeRelease -x lintVitalRelease` and cached `commons-codec:1.11` due to transient Maven Central HTTP 429 on `extractReleaseAnnotations`.
- Note: Physical OPPO F11 / iQOO Z10x hardware, multi-phone Hotspot/Wi-Fi Direct, camera/MediaPipe FPS, Bluetooth routing, and vibration checks remain `PENDING HARDWARE` (0 ADB devices in this headless VM).

## [0.14.0-economy-progression] — 2026-12-30 (Prompt 14)

### Added
- **Economy & Progression Spec (`docs/ECONOMY_AND_PROGRESSION.md`):** Documented 3 offline currencies, dual passes, login streak, daily/weekly missions, achievements, milestones, weapon mastery, reward crates, offline leaderboard, and transactional SQLite security.
- **Original Currencies & Canvas Emblems (`:core-common/EconomyProgressionModels.kt`, `:core-theme/CurrencyEmblems.kt`):**
  - Bumped version to `0.14.0-economy-progression` (`VERSION_CODE = 14`).
  - Added **AR Coins (`ARC`)**, **Diamonds (`DMD`)**, and **Blaster Tokens (`BTK`)** with custom Compose Canvas vector artwork (`ArCoinEmblem`, `DiamondEmblem`, `BlasterTokenEmblem`, `PassShieldEmblem`). Zero real-money purchases.
- **Dual Passes, Mastery, Crates, Store & Leaderboard (`EconomyCatalog`):**
  - **Elite Pass (20-tier seasonal free track)** unlocked by Player XP and **Unique ARMAX Pass (10-tier collectible track)** unlocked by Pass Points with exclusive unlocks.
  - **26-item Offline Store** across all 7 categories (`WEAPON_SKIN`, `CHARACTER`, `ATTACHMENT`, `SCOPE`, `UI_THEME`, `CROSSHAIR`, `CUSTOMIZATION`).
  - **7-day Login Streak**, **4 Daily Missions**, **4 Weekly Missions**, **6 Kill/Survival Milestones**, **12 Achievements**, **10-level Weapon Mastery**, **4 Reward Crates** (deterministic weighted drops), and **Offline Leaderboard**.
- **Transactional SQLite Economy & Save Integrity (`:core-data/EconomyModels.kt`, `ArmaxLocalDatabase.kt`):**
  - Added safe additive migrations for `blaster_tokens`, `checksum`, `blaster_tokens_delta`, `economy_meta`, `weapon_mastery`, and `reward_crates` (1 starter AR Supply Crate seeded once).
  - Wrapped wallet deltas, store purchases, reward claims, daily login claims, crate opening, and mastery updates in **`db.beginTransaction()` → `setTransactionSuccessful()` → `endTransaction()`**.
  - Added overflow guard (`MAX_BALANCE = 999_999_999`), negative cost rejection, and SHA-256 save integrity verification (`EconomyValidator`).
- **UI & Match Integration (`:feature-lobby/LobbyScreen.kt`, `SocialAndProgressionScreens.kt`, `:app/MainActivity.kt`):**
  - Upgraded **Lobby** wallet badge, **Store** (7 category filters + crate buying), **Wallet** (3 currency cards + integrity badge + 3-currency ledger), **Missions** (`DAILY`, `WEEKLY`, `ACHIEVEMENTS`, `MASTERY` tabs), **Rewards** (`LOGIN & MILESTONES`, `REWARD CRATES`, `LEADERBOARD` tabs), and **Passes** (`ELITE PASS` / `ARMAX PASS` toggle).
  - Match completion now awards **AR Coins + Diamonds + Blaster Tokens + Weapon Mastery XP + Pass Points**.
- **Unit Tests:** Added `EconomyProgressionTest` (`:core-common`, 5 tests) and expanded `EconomyAndFontTest` (`:core-data`, 4 tests).

### Verified
- All module test suites (**25 test classes, 80 tests, 0 failures, 0 errors**) and `:app:assembleDebug` passed (`122,147,092` bytes).
- Note: Physical multi-restart persistence QA on OPPO F11 and iQOO Z10x requires attached hardware (0 ADB devices in this headless VM).

## [0.13.0-audio-music-haptics] — 2026-12-30 (Prompt 13)

### Added
- **Audio, Music Import & Haptics Spec (`docs/AUDIO_MUSIC_AND_HAPTICS.md`):** Documented offline SAF audio formats (`.mp3`, `.wav`, `.ogg`, `.flac` w/ codec fallback), 6-bus mixer math, game-mode audio profiles, overlap/memory caps, audio focus/routing, and patterned haptics.
- **Audio & Haptics Models (`:core-common/AudioAndHapticsModels.kt`, `AssetValidation.kt`, `ArmaxModels.kt`):**
  - Bumped version to `0.13.0-audio-music-haptics` (`VERSION_CODE = 13`).
  - Added `.flac` to `AssetCategory.AUDIO` with a codec-support warning; script/executable blocking preserved.
  - Added `AudioBus` (`WEAPON`, `SFX`, `UI`, `ENV`), **5 `MusicSlot`s** (`MAIN_MENU`, `LOBBY`, `MATCH_BGM`, `VICTORY`, `DEFEAT`), **18 `AudioEventSlot`s**, `ModeAudioProfiles.forMode(GameMode)`, `AudioMixConfig` (`MAX_CONCURRENT_SFX = 6`, `MAX_CACHED_CUSTOM_SFX = 16`), **10 `HapticEvent`s**, **6 `HapticPatternStyle`s**, `HapticWaveformSpec`, and `HapticsConfig`.
- **Hybrid Offline Audio, Music, Routing & Haptics Engine (`:core-audio/ArmaxAudio.kt`):**
  - Expanded `ProceduralSoundPoolEngine` with 10 new procedural PCM cues (`FOOTSTEP`, `ENEMY_ALERT`, `ZOMBIE_GROWL`, `DRONE_HUM`, `EXPLOSION`, `COUNTDOWN_TICK`, `MATCH_START`, `MATCH_END`, `REVIVE_TICK`, `ITEM_PICKUP`), a 6-voice `AtomicInteger` overlap cap, a fixed 3-thread SFX pool, and a bounded 16-sample LRU `SoundPool` for custom SFX with automatic fallback to procedural PCM.
  - Added `ArmaxAudioRouterAndFocus` (`AudioFocusRequest` ducking/pause + `AudioDeviceCallback` reporting `SPEAKER`, `HEADPHONES`, `BLUETOOTH`, `USB AUDIO`).
  - Added `ArmaxMusicPlayer` (`MediaPlayer` with preview, play, pause, resume, loop, live volume, lifecycle/focus pause, and codec-error safety).
  - Upgraded `ArmaxHapticsController` with `hasVibrator` / `hasAmplitudeControl` detection and `pulseEvent(event, config, strengthMultiplier)` supporting all 10 events & 6 patterns.
- **Persistence, UI & Combat Wiring (`:core-data/ArmaxSettings.kt`, `:feature-settings/SettingsScreen.kt`, `:feature-hud/UniversalArCombatScreen.kt`, `:app/MainActivity.kt`):**
  - Persisted `audio_mix_json` and `haptics_config_json` in DataStore Preferences.
  - Expanded **Settings → Audio** (output route badge, 6 bus sliders, 5 custom music slot controls, 18 custom SFX slot controls w/ per-event volume & preview, reset) and **Settings → Haptics** (hardware capability readout, master toggle, intensity `20%–100%`, 10 event toggles + 6 pattern chips + `TEST`).
  - Added dedicated SAF audio picker in `MainActivity`, route-driven BGM (`MAIN_MENU`, `LOBBY`, `MATCH_BGM`, `VICTORY`, `DEFEAT`), `onPause`/`onResume`/`onDestroy` cleanup, and combat wiring across `UniversalArCombatScreen` (countdown, match start/end, reload complete, take damage, explosion, pickup, heal, weapon switch, victory/defeat).
- **Unit Tests (`:core-common/src/test/.../AudioAndHapticsModelsTest.kt`):** 5 tests covering 5 music slots, 18 SFX slots, 6-bus math, mode profiles, clamping, JSON round-trip, 10 haptic events × 6 patterns, and SAF `.mp3`/`.wav`/`.ogg`/`.flac` validation + script blocking.

### Verified
- All module test suites (**24 test classes, 72 tests, 0 failures, 0 errors**) and `:app:assembleDebug` passed (`121,438,956` bytes).
- Note: Physical speaker/Bluetooth/wired headset routing transitions, phone-call audio focus interruptions, vendor FLAC decoding, and tactile motor feel require physical OPPO F11 / iQOO Z10x hardware (0 ADB devices in this headless VM).

## [0.12.0-premium-ui] — 2026-12-30 (Prompt 12)

### Added
- **UI & Customization Architecture (`docs/UI_AND_CUSTOMIZATION_SYSTEM.md`):** Documented the full 33-screen map, dynamic visual identity, safe font pipeline, and 18-control HUD editor.
- **Dynamic Theme, Typography & UI Models (`:core-common/UiCustomizationModels.kt`, `:core-theme/ArmaxTheme.kt`):**
  - 5 menu themes (`Obsidian Tactical`, `Neon Cyber`, `Arctic Recon`, `Desert Strike`, `Phantom Stealth`), 6 accent colours, 4 bundled fonts + **safe SAF-imported `.ttf`/`.otf` font loading** (`Typeface.createFromFile` with safe fallback), Font Size (`0.85x–1.25x`) and UI Scale (`0.85x–1.15x`) via `LocalDensity` & `LocalArmaxUiTokens`.
  - Glassmorphic `ArmaxGlassCard` and `ArmaxSectionHeader` components; upgraded `SplashScreen` (pulsing reticle) and `LoadingScreen` (rotating radar sweep + tips).
- **18-Control Interactive HUD Editor (`:feature-hud/HudEditorScreen.kt`):** Drag-and-drop placement, resize (`0.60x–1.60x`), transparency (`20%–100%`), X/Y fine-tune sliders, visibility toggle, **Left-Handed / Right-Handed mirror**, **4 preset layouts** (`Tactical 2-Finger`, `Claw 3-Finger`, `Pro 4-Finger`, `Left-Handed`), custom named layout save/load, and restore defaults — persisted in DataStore.
- **All 33 Required Screens Implemented & Wired:**
  - Social & Progression (`:feature-lobby/SocialAndProgressionScreens.kt`): `FriendsSquadScreen` (offline SQLite roster), `InventoryVaultScreen`, `CharacterCustomizationScreen`, `StoreScreen` (earn-only offline Credits/Shards), `WalletScreen` (ledger), `MissionsScreen`, `RewardsScreen`, and 20-tier `BattlePassScreen`.
  - Armory (`:feature-blaster/ArmoryCollectionScreens.kt`): `WeaponCollectionScreen` (all 30 weapons), `WeaponInspectionScreen` (360° 3D turntable), `SkinCollectionScreen` (90 procedural shader skins, 10 themes).
  - Match Flow & Optics (`:feature-hud/MatchFlowScreens.kt`, `ScopeCustomizationScreen.kt`): `ScopeCustomizationScreen` (live optical reticle preview), `MatchLoadingScreen`, `PreMatchWaitingScreen`, `PauseMenuOverlay` (actually freezes `modeEngine.step()`), `MatchOutcomeOverlay` (Victory vs Defeat), `MatchStatsOverlay`, `MatchResultsScreen`, `CompassStrip`, `TacticalRadarMiniMap`, and `TacticalMapOverlay`.
  - Upgraded `LobbyScreen` (Wallet bar, Squad quick actions, 1-tap hub dock) and `SettingsScreen` (`THEME & FONTS` + `GPS & RADAR` tabs = 9 tabs total).
- **In-Match Controls & Crosshair (`:feature-hud/UniversalArCombatScreen.kt`):** Added live 5-style custom `CrosshairConfig`, `CompassStrip`, `TacticalRadarMiniMap`, `MAP`, `PAUSE`, and real `JUMP`/`CROUCH`/`SPRINT` stance controls that dynamically alter crosshair spread.
- **Offline Economy Persistence (`:core-data/ArmaxLocalDatabase.kt`, `EconomyModels.kt`, `ArmaxSettings.kt`):** Safe `CREATE TABLE IF NOT EXISTS` tables (`wallet_state`, `wallet_transactions`, `owned_unlocks`, `claimed_rewards`, `friends_squad`), `EconomyValidator` overdraft & safe-font guards, and full DataStore persistence for themes/fonts/crosshair/radar/HUD layouts/operator.
- **Unit Tests:** Added `UiCustomizationAndHudTest` (`:core-common`, 3 tests) and `EconomyAndFontTest` (`:core-data`, 2 tests).

### Verified
- Added `api(project(":core-common"))` to `core-theme/build.gradle.kts` and fixed `map.environment.label` in `MatchLoadingScreen`.
- All module test suites (**23 test classes, 67 tests, 0 failures, 0 errors**) and `:app:assembleDebug` passed (`120,790,664` bytes).
- Note: Physical on-device visual/FPS/touch testing on OPPO F11 and iQOO Z10x requires attached hardware (0 ADB devices in this headless VM).

## [0.11.0-inventory-survival] — 2026-12-29 (Prompt 11)

### Added
- **Survival & Inventory Spec (`docs/INVENTORY_AND_SURVIVAL.md`):** Documented layered Shield → Armor → HP → Boost damage, all 6 timed medical items, rarity tiers, backpacks, crates/death crates, DBNO/revive/recall stations & beacons, mode rules, and host-authoritative anti-duplication validation.
- **Layered Vitals & 6 Medical Items (`:core-game/SurvivalAndZone.kt`, `InventoryAndSurvivalSystem.kt`):**
  - Added energy **Shield** layer (`maxShield = 50`) ahead of Armor (`50%` absorption) → Health → Boost passive regen (`+2 HP / 2s`).
  - Expanded `HealItem` to **6 timed items**: `Medical Kit` (`+100 HP`, `6.0s`), `First-Aid Kit` (`+75 HP` cap `75`, `4.5s`), `Bandages` (`+15 HP` cap `75`, `3.0s`), `Energy Drink` (`+40 Boost`, `3.5s`), `Shield Cell` (`+35 Shield`, `2.5s`), and `Armor Repair Kit` (`+50 Armor`, `3.5s`). Items are consumed **only on channel completion**, never on damage/cancel interruption.
  - Added `PlayerInventoryController`, `BackpackTier` (`LV1` 50 / `LV2` 75 / `LV3` 105), `ItemRarity`, `EquipmentSlots`, `WorldLootCrate` (`LOOT_CRATE`, `DEATH_CRATE`, `DROP_CRATE`), `ReviveSession`, `RecallStation`, and `ModeSurvivalRules`.
- **Match Engine Integration (`:core-game/GameModeMatchEngine.kt`):** Wired real backpack inventory, world/death crate spawns on kills, timed medical channeling & interruption, passive boost regen, DBNO bleed-out, revive sessions w/ **2.0s post-revive/respawn grace window**, Recall Stations & Recall Beacons, full restart reset, and guaranteed rival spawn (`maxAllies = count - 1`) in Battle Royale Duo/Squad.
- **Host-Authoritative LAN Validation (`:core-network/LanProtocol.kt`, `HostAuthoritativeEngine.kt`):** Added `HEAL_FIRST_AID`, `HEAL_ENERGY`, `HEAL_SHIELD_CELL`, `HEAL_ARMOR_REPAIR`, `REVIVE_TEAMMATE`, `TRIGGER_RECALL_STATION`, `LOOT_DEATH_CRATE` plus defaulted survival fields on `LanPlayerSummary`. Enforced `claimedLootIds` duplicate-pickup protection, `claimMatchRewardsOnce()` duplicate-reward protection, layered Shield→Armor→HP hits, Death Crate drops, and strict team/state validation.
- **SQLite Survival Persistence (`:core-data/ArmaxLocalDatabase.kt`):** Added `survival_stats` table (`CREATE TABLE IF NOT EXISTS` in `onCreate`/`onOpen`/`onUpgrade` for safe v1 compatibility) persisting `meds_used`, `revives_completed`, `recalls_used`, and `crates_looted`.
- **Interactive Survival Pack UI (`:feature-hud/InventoryDrawerOverlay.kt`, `UniversalArCombatScreen.kt`, `MainActivity.kt`):** Added `BAG` button, floating live medical channel bar w/ `CANCEL`, Shield/Boost HUD readout, and full working drawer (equipment, weapon swap, 6 quick-med items, item `USE`/`DROP`/`DISC`, nearby loot & death crates, revive & recall station/beacon actions).
- **Unit Tests:** Added `InventoryAndSurvivalSystemTest` (`:core-game`, 7 tests) and `LanHostValidationTest` (`:core-network`, 4 tests); updated `AllGameModesTest` BR Duo assertion for DBNO → finishing hit → `SPECTATING`.

### Fixed
- **BR Squad Low-Bot Auto-Win & Post-Revive Re-Knock:** Caught by `InventoryAndSurvivalSystemTest` — BR Squad with `botCount = 3` previously spawned zero rivals and ended on frame 1; revives at 25 HP could be re-knocked on the exact same tick. Capped `maxAllies` to `count - 1`, guarded `applyDamageToPlayer` after `FINISHED`, and added `reviveGraceSec = 2.0f`.

### Verified
- All module test suites (**21 test classes, 62 tests, 0 failures, 0 errors**) and `:app:assembleDebug` passed (`120,016,104` bytes).
- Note: Physical device QA on OPPO F11 and iQOO Z10x requires attached hardware (0 ADB devices in this headless VM).

## [0.10.0-all-game-modes] — 2026-12-29 (Prompt 10)

### Added
- **Mode & Map Spec (`docs/GAME_MODES_AND_MAPS.md`):** Documented all 7 playable modes, AI bot difficulty table, 6 compact OPPO-F11-optimized modular maps, and honest future 3D enemy-rig polish notes.
- **Modular Maps, AI Difficulty & Custom Rules (`:core-game/ArenaMapsAndModes.kt`, `:core-common/ArmaxModels.kt`):**
  - Expanded `GameMode` to **7 modes**: `FREE_FOR_ALL`, `TEAM_DEATHMATCH`, `BATTLE_ROYALE`, `SOLO_OPS` (Solo Survival), `ZOMBIE_SURVIVAL`, `DRONE_COMBAT`, and `CUSTOM_LAN` (Private Custom Match).
  - Created `MapCatalog` with 6 compact arenas covering Indoor (`Cyber Bunker`), Outdoor (`Outpost Yard`), Training (`Tactical Range`), Zombie (`Quarantine Lab`), Drone (`Sky Deck`), and compact Battle Royale (`Ashford Sector`, 120×120m), each with spawn points, loot points, cover blocks, boundaries, safe-zone radii, and default `EnvironmentEffect`.
  - Added `BotDifficulty` (`EASY`/`NORMAL`/`HARD`/`EXPERT`), `BrTeamFormat` (`SOLO`/`DUO`/`SQUAD`), `WeaponRestriction` (`ALL`/`PISTOLS_ONLY`/`SMG_CQC`/`SNIPERS_ONLY`/`ENERGY_ONLY`), `EnvironmentEffect`, and `CustomMatchRules`.
- **Unified 7-Mode Simulation Engine (`:core-game/GameModeMatchEngine.kt`):** Drives countdown, BR drop phase, safe-zone shrink & damage, loot collection, healing items, wave escalation, AI bots obeying exact weapon restrictions, Zombies (`WALKER`/`RUNNER`/`BRUTE`/`JUGGERNAUT` boss w/ spawn/walk/run/attack/stagger states), Drones (`SCOUT`/`STRAFER`/`INTERCEPTOR`/`VALKYRIE` boss w/ 4 movement patterns), spectator mode, scoreboard/MVP, kill feed, rewards (XP/credits/high score), and victory conditions.
- **Lobby & Live AR Match HUD (`:feature-lobby/LobbyScreen.kt`, `SecondaryLobbyScreens.kt`, `:feature-hud/GameModeHudOverlay.kt`, `UniversalArCombatScreen.kt`, `MainActivity.kt`):** Scrollable 7-mode rail, map/bot/BR/custom-rules configurator, distinct AR enemy silhouettes (bots, zombies, drones, bosses), boss HP bar, loot/heal pills, scoreboard/MVP sheet, spectator switcher, victory/rewards overlay, and SQLite match-history + XP persistence on match completion.
- **Unit Tests (`:core-game/src/test/.../AllGameModesTest.kt`):** 6 tests validating all 6 maps and all 7 game modes end-to-end.

### Verified
- All module test suites (19 test classes, **51 tests, 0 failures, 0 errors**) and `:app:assembleDebug` passed (`119,738,388` bytes).
- Note: Full rigged skeletal 3D zombie/bot/drone GLB models remain a future Meshy asset-polish pass; physical device testing remains pending attached hardware (0 ADB devices in this headless VM).

## [0.9.0-offline-lan-multiplayer] — 2026-12-29 (Prompt 9)

### Added
- **Architecture Spec (`docs/OFFLINE_LAN_MULTIPLAYER.md`):** Documented Hotspot / Wi-Fi / Wi-Fi Direct connection modes, dual-channel TCP `50741` + UDP `50742` + Discovery `50743`, QR security policy (zero private credentials), host-authoritative anti-cheat rules, reconnection, deterministic host migration, and future optional LAN voice.
- **Protocol, HMAC-SHA256 Auth & ZXing QR (`:core-network/LanProtocol.kt`, `LanStateModels.kt`):** Added `LanMessageAuth` (truncated 8-byte HMAC-SHA256 tags on UDP + hex tags on TCP), `LanValidators` (strict IPv4/port/protocol checks), `LanQrMatrix` (offline ZXing `QRCodeWriter`), `LanTcpMessage` sealed protocol (join/ready/team/config/start/kick/chat/action/hit_report/event/migration/ping/pong), `LanSnapshotInterpolator`, `ClientPredictionBuffer`, and `HostMigrationSelector`.
- **Host-Authoritative Engine (`:core-network/HostAuthoritativeEngine.kt`):** Thread-safe authority owning match state, HP/armor, weapon-catalog damage & fire-rate gating (never trusts client damage/kills), friendly fire rules, ammo/inventory, loot spawns & pickups, 5-phase Battle Royale safe zone, timer, respawn, victory conditions, heartbeats, timeout eviction, reconnect token restore, and migration snapshots.
- **Real Dual-Channel Transport (`:core-network/LanTransport.kt`):** `LanHostServer`, `LanClientSession`, `LanDiscoveryScanner`, `LanIpHelper`, and process-wide `LanSessionHolder` with 20 Hz UDP broadcasts, 1.5s heartbeat pings, 6s timeouts, exponential reconnect backoff, and `HostMigrationNotice` handoff.
- **Full Offline LAN Lobby & Wi-Fi Direct (`:feature-lobby/LanLobbyScreen.kt`, `WifiDirectAndQrHelper.kt`):** Replaced placeholder screen with Hotspot/Wi-Fi/Wi-Fi Direct selector, `WifiP2pManager` wrapper, Host config controls (mode, 2–8 configurable player cap, friendly fire, score/timer, Safe Zone), Nearby Discovery list, live ZXing `QrCodeCanvas`, offline CameraX Y-plane `OfflineQrScannerDialog`, Manual IP connect, player list with Ready/Team/Kick/Lock/Start, and Team/All chat + quick callouts.
- **In-Match LAN HUD (`:feature-hud/LanCombatHudOverlay.kt`, `UniversalArCombatScreen.kt`):** Host-authoritative RED/BLUE scoreboard, timer, safe-zone badge, RTT, victory banner, chat/event feed, collapsible quick-comms strip (`ENEMY`, `ASSIST`, `AMMO`, `HEAL`, `FOLLOW`, `REVIVE`, `PING`), 15 Hz pose sync, and authoritative `HitReport` dispatch.
- **Loopback Tests (`:core-network/src/test/`):** Expanded `LanProtocolTest` (3 tests) and added 4-player real TCP/UDP `LanMultiPlayerIntegrationTest` (2 tests).

### Fixed
- **Enemy Team-Chat Leak on Host:** Caught by `LanMultiPlayerIntegrationTest` — `LanHostServer.routeChatMessage` previously appended enemy `ChatScope.TEAM` messages to the host player's own chat log. Fixed by checking `hostTeam == msg.senderTeam` and synchronizing chat/event state updates.

### Verified
- All module test suites (18 test classes, **45 tests, 0 failures, 0 errors**) and `:app:assembleDebug` passed (`119,622,428` bytes).
- Note: Physical multi-phone Hotspot, Wi-Fi router, Wi-Fi Direct, camera QR scan, and high-player scaling tests require attached hardware (0 ADB devices in this headless VM).

## [0.8.0-advanced-scope-system] — 2026-12-29 (Prompt 8)

### Added
- **Scope & ADS Research (`docs/SCOPE_AND_AIMING_SYSTEM.md`):** Synthesized BGMI variable-zoom/sensitivity curves, Free Fire snappy ADS, and Light Wars AR real-camera optics into an original 11-scope specification with exact forward/inverse coordinate math.
- **11-Scope Data-Driven System (`:core-game/ScopeSystem.kt`, `WeaponCatalog.kt`):** Added `HOLO` (1.5x), `SCOPE_3X`, `SCOPE_6X` (3–6x), `SNIPER` (5–10x), `CYBER_PULSE` (1.5–4.5x), and `THERMAL_MONO` (2–6x) alongside `IRON`, `RED_DOT`, `SCOPE_2X`, `SCOPE_4X`, and `SCOPE_8X`. Added `ReticleStyle` (6 shapes), `ReticleColorPreset` (6 colors), `ScopeSkinTheme` (6 skins), `AdsControlMode` (`TAP`/`HOLD`/`HYBRID`), `ScopeCustomization`, and `ScopeMath`. Enforced weapon-category compatibility inside both `WeaponCatalog.computeEffectiveStats` and `BlasterBuilderScreen`.
- **Real Optical Camera-Space GLES 3.0 Shader (`shaders/camera/camera_oes.frag`, `:core-render`):** Upgraded zero-copy OES camera pass with magnification up to `10.0x`, `uScopeBlend`, adaptive peripheral blur (`uBlurQuality`: `0` OFF on `LOW`/OPPO F11, `1` 4-tap on `BALANCED`, `2` 8-tap on `HIGH`/iQOO Z10x), `uScopeTint`, and `uVignetteStrength`.
- **Custom Optical Housings & Reticles (`:feature-hud/ScopeOverlayRenderer.kt`):** Draws open reflex frames, armored holo windows, circular tactical rings, full-screen matte sniper tubes with mil-dot stadia/glint arcs, and futuristic octagonal/hex telemetry scopes scaled by reticle size, brightness, color, skin, and adaptive quality.
- **Scoped Combat & Exact Hit Registration (`:core-vision/PoseCombatSystem.kt`, `:feature-hud/UniversalArCombatScreen.kt`):** Added `TrackedPersonPose.magnifiedForZoom()` matching exact GLSL crop math so pose skeletons, hitboxes, and `CombatHitResolver.resolveShot()` stay pixel-aligned while scoped. Wired smooth ADS easing (`adsSpeedMs`), `TAP`/`HOLD`/`HYBRID` ADS gestures, variable zoom stepper pill, and scoped touch/gyro sensitivity curves.
- **Scope Audio & DataStore Persistence (`:core-audio`, `:core-data`, `:feature-settings`):** Synthesized `SCOPE_IN`, `SCOPE_OUT`, and `SCOPE_ZOOM_TICK` offline PCM cues; persisted ADS mode, blur toggle, reticle style/color/size/brightness, scope skin, and JSON per-scope sensitivity map; added scrollable Controls tab with live sliders for all 10 optics.
- **Unit Tests:** Added `ScopeSystemTest` (`:core-game`, 4 tests) and `ScopedHitRegistrationTest` (`:core-vision`, 1 test).

### Verified
- All module test suites (17 test classes, **42 tests, 0 failures, 0 errors**) and `:app:assembleDebug` passed (`118,937,304` bytes; verified all 5 scope uniforms inside packaged `assets/shaders/camera/camera_oes.frag`).
- Note: Physical on-device optical zoom, touch/gyro feel, and OPPO F11 / iQOO Z10x FPS QA require attached hardware (0 ADB devices in this headless VM).

## [0.7.0-build-your-blaster] — 2026-12-29 (Prompt 7)

### Added
- **Light Wars AR Research (`docs/BUILD_YOUR_BLASTER_RESEARCH.md`):** Analyzed Build Your Blaster workflow (own-once modularity, mechanical vs cosmetic separation, one-change stat comparison, compatibility gating) and designed an offline-first ARMAX workshop.
- **Full Modular Part Bundle (`app/src/main/assets/models/`):** Added CC0 Quaternius `Stock`, `Silencer_2`, `Silencer_3`, `Bayonet`, `Bayonet_2`, `Bipod`, `Tripod` (`.obj`/`.mtl`) plus Kenney alternate body shells `blaster{C,D,G,L}.glb` and `foamBulletB.glb` (now **23 weapon frames + 11 Kenney `.glb` bodies + 15 attachments + `clipA.glb`**).
- **Expanded Modular Catalog, Materials, Colours & 8-Stat Balance (`:core-game/WeaponCatalog.kt`):**
  - 8 real 3D slots: `BODY`, `BARREL`, `STOCK`, `OPTIC` (Red Dot / Holo 2x / 4x / 8x), `MAG`, `GRIP`, `LASER`, `DECOR` + 6 `WeaponMaterialPreset`s + 8 `WeaponColorSwatch`es + 90 procedural skins.
  - Added `stabilityRating`, `compareBuilds()` signed `+`/`−` diffs across **Accuracy, Recoil, Fire Rate, Reload Time, Range, Stability, Magazine Capacity, ADS Speed** (plus Damage), and offline `BuildShareCodec` (`ARMAX-B1:<base64url>`).
- **SQLite Build CRUD (`:core-data/ArmaxLocalDatabase.kt`):** Added `SavedLoadoutRecord`, `listLoadoutPresets`, `saveLoadoutPreset`, `renameLoadoutPreset`, `deleteLoadoutPreset`, `duplicateLoadoutPreset`, and `setActiveLoadoutPreset` (survives restarts offline).
- **Interactive 3D Workbench (`:core-render/Armax3dViews.kt`):** Added **360° orbit**, **pinch/button zoom (`0.55x–3.2x`)**, **Pan mode / 2-finger pan**, **Reset View**, **animated `INSPECT` mode**, `FIRE`/`RELOAD` animation triggers, real 3D mounts for `BODY`/`STOCK`/`MAG`/`DECORATIVE`, and live Material/Colour shader overrides.
- **Premium Workshop UI (`:feature-blaster/BlasterBuilderScreen.kt`):** 5-tab rail (`ARMORY`, `PARTS`, `FINISH`, `SAVED`, `COMPARE`), `AR PREVIEW` button launching live CameraX view with custom build, Android Clipboard + Share Sheet export, offline `ARMAX-B1:` import dialog, and live diff deltas.
- **Unit Tests:** Added `BlasterBuilderSystemTest` (`:core-game`) and expanded `All30ModelsParseTest` (`:core-render`) to parse every unique modular attachment model.

### Verified
- All 8 module test tasks (15 test classes, **37 tests, 0 failures, 0 errors**) and `:app:assembleDebug` passed (`118,790,064` bytes; verified 23 weapon `.obj`s, 11 Kenney `.glb` bodies, 15 attachment `.obj`s, `clipA.glb`, and `foamBulletB.glb` inside APK).
- Note: Physical on-device touch/zoom/pan/FPS QA on OPPO F11 and iQOO Z10x requires attached hardware (0 ADB devices in this headless VM).

## [0.6.0-weapon-combat-system] — 2026-12-29 (Prompt 6)

### Added
- **30-Weapon Data-Driven Arsenal (`:core-game/WeaponCatalog.kt`):** Reusable `WeaponSpec` blueprint across 6 categories (**6 AR, 5 SMG, 4 Pistol, 4 Shotgun, 4 Sniper, 7 Special**), every weapon backed by a **unique verified CC0 3D model** (23 Quaternius `.obj`/`.mtl` + 7 Kenney `.glb` in `app/src/main/assets/models/`), fictionalized branding, fire mode (`AUTO`/`SEMI`/`BURST`/`PUMP`/`BOLT`/`BEAM`/`LAUNCHER`), ammo type, SFX profile, animation profile, muzzle/hit FX profile, attachment compatibility rules, and `WeaponBalanceConfig`.
- **90 Procedural Weapon Skins (3 per Weapon, 10 Themes):** `NEON_CYBER`, `HOLOGRAPHIC`, `ARCTIC`, `LAVA`, `MILITARY`, `GOLDEN`, `SHADOW`, `PLASMA`, `RETRO`, `LEGENDARY` rendered live on-GPU inside updated `shaders/weapon/armax_lit.{vert,frag}` (`CAMO`, `HEX_GRID`, `STRIPES`, `CIRCUIT`, `EMBER`, `IRIDESCENT` + emissive glow + animated sheen — zero bitmap APK bloat).
- **Complete Combat Runtime (`:core-game/CombatSessionEngine.kt`):** Primary/secondary loadout switching (cancels reload safely), RPM fire-rate cooldown gating, 3-round burst queue, multi-pellet shotgun damage, launcher AoE splash radius, mag + reserve ammunition, reload timer/progress, recoil accumulation/recovery, weapon animation phases (`IDLE`/`FIRE`/`RELOAD`/`SWITCH`), and integrated virtual survival vitals (Damage, Death, Respawn/Recall).
- **100% Offline Procedural Weapon SFX (`:core-audio/ArmaxAudio.kt`):** `ProceduralSoundPoolEngine` synthesizes distinct PCM audio cues in memory for all 11 weapon profiles, reload, weapon switch, dry-fire, hit marker, headshot ping, elimination chime, and heal (zero external/quarantined audio files).
- **Upgraded Blaster Builder & Combat HUD:** Category filter chips (`ALL (30)` + 6 categories), live 3-skin swatch picker, `FIRE ANIM` / `RELOAD ANIM` preview buttons, compatibility-filtered attachments, live skin shader & animations in first-person GLES 3.0 view, weapon swap (`SWAP`), reload progress %, `HIT -35` / `RESPAWN` survival test controls.
- **Unit Tests:** Added `WeaponCatalog30Test` (`:core-game`) and `All30ModelsParseTest` (`:core-render`).

### Verified
- All 8 module test tasks (14 test classes, **33 tests, 0 failures, 0 errors**) and `:app:assembleDebug` passed (`118,328,927` bytes; verified all 30 unique weapon models, 8 attachments, and updated `armax_lit.frag` inside APK).
- Note: Physical on-device GPU/audio/visual verification on OPPO F11 and iQOO Z10x requires attached hardware (0 ADB devices in this headless VM).

## [0.5.0-3d-asset-pipeline] — 2026-12-29 (Prompt 5)

### Added
- **Meshy & Asset Pipeline Architecture (`docs/MESHY_AND_ASSET_PIPELINE.md`):** Documented CC0 evaluations (Kenney, Quaternius, Poly Haven, OpenGameArt), Meshy AI source-only workflow & mandatory 9-step post-processing checklist, LOD triangle budgets (`LOD0` 30k / `LOD1` 15k / `LOD2` 6k), and format support matrix (`.glb`, `.gltf`, `.obj`, `.png`, `.ktx2`/Basis seam).
- **Bundled CC0 3D Models & Attachments (`app/src/main/assets/models/`):** Added Kenney Blaster Kit `blaster{A,B,E,F,K,M}.glb`, `target{A,B}.glb`, `clipA.glb`, `foamBulletA.glb`, and 8 Quaternius `.obj`/`.mtl` attachments (`Scope_{1,2,3}`, `Silencer_{1,Short,long}`, `Grip`, `Flashlight`).
- **Real `.glb` / `.gltf` / `.obj` / `.mtl` Parser (`:core-render/MeshPipeline.kt`):** Pure-Kotlin glTF 2.0 binary & Wavefront OBJ/MTL parsers with flat normal synthesis, bounding box normalization, LOD recommendation, and profile budget validation.
- **OpenGL ES 3.0 3D Scene Engine (`:core-render/Armax3dViews.kt`):** Shared `ArmaxGlSupport` cache/shader linker and `ArmaxBlasterScenePass` rendering Kenney `.glb` frames + mounted Quaternius `.obj` attachments + projected contact shadow ellipse + additive `laser_beam` shader + adaptive Fresnel rim light (`0.0` LOW / `0.35` BALANCED / `0.72` HIGH).
- **Interactive 3D Blaster Builder (`:feature-blaster`):** Embedded drag-to-orbit `ArmaxBlaster3dSurfaceView` with live frame/attachment reload and real LOD/triangle/mod count telemetry badges.
- **Single-Context First-Person 3D Weapon Pass (`:core-render`, `:feature-hud`):** Integrated `ArmaxBlasterScenePass` directly inside `ArmaxCameraGlRenderer` over the zero-copy CameraX OES feed (zero extra EGL context overhead), driven by IMU sway, ADS blend, and recoil kick.
- **Pooled 2.5D Particle System (`:core-render/ParticleSystemEngine.kt`):** Allocation-free fixed pool strictly capped by `QualityProfile.maxParticles` supporting `MUZZLE_SPARK`, `ENERGY_PROJECTILE`, `MOTION_TRAIL`, `IMPACT_SPARK`, `SMOKE`, and `EXPLOSION` shockwaves wired into `UniversalArCombatScreen`.
- **2.5D VFX Composables (`:core-theme/ParallaxAndHoloFx.kt`):** `TacticalParallaxLayer`, `HolographicPanel` (scanlines, corner ticks, low-end simplification), and `DepthGridFloor` fallback arena backdrop.
- **Shared Security Gate & Categorized SAF `AssetCatalogue` (`:core-common/AssetValidation.kt`, `:core-data/ArmaxAssetManager.kt`, `:feature-settings`):** Blocks executable/script imports (`.js`, `.py`, `.sh`, `.dex`, `.so`, `.apk`, `.lua`, etc. — imported scripts are never executed), routes valid imports into category folders (`MODEL`, `TEXTURE`, `SKIN`, `FONT`, `AUDIO`, `UI_THEME`), warns on `.ktx2` future Basis decoding, and exposes live catalogue counts + Meshy 9-step checklist in Settings → Storage.
- **Unit Tests:** Added `MeshPipelineTest` and `ParticleSystemTest` (`:core-render`); updated `scripts/verify.sh` to run all 8 test suites.

### Verified
- All 8 module test tasks (12 test classes, **28 tests, 0 failures, 0 errors**) and `:app:assembleDebug` passed (APK size: 117,978,473 bytes; verified all bundled CC0 `.glb`/`.obj`/`.mtl`, shaders, and uncompressed `pose_landmarker_lite.task` inside APK).
- Note: Physical GPU/FPS/visual verification on OPPO F11 and iQOO Z10x requires attached hardware (0 ADB devices in this headless VM).

## [0.4.0-markerless-pose-combat] — 2026-12-29 (Prompt 4)

### Added
- **Offline MediaPipe Model Bundled:** Downloaded and bundled official `pose_landmarker_lite.task` (float16, 5,777,746 bytes, Apache-2.0, SHA-256 `59929e1d1ee95287735ddd833b19cf4ac46d29bc7afddbbf6753c459690d574a`) directly in `app/src/main/assets/models/` with `androidResources { noCompress += "task" }` (zero runtime network downloads).
- **MediaPipe Tasks Vision Integration (`0.10.32`):** `MediaPipePoseLandmarkerEngine` running `RunningMode.LIVE_STREAM` asynchronously with adaptive `numPoses` (`LOW=1`, `BALANCED=2`, `HIGH=3`) and automatic **GPU→CPU delegate fallback**.
- **33-Landmark Pose, Smoothing & Multi-Person Tracking (`:core-vision`):** `PoseLandmarkIndex`, `PoseLandmarkSmoother` (EMA with jump-reset), `MultiPersonPoseTracker` (IoU matching, stable `trackId`, TTL expiry), and `BodyRegionEstimator` (Head circle, Shoulders/Hips, Torso polygon, optional Limbs, Bounding Box — strictly `SCREEN_SPACE_2D`).
- **9-Step Hit Registration & Team Policy (`:core-game`, `:core-vision`):** `CombatHitResolver`, `HitboxConfig`, `TeamHitPolicy` (explicit team assignment primary; gated HSV torso color heuristic secondary — never raw RGB), `Friendly Fire ON/OFF`, and `LocalMatchAuthority` with headshots, crits, body/limb multipliers, friendly-fire blocking, and elimination notifications.
- **HUD & Settings:** Live 33-landmark skeleton & Head/Torso/Limb hitbox overlay, elimination banner, delegate/ms telemetry, and DataStore-persisted controls (`AUTO/CPU/GPU`, `RED/BLUE/FREE`, Friendly Fire, HSV Heuristic, Hitbox Scale, Min Confidence, Pose Overlay).
- **Unit Tests:** Added `CombatTeamPolicyTest` (`:core-game`) and `PoseCombatSystemTest` (`:core-vision`).
- **Model Provenance Docs:** Updated `docs/ASSET_LICENSES.md` and `ASSET_LICENSES.md`.

### Verified
- All 7 unit test suites and `:app:assembleDebug` passed; verified `pose_landmarker_lite.task` and `libmediapipe_tasks_vision_jni.so` inside `app-debug.apk`.
- Physical multi-person FPS/thermal/memory testing on OPPO F11 and iQOO Z10x requires attached hardware (0 ADB devices in this headless VM).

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
