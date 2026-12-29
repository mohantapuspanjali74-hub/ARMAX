# ARMAX — Asset Licenses & Attribution Ledger

> **Maintainer:** PRO.MYTH.74  
> **Policy:** Only assets with **verified permissive licenses** (CC0, Apache-2.0, MIT, BSD, or original PRO.MYTH.74 works) may be bundled into ARMAX APKs or committed under `app/src/main/assets/`. All unverified assets remain quarantined outside the build until their creator license is confirmed.

---

## 1. Verified Assets Bundled / Committed in Repository

| Asset Pack | Creator / Source | License | Proof Location | Bundled in APK? |
|---|---|---|---|---|
| **Blaster Kit (1.0)** (19 GLB models, 19 Side PNG icons) | Kenney (`www.kenney.nl`) | **CC0 1.0 Universal (Public Domain)** | `assets/models/kenney_blaster_kit/License.txt` | **YES — bundled subset** (`blaster{A,B,C,D,E,F,G,H,K,L,M}.glb`, `target{A,B}.glb`, `clipA.glb`, `foamBullet{A,B}.glb`) in `app/src/main/assets/models/` |
| **Ultimate Gun Pack** (55 OBJ/MTL weapons & accessories) | @Quaternius (`patreon.com/quaternius`) | **CC0 1.0 Universal (Public Domain)** | `assets/models/quaternius_accessories/License.txt` & `assets/models/quaternius_weapons/License.txt` | **YES — bundled 23 unique weapons** (`weapons/`) + **15 attachments** (`attachments/`: `Scope_{1,2,3}`, `Silencer_{1,2,3,Short,long}`, `Stock`, `Grip`, `Flashlight`, `Bayonet`, `Bayonet_2`, `Bipod`, `Tripod`) |
| **MediaPipe `pose_landmarker_lite.task`** (float16, 5,777,746 bytes, SHA-256: `59929e1d1ee95287735ddd833b19cf4ac46d29bc7afddbbf6753c459690d574a`) | Google MediaPipe Models (`https://storage.googleapis.com/mediapipe-models/pose_landmarker/pose_landmarker_lite/float16/latest/pose_landmarker_lite.task`) | **Apache-2.0** | Downloaded 2026-12-29 from official Google MediaPipe bucket | **YES — bundled locally** in `app/src/main/assets/models/` (`noCompress += "task"`, 100% offline) |
| **ARMAX GLSL Shaders** (`camera_oes`, `armax_lit` w/ 7 skin patterns, `laser_beam`) | PRO.MYTH.74 (Original) | Project License (Original) | `shaders/` & `app/src/main/assets/shaders/` | **YES** |
| **ARMAX Theme, 2.5D FX & Procedural PCM Weapon SFX** | PRO.MYTH.74 (Original procedural Canvas & audio synth) | Project License (Original) | `:core-theme`, `:core-audio` | **YES** (zero copyrighted audio packs) |

---

## 1B. External Asset Source Policy (Meshy, Poly Haven, OpenGameArt)

| Source | Typical License | Policy for ARMAX |
|---|---|---|
| **Meshy AI** (`meshy.ai`) | Depends on plan (commercial rights require paid plan — e.g. Pro+) | **Source assets only.** Never ship raw exports directly; pass through the 9-step post-processing pipeline in `docs/MESHY_AND_ASSET_PIPELINE.md` and record generation receipt/license per asset. |
| **Poly Haven** (`polyhaven.com`) | **CC0 1.0** | Approved for future textures, props, and HDRIs; verify asset ID and record in this ledger before bundling. |
| **OpenGameArt** (`opengameart.org`) | **Per-asset** (CC0, CC-BY, GPL, etc.) | Never bulk-assume CC0. Verify individual listing license & attribution terms before adding to `assets/` or `app/src/main/assets/`. |

---

## 2. Supplied Assets Quarantined Pending License Verification

These files exist in the user-supplied Google Drive folder but **did not include an explicit license file inside the archive**:

| Asset Pack | Required Action Before Shipping |
|---|---|
| `Ultimate Guns Pack-glb.zip` | Confirm if GLB conversion of CC0 Quaternius pack; if so, link source URL or re-export directly from CC0 `.blend` files. |
| `Flat Guns East.zip` | Obtain original marketplace/author license link (verify CC0 / commercial mobile game allowance). |
| `low_poly_guns_fbx.zip` / `low_poly_guns_obj.zip` | Obtain original author license terms. |
| `Low Poly Weapons Pack-zip.zip` | Obtain original author license terms. |
| `LowPolyGunAssets.zip` (`datguyjack.itch.io`) | Check itch.io page for explicit license & attribution requirements. |
| `Snake's Authentic Gun Sounds And More.zip` | Confirm creator's license terms (store page screenshot or license URL) before bundling audio files. |

---

## 3. Non-Shippable Reference Material

The following 7 images from Drive are **design/UX layout references only** (may contain third-party game/concept artwork and trademarks):

- `272b874dd330a68194ce83167985809e.png`
- `original-be03505a348768cad78829a1755c8eb4.png`
- `IMG_3fa9de8b-1dd3-4fc8-bc44-abae7014503e.jpg`
- `IMG_6ec3b032-aa50-423d-9ee9-cfff198c6e63.jpg`
- `IMG_a51d194c-ac62-47fd-ac55-c728e9f3913d.jpg`
- `IMG_a8348561-6dc8-4d53-b216-7b70f541b6ec.jpg`
- `IMG_b57c5a5c-908f-45b1-b8ac-865256a474ff.jpg`

**Status:** Excluded from Git repository and excluded from APK builds.

---

## 4. Open-Source Software Dependencies

| Dependency | License | Usage |
|---|---|---|
| Kotlin & Coroutines / Serialization | Apache-2.0 | Language, async runtime, codecs |
| AndroidX / Jetpack Compose / CameraX / Room / DataStore | Apache-2.0 | UI, camera, offline storage |
| ZXing Core (`com.google.zxing:core`) | Apache-2.0 | Offline QR pairing encode/decode |
| MediaPipe Tasks Vision *(Phase 2)* | Apache-2.0 | Offline markerless pose hit detection |
| ARCore SDK *(optional, Phase 3)* | Apache-2.0 / Google ARCore Terms | Optional 6DoF tracking |
| Google Oboe *(evaluated Phase 5)* | Apache-2.0 | Optional low-latency native audio |
| JUnit 4 | EPL-1.0 | JVM unit testing |
