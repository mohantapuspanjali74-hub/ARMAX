# ARMAX — Game Reference Analysis

> **Project:** ARMAX  
> **Developer:** PRO.MYTH.74  
> **Platform:** Android (Landscape, minSdk 30 / Android 11, targetSdk 35 / Android 15)  
> **Core Rule:** Study mechanics, UX ergonomics, and visual presentation; implement **100% original ARMAX code, UI, naming, and licensed assets**. Never copy copyrighted art, proprietary code, or trademarked HUD graphics.

---

## 1. Executive Summary

ARMAX fuses four complementary genres into a single **100% offline-first, markerless Android AR FPS** with local LAN multiplayer:

| Reference | Core Strengths Studied | ARMAX Adaptation (Original) |
|---|---|---|
| **Light Wars AR** (Sunbird Creative Labs) | Camera-as-blaster AR, Solo Drone Waves + Bosses, FFA (4P) / Teams (6P), modular **Build Your Blaster** (optics, emitters, grips, lasers, cells), quick room codes | Markerless AR via CameraX + MediaPipe Pose + 3DoF IMU (ARCore optional); **offline** Wi-Fi Direct / hotspot LAN + QR pairing; expanded up to 8P local squad support; zero-internet requirement |
| **BGMI** (Battlegrounds Mobile India) | Tactical HUD editor (2/3/4-finger claw), granular scope sensitivity, loot/inventory weight & auto-pickup, multi-stage Safe Zone, **DBNO + Hold Revive + Recall Towers/Triple Recall**, crisp armor/med kit loop | Original ARMAX Tactical HUD with 3 draggable presets, independent Hip/ADS/2x/4x/6x/8x sensitivity, offline loot crates, 5-phase shrinking zone, DBNO bleed-out, hold-to-revive, and Recall Beacon |
| **Free Fire** | Snappy low-end mobile performance (runs smoothly on Helio P70), fast TTK, Revival Points / Cards, self-revive economy, compact quick-wheel heals, high-contrast hit markers & damage numbers | Engineered for **OPPO F11 (Helio P70, Mali-G72 MP3, 60 Hz)** Eco/Balanced profiles & **iQOO Z10x (Dimensity 7300, 120 Hz)** Ultra profile; snappy arcade-tactical feel & instant respawn/recall options |
| **Laser Tag Games** (Arena / Mobile) | Clear team silhouettes & LED color bands, hit-flash/invulnerability windows, audio-haptic tag feedback, creative modes (FFA, TDM, Elimination, Agent/VIP, Infection/Virus, Black Peter/Hot Potato) | Multi-layer hit feedback (screen flash, directional threat arc, haptic pulse, tag chime), friendly-fire HSV/team-band filter, offline modes designed for indoor rooms, rooftops, and private backyards |

---

## 2. Deep Analysis by Reference

### 2.1 Light Wars AR (Primary AR Laser-Tag Reference)

**What was verified:**
- Developed by Sunbird Creative Labs (Google Play listing & Dec 2026 coverage).
- **Camera AR concept:** Phone screen acts as live viewfinder + blaster; players stand/turn to aim at real friends or virtual drones.
- **Game Modes:**
  - *Solo:* Escalating computer-controlled drone waves with periodic boss encounters.
  - *Free-for-All:* Up to 4 players; last standing or highest score.
  - *Teams:* Up to 6 players (3v3); squad up nearby or via 4-letter room code.
- **Build Your Blaster (Key Differentiator):** "Own a part once and fit it on every blaster that takes it" — modular slots:
  - *Optics* (iron sight, holographic, red dot, magnifier/scope)
  - *Emitters* (beam/muzzle profile: rapid pulse, burst, heavy slug, scatter)
  - *Grips* (stability, ADS speed, recoil damp)
  - *Lasers* (hip-fire tightness, visual beam accent)
  - *Cells* (magazine capacity, heat/energy cooldown, reload speed)
- **Cosmetics & Progression:** Finishes, charms, beam styles, Tag Cards, pass XP track. (In Light Wars AR, internet is required and optional IAP/ads exist.)
- **Safety Framing:** Clear indoor/enclosed-yard disclaimer, consent notice, flashing-light warning.

**Key Gap ARMAX Solves:** Light Wars AR requires an active internet connection. ARMAX delivers the **entire loop 100% offline** (solo AI + local hotspot/Wi-Fi Direct LAN + QR join) and expands it with full **Battle Royale**, **Tactical Loadouts**, **Offline Sound/Model Studio**, and **strict non-ARCore fallback**.

