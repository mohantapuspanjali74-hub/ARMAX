# ARMAX — Economy, Currency & Progression System (`0.14.0-economy-progression`)

**Developer:** `PRO.MYTH.74`  
**Billing Policy:** 100% offline, **zero real-money purchases**, zero cloud dependencies. All currencies, passes, crates, and store unlocks are earned strictly through gameplay.

## 1. Original Currencies & Canvas Artwork (`core-theme/CurrencyEmblems.kt`)
- **AR Coins (`ARC`):** Hexagonal gold tactical emblem — common currency earned from matches, daily/weekly missions, login streak, achievements, and milestones.
- **Diamonds (`DMD`):** Faceted crystalline cyan emblem — premium-style progression currency earned from wins, achievements, milestones, passes, and crates.
- **Blaster Tokens (`BTK`):** Crosshair-core crimson/amber emblem — spent on blaster customization, attachments, scope cosmetics, special skins, and Blaster Core Crates.

## 2. Dual Pass Architecture
- **Elite Pass (Season 1: PHANTOM SECTOR):** 20-tier seasonal free reward track unlocked by **Player XP** (AR Coins, Diamonds, Blaster Tokens, Supply Crates, Apex Vault).
- **Unique ARMAX Pass:** 10-tier collectible progression track unlocked by **Pass Points (`PP`)** earned from matches, mastery, missions, and achievements — grants exclusive unlocks (`scope_reticle_nova`, `crosshair_cyber_tri`, `theme_neon_cyber`, `skin_plasma_rail`).

## 3. Progression & Reward Systems
- **Player Level & XP** (`XpProgression`: 500 XP/level)
- **Weapon Mastery (`weapon_mastery` table):** Per-weapon XP, kills, matches, levels 1–10 (`Rookie` → `ARMAX Sovereign`), claimable level-up rewards.
- **7-Day Daily Login Streak:** Offline local-date key (`login_YYYY-MM-DD`), rolls over day 1–7, strictly claimable once per calendar day.
- **Daily Missions (4) & Weekly Missions (4):** Keyed by local date (`daily_YYYY-MM-DD_*`) and ISO week (`weekly_YYYY-W##_*`).
- **Achievements (12)** & **Kill/Survival Milestones (6)** backed by live SQLite profile & survival stats.
- **Reward Crates (4 types, `reward_crates` table):** `AR Supply Crate`, `Blaster Core Crate`, `Diamond Vault`, and `Apex Mythic Crate` — 1 starter Supply Crate seeded via `INSERT OR IGNORE`, deterministic-weighted opening grants currency + rare cosmetic unlocks inside one transaction.
- **Offline Leaderboard:** Local player dynamically ranked against seeded AI rivals by Rating (`level*90 + xp/15 + kills*8 + wins*45`).

## 4. Transactional Storage & Anti-Duplication Guards (`ArmaxLocalDatabase`)
- Every balance mutation, store purchase, reward claim, daily login check-in, crate open, and weapon mastery update executes inside **`db.beginTransaction()` → `setTransactionSuccessful()` → `endTransaction()`**.
- **`EconomyValidator`** prevents negative balances, integer overflow (`MAX_BALANCE = 999_999_999`), negative purchase costs, and duplicate reward claims (`claimed_rewards` `PRIMARY KEY` + `CONFLICT_IGNORE`).
- **Save Integrity Checksum:** Wallet balances are hashed with SHA-256 (`checksum` column on `wallet_state`) so tampered or corrupted rows are flagged (`integrityOk = false`) and mutations are safely refused.

## 5. Offline Store Categories (26 Items)
`WEAPON_SKIN`, `CHARACTER`, `ATTACHMENT`, `SCOPE`, `UI_THEME`, `CROSSHAIR`, and `CUSTOMIZATION` (consumable Reward Crates). All priced strictly in AR Coins, Diamonds, and/or Blaster Tokens.

## 6. Verification Scope
- **Verified in headless VM:** Pure-Kotlin unit tests in `EconomyProgressionTest` (5 tests) and `EconomyAndFontTest` (4 tests), full multi-module Gradle build, and debug APK packaging.
- **Pending physical device hardware QA (OPPO F11 & iQOO Z10x):** Multi-restart persistence walk-through, crate opening visual polish, and full-match progression telemetry.
