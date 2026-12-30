# ARMAX — Premium UI & Customization System

**Developer:** `PRO.MYTH.74`  
**Version:** `0.12.0-premium-ui`

---

## 1. Visual Identity

- **Design Language:** Futuristic military tactical UI with dark obsidian/slate surfaces, holographic accent glows, corner bracket ticks, selective glassmorphism (`ArmaxGlassCard`), high-contrast typography, animated radar sweeps, and landscape-first responsive layouts tuned for **OPPO F11** (Android 11) and **iQOO Z10x** (Android 15).
- **Menu Themes (5):** `Obsidian Tactical`, `Neon Cyber`, `Arctic Recon`, `Desert Strike`, `Phantom Stealth`.
- **Accent Colours (6):** `Crimson`, `Holo Cyan`, `Amber Strike`, `Emerald Ops`, `Violet Pulse`, `Solar Gold`.
- **Typography (4 bundled + custom SAF):** `Tactical Sans`, `Cyber Mono`, `Command Serif`, `Compact Clean`, plus safe user-imported `.ttf`/`.otf` fonts via Storage Access Framework (`EconomyValidator.isSafeFontPath` + `AssetSecurityValidator`).
- **Scaling:** Font Size (`0.85x–1.25x`), UI Scale (`0.85x–1.15x`).

---

## 2. Complete 33-Screen Map

1. **Splash** (`SplashScreen`)
2. **Animated Loading** (`LoadingScreen` w/ radar sweep)
3. **Main Lobby** (`LobbyScreen` w/ wallet bar, squad slots & hub dock)
4. **Game Mode Selection** (`GameModesScreen`)
5. **Multiplayer Lobby** (`LanLobbyScreen`)
6. **Friends & Squad** (`FriendsSquadScreen` — SQLite `friends_squad`)
7. **Player Profile** (`ProfileScreen`)
8. **Inventory Vault** (`InventoryVaultScreen`)
9. **Weapon Collection** (`WeaponCollectionScreen` — all 30 weapons)
10. **Build Your Blaster** (`BlasterBuilderScreen`)
11. **Weapon Inspection** (`WeaponInspectionScreen` — 360° 3D turntable)
12. **Scope Customization** (`ScopeCustomizationScreen` — live reticle preview)
13. **Skin Collection** (`SkinCollectionScreen` — 90 shader skins, 10 themes)
14. **Character Customization** (`CharacterCustomizationScreen` — 6 suits + badges)
15. **Store** (`StoreScreen` — earn-only offline Credits & Shards)
16. **Currency Wallet** (`WalletScreen` + transaction ledger)
17. **Missions** (`MissionsScreen` — live offline stat tracking)
18. **Rewards** (`RewardsScreen` — claimable crates & milestones)
19. **Battle Pass** (`BattlePassScreen` — Season 1 *PHANTOM SECTOR*, 20 free tiers)
20. **Settings** (`SettingsScreen`)
21. **Audio Settings** (`SettingsTab.AUDIO`)
22. **Graphics Settings** (`SettingsTab.GRAPHICS`)
23. **Controls Settings** (`SettingsTab.CONTROLS`)
24. **HUD Editor** (`HudEditorScreen`)
25. **GPS / Radar Settings** (`SettingsTab.GPS_RADAR`)
26. **Match Loading Screen** (`MatchLoadingScreen`)
27. **Pre-Match Waiting Screen** (`PreMatchWaitingScreen`)
28. **In-Match HUD** (`UniversalArCombatScreen`)
29. **Pause Menu** (`PauseMenuOverlay` — pauses `modeEngine.step()`)
30. **Victory Screen** (`MatchOutcomeOverlay` victory state)
31. **Defeat Screen** (`MatchOutcomeOverlay` defeat state)
32. **Match Statistics** (`MatchStatsOverlay`)
33. **Results & Rewards** (`MatchResultsScreen`)

---

## 3. Interactive HUD Editor & 18 Controls

- **18 Controls:** `FIRE`, `ADS`, `RELOAD`, `SWAP`, `JUMP`, `CROUCH`, `SPRINT`, `HEAL`, `INVENTORY`, `MAP`, `RADAR`, `HEALTH`, `SHIELD`, `AMMO`, `KILL_FEED`, `TEAM_SCORE`, `MATCH_TIMER`, `COMPASS`.
- **Operations:** Drag & drop, resize (`0.60x–1.60x`), transparency (`20%–100%`), X/Y sliders (`5%–95%`), visibility toggle, Left/Right-Handed mirror, save custom named layouts, restore defaults.
- **4 Built-in Presets:** `Tactical 2-Finger`, `Claw 3-Finger`, `Pro 4-Finger`, `Left-Handed`.