### 2.2 BGMI (Tactical BR & Controls Benchmark)

- **Scope & ADS Mechanisms:** Toggle/Hold/Mixed ADS; separate sensitivity tables per optic (Camera, ADS, Gyroscope for No-Scope, Red Dot/Holo, 2x, 3x, 4x, 6x, 8x); scope reticle color/shape options; peek/lean optional toggle for claw players.
- **Inventory & Loot:** Backpack capacity/weight budget, ammo grouping (5.56 / 7.62 / 9mm / 12G), smart auto-pickup caps (e.g., 3 First Aids, 5 Bandages, 3 Energy Drinks), quick drop/swap.
- **Healing & Boost Loop:** Channel-based heals with movement/interrupt penalty:
  - Bandage (quick, small heal, cap 75%)
  - Medkit/First Aid (medium channel, restores to 75%/100%)
  - Energy Drink / Boost Bar (passive regen tick + minor speed boost)
- **Downed (DBNO), Revive & Recall:**
  - Knockdown state with bleed-out timer (progressively faster per knock).
  - Proximity Hold-to-Revive (interruptible).
  - Recall Tower / Recall Card second-chance redeployment in BR mode.
- **HUD Ergonomics:** Semi-transparent buttons, 2/3/4-finger claw presets, per-button drag/scale/opacity, left-side floating or fixed fire button, right-side swipe-aim + dedicated ADS fire.
- **Settings Architecture:** Graphics (Smooth/Balanced/HD + FPS cap), Controls (Layout/Sensitivity/Gyro), Audio (Master/SFX/Voice/UI), Haptics, Privacy/About.

### 2.3 Free Fire (Low-End Optimization & Pacing Benchmark)

- **Low-End Hardware Discipline:** Deliberately clean low-poly geometry, compact textures, minimal overdraw, and tight thermal budgets — critical reference for **OPPO F11 (Helio P70, Mali-G72 MP3)**.
- **Fast Pacing & Readability:** Snappy ADS transitions, high-contrast muzzle/tracer trails, crisp floating damage numbers (white = body, gold/crimson = headshot/crit), clear sound-cue compass pings.
- **Revive & Recovery Accessibility:** Revival Points + Revive Cards + Self-Revive token concept so casual backyard matches stay exciting with minimal downtime.
- **Weapon Customization & Presets:** Quick-swap weapon presets and simple skin/stat clarity without burying players in dense menus.

### 2.4 Laser Tag Games (Arena & Social Play Benchmark)

- **Core Tag Rules:** Brief post-hit invulnerability / shield recharge frames (prevents instant unfair melt-down in small rooms), reload/overheat rhythm, team LED color coding (Alpha Crimson vs Bravo Cyan vs Gold FFA).
- **Proven Arena Game Modes:**
  1. **Free-For-All (FFA):** Highest score or elimination target within timer.
  2. **Team Deathmatch (TDM):** 2 teams, configurable friendly-fire block (ARMAX uses HSV torso/shirt color check + host toggle).
  3. **Elimination / Last Squad Standing:** Limited lives per round.
  4. **VIP / Agent (Original: "Beacon Carrier"):** One player earns points per second while holding the virtual beacon; tagging transfers the role.
  5. **Infection / Virus (Original: "Outbreak Tag"):** Infected players convert tagged opponents before the timer expires.
- **Scoring & Medals:** Tags, Eliminations, Headshots, Accuracy %, Streak Bonus, Assists, Revives, MVP Card.

---

## 3. Feature Comparison & Original ARMAX Synthesis

