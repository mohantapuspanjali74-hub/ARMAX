# ARMAX — 3D Engine, Meshy & Asset Pipeline

> **Developer:** PRO.MYTH.74  
> **Primary 3D Engine:** Direct OpenGL ES 3.0 (`:core-render`)  
> **Visual North Star:** **Kenney Blaster Kit** — clean, readable low-poly silhouettes, crisp flat/stepped materials, high-contrast accent rails, and bold mobile readability (inspired by the supplied UI references & blaster aesthetic).

---

## 1. Free & Open 3D Asset Source Evaluation

Verified **2026-12-29**:

| Source | License | Best For | Verification Notes |
|---|---|---|---|
| **Kenney (`kenney.nl`)** — *Blaster Kit 1.0* *(already bundled)* | **CC0 1.0** | Blasters, energy clips, darts, arena targets, side silhouettes | Verified `License.txt` inside archive. Clean PBR `baseColorFactor` materials — **zero textures needed**, ~18–67 KB per GLB! Primary ARMAX visual benchmark. |
| **Quaternius (`quaternius.com`)** — *Ultimate Guns*, *Sci-Fi Modular Guns*, *Zombie Apocalypse Kit*, *Animated Robot Pack* | **CC0 1.0** | Scopes, silencers, grips, flashlights, low-poly zombies, enemy rigs, survival props | Ultimate Guns Pack verified `License.txt` inside archive. Check individual pack `License.txt` before bundling Zombies/Robots/Props. |
| **Poly Haven (`polyhaven.com`)** | **CC0 1.0** | PBR concrete/metal/tactical textures, ground/arena props, studio HDRI lighting references | All assets & API CC0. Downscale textures to 256×256 (`LOW`) or 512×512 (`BALANCED`/`HIGH`) before mobile packing. |
| **OpenGameArt (`opengameart.org`)** | **Per-asset (CC0 / CC-BY / GPL / etc.)** | Occasional icons, SFX, stylized props | **Verify every individual listing!** Never assume CC0. Avoid GPL/NC licenses for APK assets; log attribution in `ASSET_LICENSES.md`. |

---

## 2. Meshy AI Source Asset Generation & 9-Step Processing Pipeline

**Rule:** Meshy-generated models (Text-to-3D / Image-to-3D) are **SOURCE ASSETS ONLY** — never drop raw exports directly into production APKs! Check commercial licensing on your active Meshy plan before shipping generated assets publicly.

### Recommended Generation Categories & Budgets

| Category | Style Prompt Keywords (Kenney-aligned) | Target Tri Budget (`LOD0` / `LOD1` / `LOD2`) | Texture Target |
|---|---|---|---|
| **Blasters & Guns** | *clean low-poly tactical sci-fi blaster, chunky silhouette, matte charcoal & crimson/amber trim, sharp bevels* | 2,500 / 1,200 / 600 | 512×512 atlas or vertex/factor colors |
| **Scopes & Attachments** | *modular low-poly reflex sight / suppressor / foregrip, flat rails* | 400–800 / 250 / 120 | 256×256 |
| **Zombies & Enemy Characters** | *stylized low-poly tactical zombie / armor trooper, T-pose, clear head/torso silhouette* | 3,500 / 1,800 / 900 | 512×512 |
| **Drones** | *compact quad/eye security drone, glowing cyan/crimson visor* | 1,200 / 600 / 300 | 256×256 + emissive |
| **Props & Decorative** | *supply crate, recall beacon tower, cover barricade, sci-fi lantern* | 600–1,500 / 400 / 200 | 512×512 (shared atlas) |

### Mandatory 9-Step Post-Processing Pipeline

