# ARMAX — Inventory, Healing, Revive & Survival System

**Developer:** `PRO.MYTH.74`  
**Version:** `0.11.0-inventory-survival`

---

## 1. Layered Vitals System

Incoming damage resolves in strict tactical order:
1. **Shield** (energy layer, max `50`, restored by **Shield Cells**) absorbs first.
2. **Armor** (ballistic vest, max `100`, restored by **Armor Repair Kits**) absorbs `50%` of remaining damage until depleted.
3. **Health** (max `100` / custom rule cap) takes the remainder.
4. **Boost** (`0–100`, filled by **Energy Drink**) triggers gradual passive health regeneration.

At `0 HP`:
- **Squad/Co-op Modes (BR Duo/Squad, TDM, Zombie/Drone co-op):** Enters **DBNO** (Knocked) state with bleed-out timer scaled by knock count.
- **Solo Modes (Solo Survival, BR Solo, FFA):** Immediate elimination (unless Recall Beacon is available in BR).

---

## 2. Six Medical Items & Timed Channeling

| Item | Restores | Cap | Duration | Weight | Interrupted By |
|---|---|---|---|---|---|
| **Medical Kit** | +100 HP | 100 | 6.0s | 8 | Damage / Fire / Cancel |
| **First-Aid Kit** | +75 HP | 75 | 4.5s | 5 | Damage / Fire / Cancel |
| **Bandages** | +15 HP | 75 | 3.0s | 2 | Damage / Fire / Cancel |
| **Energy Drink** | +40 Boost (passive +2 HP/2s regen) | 100 | 3.5s | 3 | Damage / Fire / Cancel |
| **Shield Cell** | +35 Shield | 50 | 2.5s | 3 | Damage / Fire / Cancel |
| **Armor Repair Kit** | +50 Armor | 100 | 3.5s | 5 | Damage / Fire / Cancel |

Items are **never consumed on interruption** — only when the channel timer reaches `100%`.

---

## 3. Inventory, Rarity, Loot Crates & Death Crates

- **Rarity Tiers:** `COMMON` (grey), `UNCOMMON` (green), `RARE` (blue), `EPIC` (purple), `LEGENDARY` (gold).
- **Backpack Tiers:** `LV1` (`50` wt), `LV2` (`75` wt), `LV3` (`105` wt).
- **Equipment Slots:** Helmet, Vest, Backpack, Recall Beacon.
- **Weapon Slots:** Primary & Secondary with instant swap.
- **Operations:** `Pickup` (capacity + duplicate checked), `Drop` (creates world drop crate), `Swap`, `Use`, `Discard`.
- **Death Crates:** Eliminating an enemy or player spawns a `DEATH_CRATE` containing real medical items, ammo, and utility gear.

---

## 4. Revive, Recall Stations & Recall Beacons

- **Teammate Revive:** Hold/channel `5.0s` while teammate is `DBNO`. Interruption resets progress safely without consuming items. Completion restores teammate to `ALIVE` at `25 HP`.
- **Recall Stations:** Fixed arena stations usable by living teammates to redeploy an eliminated squadmate (charges + cooldown cycle).
- **Recall Beacons:** Consumable rare loot item granting a single self-redeploy in Battle Royale.
- **Mode Rules (`ModeSurvivalRules`):** Automatically adapts DBNO, Revive, Recall Station, and Respawn behavior per game mode.

---

## 5. Host-Authoritative Validation (LAN)

Every inventory, heal, shield, armor, loot crate, death crate, revive, and recall action is strictly validated on `HostAuthoritativeEngine`:
- Prevents **duplicate pickups** (`claimedLootIds` atomic check).
- Prevents **duplicate rewards** (match victory issued once).
- Rejects **invalid item usage** (insufficient stock, already at max HP/shield/armor, eliminated state).
