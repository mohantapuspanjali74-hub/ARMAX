# ARMAX — Light Wars AR "Build Your Blaster" Research & Design

> **Developer:** PRO.MYTH.74  
> **Date:** 2026-12-29  
> **Purpose:** Translate proven mobile AR blaster-building workflows into an original, offline-first, zero-pay-to-win ARMAX 3D Weapon Workshop.

---

## 1. Key Findings from Light Wars AR (`com.lasertag.lightwars`)

Public Google Play listings, developer guides, and community write-ups highlight five core pillars in Light Wars AR's **Build Your Blaster** system:

1. **Own-Once, Fit-Everywhere Modularity:** Parts (optics, emitters, grips, lasers, energy cells) are unlocked once and reused across every compatible blaster frame rather than duplicated per gun.
2. **Clear Mechanical vs. Cosmetic Separation:** Functional attachments shift combat feel (damage, mag size, rate of fire, aiming), while finishes, charms, beams, and tag cards remain purely cosmetic.
3. **One-Change Comparison Discipline:** Community/official guides emphasize comparing **base stats vs. one-part changes** (e.g., *Viper* high cadence/mag vs. *Onyx* high damage/precision) before locking a loadout.
4. **In-Space / Standalone Preview Flow:** Players inspect weapons in a dedicated armory workbench before taking them directly into Solo practice or squad matches.
5. **Compatibility Rules & Armory Rules:** Not every blaster accepts every slot; matches can inspect or standardize stats.

*(Reference sources checked: Google Play listing for Light Wars AR: Laser Tag Party, BinkBink AR guide, 2026-12-29. Zero proprietary artwork, branding, or UI code is copied.)*

---

## 2. How ARMAX Matches & Exceeds Light Wars AR

| Capability | Light Wars AR Pattern | ARMAX Implementation (`0.7.0-build-your-blaster`) |
|---|---|---|
| **Offline-First** | Internet required for cloud account/armory | **100% offline** SQLite (`blaster_loadouts`) + DataStore |
| **3D Workbench Camera** | Rotate/inspect | **360° orbit + pinch/button zoom (`0.55x–3.2x`) + Pan mode + Reset View** |
| **Animated Previews** | Idle/preview | **Idle bob + Fire recoil + Reload roll/dip + Animated Inspect turntable** |
| **Modular Slots** | Optics, emitters, grips, lasers, cells | **9 real slots:** Body Shell, Barrel, Stock, Optic (Red Dot / Holo / 4x / 8x), Mag, Grip, Laser, Decorative (Bayonet / Bipod / Tripod / Shell Holder), plus **Materials, Colours & Skins** |
| **Real 3D Visuals** | Custom blaster meshes | **30 unique CC0 weapon frames + 15 CC0 Quaternius `.obj` attachments + 11 Kenney `.glb` shells/mags** rendered live in OpenGL ES 3.0 |
| **Stat Balancing** | Core stats comparison | **8 balanced stats:** Accuracy, Recoil, Fire Rate, Reload Time, Range, Stability, Magazine Capacity, ADS Speed + **signed `+`/`−` delta comparison** |
| **Saved Builds & Sharing** | Active loadout slots | **Save, Rename, Duplicate, Delete, Equip, Compare, Reset, and offline `ARMAX-B1:` Export/Import/Share** |
| **AR Preview** | Transition to AR match | **One-tap `AR PREVIEW`** launches live CameraX + GLES 3.0 first-person view with your exact custom build, parts, material, colour & skin |

---

## 3. Balancing Rules

- **Cosmetics are strictly non-gameplay:** Materials, Colour Swatches, Skins, and pure Decorative charms affect visuals only (zero pay-to-win stats).
- **Every mechanical gain carries a tradeoff:**
  - *Extended Mag (`+12` rounds)* adds `+0.35s` reload time.
  - *Heavy Focused Barrel (`+4 DMG`, `+20m range`)* slows ADS by `+30ms`.
  - *Longbow 8x Scope (`+55m range`)* slows ADS by `+95ms`.
  - *Tactical Stock (`−18% recoil`, `+0.10 stability`)* slightly slows sprint/ADS (`+18ms`).
  - *Quick-Swap Cell (`−0.45s reload`)* reduces mag by `−2` rounds.
- **Compatibility gating:** Pistols omit `STOCK`/`GRIP`/`DECORATIVE`; RPG Launchers restrict to `OPTIC`/`CELL`/`DECORATIVE`; Heavy Blasters omit barrel swaps.

---

*Maintained by **PRO.MYTH.74**.*