1. **Geometry Inspection:** Check watertightness, flipped normals, floating vertices, non-manifold edges, and origin pivot (grip at `(0,0,0)` for weapons; feet at `y=0` for characters).
2. **Polygon Optimization (Retopo / Decimate):** Reduce raw Meshy output down to target mobile triangle budgets (`ModelFormatValidator` warns above `LOW=6k`, `BALANCED=15k`, `HIGH=30k`).
3. **UV Correction:** Remove overlapping shells, pack efficiently, ensure `TEXCOORD_0` lies cleanly inside `[0, 1]`.
4. **Texture Preparation:** Convert heavy 2K/4K PNGs to **512×512** (or **256×256** for accessories), PNG/WebP now, KTX2/Basis Universal planned for Phase 6 texture compression.
5. **Material Creation:** Prefer flat `baseColorFactor` + roughness/metallic scalars (Kenney style — zero texture fetches on OPPO F11!) or a single packed albedo texture.
6. **Rigging (Characters/Zombies/Blasters):** Simple humanoid armature for characters/zombies (root, hips, spine, head, limbs) or rigid socket empties (`muzzle`, `optic_rail`, `underbarrel`, `mag`) for blasters.
7. **Animation Preparation:** Keep clips compact (`idle`, `walk`, `attack`, `hit`, `die`; for weapons: procedural recoil/sway/reload handled directly in Kotlin!).
8. **LOD Generation:** Export `LOD0` (`HIGH`), `LOD1` (`BALANCED`), and `LOD2` (`LOW`) variants registered in the ARMAX `AssetCatalogue`.
9. **Runtime Compatibility Test:** Run `ModelFormatValidator` + JVM parser test (`GlbParser` / `ObjParser`) + verify visual framing on **OPPO F11** (`LOW`/`BALANCED`) and **iQOO Z10x** (`HIGH`).

---

## 3. Supported Runtime Asset Formats

| Format | Status in `:core-render` | Primary Use |
|---|---|---|
| **`.glb` (glTF 2.0 binary)** | **Supported (Primary)** — `GlbParser` | Weapons, targets, props, Meshy processed exports, Kenney Blaster Kit |
| **`.gltf` (JSON)** | **Supported (Validation & metadata)** — `GltfJsonParser` (embedded/data-URI or external `.bin`) | Development/inspection exports |
| **`.obj` + `.mtl`** | **Supported** — `ObjParser` | Quaternius CC0 scopes, suppressors, grips, flashlights |
| **`.png`** | **Supported** | Blaster icons, skins, textures |
| **`.ktx2` / Basis** | **Catalogued / Future Decoder Seam** | GPU-compressed textures (planned once native Basis decoder added) |
| **`.wav` / `.ogg`** | **SAF Import Validated** | Custom SFX/BGM overrides |
| **`.ttf` / `.otf`** | **SAF Import Validated** | Custom HUD/UI typography |
| **`.json`** | **SAF Import Validated** | Custom UI theme palettes |
| **Scripts (`.js`, `.py`, `.sh`, `.dex`, `.so`, `.jar`, `.apk`)** | **BLOCKED (Never Executed)** | Rejected immediately by `ModelFormatValidator` / `ArmaxAssetManager` |

---

## 4. 2.5D & Low-End Visual Effects Strategy

- **Parallax & Layered Backgrounds:** Procedural topographic Compose layers shifting with subtle IMU tilt (`TacticalParallaxLayer`).
- **Holographic Panels:** Clean scanline/edge-shimmer accent borders (`HolographicPanel`) with zero heavy shader blur.
- **Pooled Particle System (`ParticleSystemEngine`):** Caps active particles to `QualityProfile.maxParticles` (`LOW=16`, `BALANCED=36`, `HIGH=72`):
  - `MUZZLE_SPARK`, `ENERGY_PROJECTILE` (tracer bolt trails), `IMPACT_SPARK`, `SMOKE`, `EXPLOSION`, `MOTION_TRAIL`.
- **Dynamic Lighting & Contact Shadows:** Vertex/fragment Lambert + optional Fresnel rim light (`uRimStrength = 0.0` on `LOW`, `0.65` on `HIGH`) + lightweight projected shadow ellipse beneath floating targets/props (avoids expensive shadow maps on Mali-G72 MP3!).
