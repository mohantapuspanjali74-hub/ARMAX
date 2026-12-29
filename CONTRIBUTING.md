# Contributing to ARMAX

**Developer / Lead:** PRO.MYTH.74  
**Repository:** `https://github.com/mohantapuspanjali74-hub/ARMAX`

## Core Engineering Rules

1. **Offline-First Always:** Never add a feature that requires internet connectivity for core solo or LAN gameplay.
2. **ARCore Optional Always:** Never block launch, fail permissions, or crash on non-ARCore devices (e.g., OPPO F11 Android 11). Always provide a 3DoF/touch fallback.
3. **Never Break Working Code:** Keep changes modular, reversible, and committed in clean logical milestones with descriptive commit messages (`feat(game): ...`, `docs: ...`, `fix(tracking): ...`).
4. **Honest Feature Tracking:** Update [`docs/FEATURE_TRACKER.md`](docs/FEATURE_TRACKER.md) accurately. Only mark a feature `UNIT_TESTED` or `VERIFIED` after actually running tests or verifying on device.
5. **Strict Asset Licensing:** Never commit or bundle copyrighted third-party images, audio, or unverified 3D packs under `app/src/main/assets/`. Log every asset in [`docs/ASSET_LICENSES.md`](docs/ASSET_LICENSES.md).
6. **Low-End Budget:** Keep shaders lightweight (`mediump` default on Eco/Balanced) and avoid blocking the main/UI thread. All networking, camera analysis, and pose inference must run off the main thread.

## Commit Workflow

```bash
# Run unit tests before every milestone commit
./gradlew test

# Descriptive Conventional Commits
git commit -m "feat(core-game): add modular blaster attachment stat calculator"
```
