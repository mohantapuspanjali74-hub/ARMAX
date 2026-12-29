# ARMAX — Architecture Overview

See the full authoritative specification in [`docs/TECHNICAL_ARCHITECTURE.md`](docs/TECHNICAL_ARCHITECTURE.md).

## Key Architectural Decisions (Locked in Prompt 1)

1. **Primary Rendering Engine:** Direct **OpenGL ES 3.0** (`:core-render`) with zero-copy CameraX `GL_TEXTURE_EXTERNAL_OES` background pass, GLSL ES 3.0 shaders, and Jetpack Compose overlays (`:feature-*`).
   - Rejected `godotengine/godot` (bloat & awkward native CameraX/MediaPipe bridge).
   - Rejected `libgdx/libgdx` (lifecycle conflict with Compose & CameraX).
   - Deferred `zakgof/korender` (BETA APIs, lacks built-in CameraX OES pass).
   - Kept optional seam for `google/filament` (`gltfio-android`) if complex skinned PBR is later required.
2. **Minimum & Target Platform:** `minSdk = 30` (Android 11 / OPPO F11), `compileSdk = 35` / `targetSdk = 35` (Android 15 / iQOO Z10x), `sensorLandscape`.
3. **ARCore Policy:** Strictly optional (`com.google.ar.core = optional`). Default tracking uses 3DoF `Sensor.TYPE_ROTATION_VECTOR` with `Accelerometer + Magnetometer` fallback for OPPO F11 hardware variants lacking a gyroscope.
4. **Offline LAN Networking:** Pure Kotlin Coroutines TCP (`50741` reliable control) + UDP (`50742` 15–20 Hz state, ENet-inspired sequence drop) + UDP discovery (`50743`) + Wi-Fi Direct seam + ZXing Core offline QR pairing.
5. **Module Dependency Rule:** Pure domain/math modules (`:core-common`, `:core-game`, `:core-network` codecs) stay JVM-testable without an emulator or Android device.
