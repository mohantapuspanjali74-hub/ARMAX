# ARMAX — Supplied Asset Inventory

> **Source Folder:** Google Drive `ARMAX` (`https://drive.google.com/drive/folders/1yr__Qmd84ktpV92D1QvaWIZc2eF-2r7L`)  
> **Inspected:** 2026-12-29 (17 files, ~28 MB compressed, **all downloaded & inspected successfully**).  
> **Local Workspace Check:** No pre-existing local asset files were present in `/home/antigravity` prior to initialization.

---

## 1. Archive & Media Inventory

| # | File Name | Drive ID | Size (Bytes) | Contents Summary | License Found in Archive | Repo Action |
|---|---|---|---|---|---|---|
| 1 | `kenney_blasterKit.zip` | `1hyglC6wGXwWQoHywHCQ7Br4grYF_Lz7K` | 1,220,830 | **19 GLB** (+19 OBJ/MTL/FBX/DAE/STL), **96 PNG** side & isometric blaster icons (`blasterA`–`N`, `clipA`, `foamBulletA/B`, `targetA/B`), `Preview.png` | **YES — CC0 1.0** (`License.txt`, Kenney) | **EXTRACTED & REUSED** → `assets/models/kenney_blaster_kit/`, `assets/icons/blasters/`, 3 starter GLBs in `app/src/main/assets/models/` |
| 2 | `Ultimate Gun Pack by Quaternius.zip` | `1TTsE7mR4E8u1I5knj_XQwD2_EhY74STl` | 7,362,239 | **55 models** (40 weapons + **15 modular accessories**: Bayonet, Bayonet_2, Bipod, Flashlight, Grip, Scope_1/2/3, Silencer_1/2/3/long/Short, Stock, Tripod) in `.blend`, `.fbx`, `.obj`/`.mtl` | **YES — CC0 1.0** (`License.txt`, @Quaternius) | **EXTRACTED & REUSED** → `assets/models/quaternius_accessories/` + `assets/models/quaternius_weapons/` (OBJ/MTL) |
| 3 | `Ultimate Guns Pack-glb.zip` *(Copy 1)* | `1cB6Pxyy_cIGGz6UW3nVn0EkP8JT1GxU6` | 555,477 | **25 GLB** models (Assault Rifle variants, Bullpup, Pistols, Revolvers, Shotguns, Snipers, SMGs, `Scope.glb`, `Bayonet.glb`, `Bipod.glb`, `Tripod.glb`). Appears to be a GLB export matching the CC0 Quaternius pack. | None inside zip *(verify exact source attribution)* | **STAGED ONLY** — confirm provenance before shipping (prefer exporting straight from CC0 archive #2 if uncertain) |
| 4 | `Ultimate Guns Pack-glb.zip` *(Copy 2)* | `1AuJMM8zg0Z2iJ0FLuLRi7eKKvRjnUYbF` | 555,477 | **DUPLICATE** — byte-identical to Copy 1 (MD5: `da7f79e133b6916039695bbed40a931c`) | None inside zip | **SKIPPED** (duplicate) |
| 5 | `Flat Guns East.zip` | `1fJXwAALJcQ252Hpf5cIuk1k5dHPxDbcj` | 1,536,969 | **10 weapons** in GLB, rigged FBX, OBJ/MTL & `.blend` (`Pistol_Compact/Full_East`, `Rifle_Assault/Battle_East`, `SMG_Compact/Full_East`, `Shotgun_Auto/Pump_East`, `Sniper_Material/Rifle_East`) | None inside zip | **HOLD** pending license confirmation |
| 6 | `low_poly_guns_fbx.zip` | `1vW_1uRvrpYP3GEoX2eE2zmf_WlwRYChm` | 2,378,727 | ~29 FBX models (`fusil`, `pistols`, `shotguns`, `snipers`, `subfusil`, `flamethrower`) + `uv_palette.png` + `guide.jpg` | None inside zip | **HOLD** pending license confirmation (FBX also needs GLB conversion) |
| 7 | `low_poly_guns_obj.zip` | `1XAhQd06l9TtMKqKY3hX-HSUosEwNOv6c` | 1,401,418 | OBJ mirror of #6 (`all_guns.obj`, `desert_template.obj`, 29 weapons, `uv_palette.png`) | None inside zip | **HOLD** pending license confirmation |
| 8 | `Low Poly Weapons Pack-zip.zip` | `1t33oOpD3mo3Df-EftOdklKdKG9U1GTGx` | 439,216 | **21 OBJ/MTL** + 1 FBX (Assault Rifles, Pistols, Revolvers, Shotguns, Sniper Rifles, **Ammo Boxes** for AR/Pistol/Shotgun/SMG/Sniper) | None inside zip | **HOLD** pending license confirmation |
| 9 | `LowPolyGunAssets.zip` | `1Pe21Uz0lDZGExuQvhrzkHWihmdoMXND7` | 116,909 | **10 FBX** rifles (AK12, AK47, AR15, AR70, AUG, FAMAS, F2000, SCAR, L85A1, M16A1) + 2–3 PNG texture skins each + `readme.txt` (`datguyjack.itch.io`) | `readme.txt` present; **no license text** | **HOLD** pending creator license confirmation |
| 10 | `Snake's Authentic Gun Sounds And More.zip` | `1BpGiklEnHYNw_bOxZGkMt7WyzGbOupvP` | 11,695,802 | **71 WAV + 71 MP3** (Full Sound, Isolated, Reloads/Cycling & More for `.22LR`, `5.56`, `7.62x39`, `7.62x54R`) | None inside zip *(note: Snake's Authentic Gun Sounds is commonly CC0 on itch.io, but verify creator terms before release!)* | **HOLD** pending license verification; will convert chosen cues to `.ogg` / `.wav` mono 22–44 kHz |

---

## 2. Supplied UI & Visual Reference Images *(DO NOT SHIP IN APK)*

All 7 images were visually inspected and used **strictly for layout, hierarchy, and color palette inspiration**:

| # | File Name | Drive ID | Size (Bytes) | Visual / Layout Observation | How ARMAX Adapts It (Original) |
|---|---|---|---|---|---|
| 11 | `272b874dd330a68194ce83167985809e.png` | `1aJAsp_TuQ9zfBE-6ghJapUbobEHyFRUA` | 482,655 | Dark matte lobby, crimson active mode card on left (`01..05`), center hero + ready slots, right challenges/squad `1/4` + big CTA | Primary inspiration for ARMAX `:feature-lobby` layout & Crimson (`#FF3B47`) accent |
| 12 | `original-be03505a348768cad78829a1755c8eb4.png` | `1qKbwki2fA-8htU7fliDExF5c8f7xed4j` | 506,474 | Diagonal crimson split, high-contrast gold/yellow `PLAY` button, compact top currency/level/settings bar | Inspiration for ARMAX Tactical Amber (`#F5B942`) primary CTA & angled cuts |
| 13 | `IMG_3fa9de8b-1dd3-4fc8-bc44-abae7014503e.jpg` | `1dw-U3UoWhyiWujZxqXz4cF4b_T46__t6` | 29,685 | Clean loadout screen: left class/preset selector + perks, center hero, right white silhouettes (`PRIMARY / SIDEARM / GADGET`) | Inspiration for `:feature-blaster` using CC0 Kenney white-silhouette/side icons |
| 14 | `IMG_6ec3b032-aa50-423d-9ee9-cfff198c6e63.jpg` | `18h8_LUst60d9oiYhqKxOqVIv1SdyjZK1` | 19,451 | Dark blurred settings modal, left vertical tabs with orange active tab, `< OFF >` steppers, thin sliders, `SAVE / RESET` footer | Inspiration for `:feature-settings` interaction ergonomics |
| 15 | `IMG_a51d194c-ac62-47fd-ac55-c728e9f3913d.jpg` | `1dDxWODKmJhdwlqJ3YTdb8je7ZTUhsoL-` | 25,204 | Diagonal monochrome/red Battle Royale lobby with bold condensed display title & progress bars | Inspiration for ARMAX typography hierarchy & BR mode styling |
| 16 | `IMG_a8348561-6dc8-4d53-b216-7b70f541b6ec.jpg` | `1uwlgmuiRw6NOexseSz9ZklPW-eRQoCgX` | 36,987 | Mobile shooter lobby with corner amber `BATTLE` button & left stacked event/mode cards | Layout reference for corner thumb reachability in landscape |
| 17 | `IMG_b57c5a5c-908f-45b1-b8ac-865256a474ff.jpg` | `1I-ei_WLE1pjABZISKSBt7uAz7dd9BF0g` | 17,868 | Dark matte settings grid over subtle **topographic contour lines** | Inspired our **original procedural Compose Canvas topographic backdrop** in `:core-theme` |

---

## 3. Recommended Reuse Strategy

1. **Immediate (Phase 1, 100% CC0 Cleared):**
   - Use **Kenney Blaster Kit** GLBs (`blasterA`–`N`, `clipA`, `targetA/B`) for AR laser-tag blaster frames and floating Solo Ops targets.
   - Use **Kenney Side PNGs** for clean loadout silhouettes in `:feature-blaster`.
   - Use **Quaternius OBJ/MTL weapons & accessories** (`Scope_1/2/3`, `Silencer_*`, `Grip`, `Flashlight`, `Bayonet`, `Bipod`, `Stock`, `Tripod`) for the **Build Your Blaster** modular attachment system!
2. **After License Sign-Off (Phase 2–5):**
   - Verify & record written/store-page license URLs for `Snake's Authentic Gun Sounds`, `Flat Guns East`, `Low Poly Weapons Pack`, `low_poly_guns_*`, and `LowPolyGunAssets` before moving any files from Drive into `app/src/main/assets/`.
3. **Never Bundle:**
   - Do **not** commit or bundle the 7 UI reference images (`.png`/`.jpg`) or duplicate zip archives into the Android APK.
