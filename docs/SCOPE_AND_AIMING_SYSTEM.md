# ARMAX — Advanced Scope & Aiming System Design

> **Developer:** PRO.MYTH.74  
> **Date:** 2026-12-29  
> **Version:** `0.8.0-advanced-scope-system`

---

## 1. Reference Synthesis (Light Wars AR, BGMI, Free Fire)

| Game | Strongest Scope/ADS Patterns | ARMAX Original Adoption |
|---|---|---|
| **BGMI** | Independent per-scope sensitivity (Red Dot → 8x), variable zoom (6x→3x, 8x→4x), Tap vs. Hold vs. Mixed ADS modes, crisp mil-dot & chevron reticles, gyroscope-on-scope precision | Per-scope sensitivity map persisted in DataStore, variable zoom stepper on 6x/8x/Sniper/Futuristic optics, `TAP` / `HOLD` / `HYBRID` ADS modes |
| **Free Fire** | Fast snappy ADS entry, high-contrast dot/ring colors against busy backgrounds, distinct Red Dot / 2x / 4x / Sniper feel | Smooth `adsSpeedMs`-driven transition, 6 high-contrast reticle colors + brightness slider + 6 reticle shapes |
| **Light Wars AR / AR Laser Tag** | Real camera-feed aiming, holographic sight clarity in rooms, optional gyro fine-aim | True zero-copy GLES 3.0 `uZoom` optical crop + matched MediaPipe pose landmark magnification so hitboxes stay locked on zoomed real-world targets |

*(Zero proprietary artwork, trademarks, or code copied.)*

---

## 2. ARMAX Scope Lineup & Weapon Compatibility

| Scope | Base / Variable Zoom | Default Reticle | Compatible Categories |
|---|---|---|---|
| **Iron Sights** | `1.0x` | `CROSS` | All |
| **Red Dot** | `1.25x` | `DOT` | All |
| **Holographic Sight** | `1.5x` | `RING_DOT` | All |
| **2x Tactical** | `2.0x` | `CHEVRON` | All except Shotgun (optional cap) |
| **3x Mid-Range** | `3.0x` | `CROSS` | AR, SMG, Sniper, Special |
| **4x Vanguard** | `4.0x` | `CHEVRON` | AR, Sniper, Special |
| **6x Variable** | `3.0x–6.0x` | `MIL_DOT` | AR, Sniper, Special |
| **8x Variable** | `4.0x–8.0x` | `MIL_DOT` | Sniper, Special |
| **Sniper 10x** | `5.0x–10.0x` | `MIL_DOT` | Sniper, Special |
| **ARX Cyber Pulse** *(Futuristic)* | `1.5x–4.5x` | `CYBER_HEX` | AR, SMG, Sniper, Special |
| **Ion Visor** *(Futuristic)* | `2.0x–6.0x` | `RING_DOT` | AR, Sniper, Special |

---

## 3. Adaptive Rendering Performance (OPPO F11 vs. iQOO Z10x)

| Quality Profile | Camera Magnification | Peripheral Optical Blur | Lens Chromatic/Glow |
|---|---|---|---|
| **LOW** *(OPPO F11 floor)* | Zero-copy GLES `uZoom` | **0-tap (disabled)** — clean dark vignette only | Disabled (minimal GPU fill) |
| **BALANCED** | Zero-copy GLES `uZoom` | **4-tap radial edge blur** outside inner glass | Subtle tint |
| **HIGH** *(iQOO Z10x)* | Zero-copy GLES `uZoom` | **8-tap optical DoF blur** outside inner glass | Full tint + animated futuristic ticks |

---

## 4. Scoped Hit-Registration Alignment

When `uZoom > 1.0`, the camera fragment shader crops around `(0.5, 0.5)`:

```text
scopedX = (rawX - 0.5) * uZoom + 0.5
scopedY = (rawY - 0.5) * uZoom + 0.5
```

ARMAX applies the **exact same transform** to MediaPipe Pose landmarks before rendering the pose overlay and evaluating `CombatHitResolver.resolveShot(...)` at the center crosshair `(0.5, 0.5)` — ensuring scoped headshots and body tags hit the exact pixels visible inside the lens.

---

*Maintained by **PRO.MYTH.74**.*
