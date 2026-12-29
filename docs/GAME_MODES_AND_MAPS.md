# ARMAX — All Game Modes, AI Bots & Modular Map System

**Developer:** `PRO.MYTH.74`  
**Version:** `0.10.0-all-game-modes`

---

## 1. Seven Playable Game Modes

| Code | Mode | Max Players | Teams | Core Mechanics |
|---|---|---|---|---|
| `01` | **Free For All** | 8 | No | Independent scoreboard, K/D stats, timer, score limit, configurable respawn, AI bots. |
| `02` | **Team Deathmatch** | 8 | Red vs Blue | Team balancing, team scores, friendly-fire protection, kill feed, MVP, countdown, team victory. |
| `03` | **Battle Royale** | 8 (compact) | Solo / Duo / Squad | Pre-match waiting, drop/spawn phase, loot collection (ammo/armor/medkit/bandage), 5-phase shrinking safe zone, elimination, **spectator mode**, winner screen, AI bots. |
| `04` | **Solo Survival** | 1 | No | Escalating waves mixing combat drones, AI raiders, and bosses; rewards & high score. |
| `05` | **Zombie Survival** | 4 | Co-op / Solo | `WALKER`, `RUNNER`, `BRUTE`, and `JUGGERNAUT` boss zombies with spawn/walk/run/attack/stagger animations, wave progression & survival rewards. |
| `06` | **Drone Combat** | 4 | Co-op / Solo | Flying `SCOUT`, `STRAFER`, `INTERCEPTOR`, and `VALKYRIE` boss drones with 4 movement patterns (`HOVER_BOB`, `SINE_STRAFE`, `ORBIT_CIRCLE`, `DIVE_TRACK`). |
| `07` | **Private Custom Match** | 8 | Configurable | Customize base mode, team size, player limit, duration, HP/armor, weapon restrictions, friendly fire, respawn, score limit, bot count/difficulty, map & environmental FX. |

---

## 2. Configurable AI Bot Difficulty (`BotDifficulty`)

Bots use real `WeaponCatalog` weapons and strictly obey the exact same `WeaponRestriction`, damage, reload, and team rules as players.

| Difficulty | Reaction | Accuracy | Strafe Speed | Damage Scale | HP Scale |
|---|---|---|---|---|---|
| `EASY` | 1.80s | 25% | 10°/s | 0.55× | 0.80× |
| `NORMAL` | 1.25s | 42% | 15°/s | 0.78× | 1.00× |
| `HARD` | 0.85s | 62% | 22°/s | 1.00× | 1.15× |
| `EXPERT` | 0.55s | 80% | 28°/s | 1.15× | 1.30× |

---

## 3. Compact Modular Arena Maps (`MapCatalog`)

Optimized for smooth OPPO F11 performance (no giant open-world memory bloat):

- **Cyber Bunker** (`INDOOR`, 40×40m) — CQC corridors, pillars, barricades, neon haze.
- **Outpost Yard** (`OUTDOOR`, 60×60m) — Containers, sandbags, balanced SMG/sniper lanes.
- **Tactical Range** (`TRAINING`, 35×35m) — Scope/recoil/bot calibration range.
- **Quarantine Lab** (`ZOMBIE`, 45×45m) — Containment tanks, airlocks, fog mist.
- **Sky Deck** (`DRONE`, 50×50m) — Rooftop helipad for vertical drone combat, night ops tint.
- **Ashford Sector** (`BR ZONE`, 120×120m) — Compact Battle Royale zone with 16 loot points, 10 cover blocks, and 5-phase safe zone shrink.

---

## 4. Honest Scope / Future Polish

- Enemies inside the AR camera view are rendered with crisp tactical holographic silhouettes, distinct HP/boss bars, animation states (`SPAWN`/`WALK`/`RUN`/`HOVER`/`ATTACK`/`STAGGER`), and live kill-feed/reward tracking. Full rigged skeletal 3D zombie/bot/drone GLB models can be imported via the Prompt 5 Meshy pipeline in a follow-up asset-polish pass.
- Physical multi-phone LAN testing (OPPO F11 + iQOO Z10x) remains pending attached hardware.
