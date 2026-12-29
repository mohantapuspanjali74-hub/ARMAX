# Changelog

All notable changes to **ARMAX** by `PRO.MYTH.74` are recorded here.

## [0.1.0-foundation] — 2026-12-29 (Prompt 1)

### Added
- Deep research docs covering Light Wars AR, BGMI, Free Fire, and Laser Tag games (`docs/GAME_REFERENCE_ANALYSIS.md`).
- Hardware profiling for OPPO F11 (Android 11, API 30) and iQOO Z10x (Android 15, API 35) and verified GitHub OSS evaluation (`docs/TECHNICAL_ARCHITECTURE.md`).
- Complete Drive asset inspection across all 17 supplied files (`docs/SUPPLIED_ASSET_INVENTORY.md`) and licensing ledger (`docs/ASSET_LICENSES.md`).
- Extracted & committed verified **CC0 1.0** Kenney Blaster Kit (19 GLB models + 19 Side PNG icons) and Quaternius Ultimate Gun Pack (55 OBJ/MTL weapons & accessories) with original `License.txt` files.
- Standalone GLSL ES 3.0 shaders (`shaders/camera/`, `shaders/weapon/`, `shaders/fx/`).
- Modular native Kotlin Android project (Gradle Kotlin DSL + `libs.versions.toml`):
  - `:app`, `:core-common`, `:core-theme`, `:core-game`, `:core-data`, `:core-camera`, `:core-vision`, `:core-tracking`, `:core-render`, `:core-audio`, `:core-network`, `:feature-lobby`, `:feature-blaster`, `:feature-hud`, `:feature-settings`.
- Implemented & unit-tested pure-Kotlin weapon catalog, Build Your Blaster modular stat calculator, DBNO/Revive/Recall & Healing survival state machine, 5-phase Safe Zone controller, offline QR pairing codec, and ENet-inspired UDP packet codec.
- Created living `docs/FEATURE_TRACKER.md`, `ROADMAP.md`, `ARCHITECTURE.md`, `ASSET_LICENSES.md`, and `CONTRIBUTING.md`.
