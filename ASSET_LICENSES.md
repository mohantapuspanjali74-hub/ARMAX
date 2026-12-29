# ARMAX — Asset Licenses

See the complete asset licensing ledger in [`docs/ASSET_LICENSES.md`](docs/ASSET_LICENSES.md).

## Quick Summary
- **Shippable / Verified CC0 1.0:** Kenney Blaster Kit (`blaster{A,B,C,D,E,F,G,H,K,L,M}.glb`, `target{A,B}.glb`, `clipA.glb`, `foamBullet{A,B}.glb` bundled in `app/src/main/assets/models/`; `License.txt` in `assets/models/kenney_blaster_kit/`), Quaternius Ultimate Gun Pack (23 unique weapons in `app/src/main/assets/models/weapons/` + 15 attachments in `app/src/main/assets/models/attachments/`; `License.txt` in `assets/models/quaternius_*/`).
- **Shippable / Apache-2.0 ML Model:** Google MediaPipe `pose_landmarker_lite.task` (float16, 5.78 MB, bundled offline in `app/src/main/assets/models/`, SHA-256 recorded in `docs/ASSET_LICENSES.md`).
- **Original PRO.MYTH.74 Works:** Kotlin source code, GLSL ES 3.0 shaders (`shaders/`, incl. 7 procedural skin patterns), procedural 2.5D Holo/Parallax theme (`:core-theme`), and offline procedural PCM weapon SFX (`:core-audio`).
- **Source-Only / Per-Asset Check:** Meshy AI exports (source-only, 9-step post-processing required; verify paid commercial plan), Poly Haven (CC0 1.0), OpenGameArt (verify individual listing). See `docs/MESHY_AND_ASSET_PIPELINE.md`.
- **Quarantined (not bundled until license confirmed):** `Flat Guns East.zip`, `low_poly_guns_*`, `Low Poly Weapons Pack-zip.zip`, `LowPolyGunAssets.zip`, `Snake's Authentic Gun Sounds And More.zip`, `Ultimate Guns Pack-glb.zip`.
- **Non-Shippable Layout References (excluded from Git & APK):** 7 UI reference images inspected on Drive.
