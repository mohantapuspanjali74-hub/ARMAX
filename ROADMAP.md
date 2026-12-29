# ARMAX — Roadmap Summary

See the full milestone checklist in [`docs/DEVELOPMENT_ROADMAP.md`](docs/DEVELOPMENT_ROADMAP.md) and live implementation status in [`docs/FEATURE_TRACKER.md`](docs/FEATURE_TRACKER.md).

- **Phase 0 (Current — Prompt 1):** Deep research, Drive asset audit, GitHub repo setup, locked architecture, modular Kotlin/Gradle KTS project skeleton, core domain & LAN codecs with JVM tests, initial Compose Lobby/Blaster/Settings/HUD scaffolds.
- **Phase 1:** Live CameraX → OpenGL ES 3.0 OES background, CC0 Kenney `.glb` / Quaternius `.obj` blaster loading, 3DoF IMU aim, `SoundPool` SFX & haptics.
- **Phase 2:** Offline MediaPipe `PoseLandmarker` hit detection, HSV friendly-fire shield, Solo Ops drone waves & bosses, multi-tier Scope overlay.
- **Phase 3:** Build Your Blaster 3D workshop, Room + DataStore persistence, 2F/3F/4F Custom HUD Editor, 6-tab Settings + Thermal Guard, optional ARCore 6DoF.
- **Phase 4:** Full offline LAN multiplayer (TCP `50741` + UDP `50742` + Wi-Fi Direct + ZXing QR join), FFA & TDM, squad quick-callout pings.
- **Phase 5:** Battle Royale (5-phase Safe Zone, loot, healing wheel, DBNO/Revive/Recall), VIP/Infection party modes, Custom Asset Studio, device QA & signed release APK.