| Subsystem | Light Wars AR | BGMI | Free Fire | Laser Tag | **ARMAX Decision** |
|---|---|---|---|---|---|
| **AR Camera** | Yes (online) | No | No | Hardware / App | **Offline CameraX + MediaPipe Pose + 3DoF/optional ARCore** |
| **Internet Needed** | Yes | Yes | Yes | No (local IR) | **Zero internet required (100% offline)** |
| **Multiplayer** | 4P FFA / 6P Teams | 100P Online | 50P Online | Arena Local | **2–8P Offline LAN (Hotspot / Wi-Fi Direct / QR Join)** |
| **Build Your Blaster** | Yes (5 part types) | Attachments | Skins/Parts | Hardware | **Modular Blaster Builder (Frame, Optic, Barrel/Emitter, Grip, Core/Cell, Laser)** using CC0 Kenney + Quaternius packs |
| **Scopes & Sensitivity** | Basic | Full (Red Dot–8x) | Full | Iron/Red Dot | **Iron / Red Dot / 2x / 4x / 8x** with independent ADS + Gyro sliders |
| **Healing / Revive / Recall** | Minimal | DBNO + Recall | Revive Pt/Card | Respawn/Base | **Quick-wheel heals + DBNO 30s + 5s Hold Revive + Recall Beacon** |
| **Battle Royale Zone** | No | Shrinking Zone | Shrinking Zone | Arena Timer | **Offline AR/GPS-optional 5-Phase Shrinking Zone + Supply Crates** |
| **HUD Customization** | Minimal | Deep (3+ presets) | Deep | Minimal | **3 Presets (2F / 3F / 4F Claw) + drag/scale/opacity editor** |
| **Squad Comms (Offline)** | Nearby | Online Voice | Online Voice | Shouting/Radio | **LAN Quick-Callout Pings (Enemy, Loot, Revive, Push, Hold) + optional local PTT** |
| **Rewards & Progression** | Season Pass/IAP | Ranked/Pass | Ranked/Pass | Scoreboard | **100% Local Offline XP, Badges, Armory Unlocks & Match History (No Ads/IAP)** |
| **Safety & Comfort** | 18+ Warning | Standard | Standard | Arena Rules | **Clear indoor/backyard safety prompt, flashing-light toggle, thermal guard** |

---

## 4. Visual Direction Synthesis (From Supplied UI References)

Based on the user's 7 supplied UI reference images (catalogued in `SUPPLIED_ASSET_INVENTORY.md`, **NOT bundled into the APK**), ARMAX adopts an **original Tactical Dark + Crimson + Signal Amber** aesthetic:

- **Primary Surface:** Matte Obsidian / Carbon (`#0D0E11`, `#16181D`, `#20232B`) with subtle procedural **topographic contour line** background (drawn natively in Jetpack Compose Canvas — zero external copyrighted bitmap!).
- **Primary Accent:** **ARMAX Crimson** (`#FF3B47`) for active mode cards, primary combat highlights, enemy alerts, and ready indicators.
- **Secondary Accent:** **Tactical Amber/Gold** (`#F5B942`) for primary Deploy/PLAY CTAs, level badges, headshot crits, and unlock milestones.
- **Friendly / AR Telemetry Accent:** **Signal Cyan** (`#2CE6D6`) for squad markers, AR lock indicators, shield/cell bars, and safe zone outlines.
- **Typography:** High-contrast condensed uppercase headers + clean sans body + tabular monospace numerals for ammo, timer, ping, FPS, and coordinates.
- **Lobby Layout (Landscape):**
  - Top bar: Brand mark (`ARMAX` + `PRO.MYTH.74`), horizontal tabs (`PLAY | BLASTER | ARSENAL | STATS | SETTINGS`), offline player level/callsign & LAN indicator on right.
  - Left column: Stacked numbered mode selector (`01 SOLO OPS`, `02 FFA`, `03 TEAM DEATHMATCH`, `04 BATTLE ROYALE`, `05 CUSTOM LAN`).
  - Center stage: 3D/2.5D hero blaster preview + squad ready slots (`1/4` or `1/8`).
  - Right column: Local offline daily objectives / active loadout card + high-visibility **DEPLOY / HOST / JOIN QR** CTA block.
- **Settings Layout (Landscape):** Left category rail (`GRAPHICS | CONTROLS | AR & TRACKING | AUDIO | HAPTICS | ABOUT`), right clean two-column stepped toggles (`< LOW | BALANCED | ULTRA >`) and thin precision sliders over topographic dark backdrop, bottom `SAVE` / `RESET`.

---

## 5. Safety & Fair-Play Guidelines for ARMAX

1. Always display a concise one-time safety reminder before live camera AR combat: play only in clear, consenting private indoor or enclosed outdoor areas; watch surroundings while turning.
2. Provide a **Reduced Flash** toggle in Settings → Graphics/Accessibility (limits full-screen muzzle/damage strobe intensity).
3. Avoid realistic violence styling where laser-tag/tactical simulation clarity works better; clear colored team outlines and hit chimes improve safety and fun.
4. Keep player privacy absolute: **no camera frames ever leave the device**, no analytics beacons, no cloud accounts, and no internet permission required for core gameplay.
