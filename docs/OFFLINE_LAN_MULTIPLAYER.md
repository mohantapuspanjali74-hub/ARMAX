# ARMAX — Offline LAN Multiplayer Architecture

**Developer:** `PRO.MYTH.74`  
**Version:** `0.9.0-offline-lan-multiplayer`  
**Internet / Cloud Matchmaking / Signaling:** **Strictly NOT required**

---

## 1. Supported Offline Connection Methods

| Method | Typical Subnet / Host IP | Notes |
|---|---|---|
| **Shared Mobile Hotspot** | `192.168.43.1` (Android) / `192.168.137.1` | Zero router required; host phone creates hotspot, peers join & scan QR or tap discovery. |
| **Existing Wi-Fi Network** | `192.168.x.x` / `10.x.x.x` | Peers on same local router discover host via UDP broadcast `50743` or manual IP. |
| **Wi-Fi Direct (`WifiP2pManager`)** | `192.168.49.1` (Group Owner) | Best-effort P2P when supported by both devices; automatically falls back to Hotspot/Wi-Fi if unavailable or denied. |

---

## 2. Port & Dual-Channel Transport Design

- **TCP `50741` (Reliable Control Channel):** Newline-delimited JSON messages (`JoinRequest`/`Accept`/`Reject`, `LobbySnapshot`, `ReadyToggle`, `TeamSelect`, `MatchConfigUpdate`, `StartMatch`, `KickPlayer`, `ChatMessage`, `ActionRequest`, `HitReport`, `MatchEvent`, `ReconnectRequest`, `HostMigrationNotice`, `DisconnectNotice`, `Ping`/`Pong`).
- **UDP `50742` (Real-Time Unreliable Channel):** Compact binary 24-byte header (`[magic:2][type:1][flags:1][seq:4][senderId:4][timestampMs:4][authTag:8]`) inspired by ENet for frequent `STATE_SNAPSHOT`, `PLAYER_INPUT`, `FIRE_EVENT`, `HIT_CLAIM`, `CALLOUT_PING`, and `HEARTBEAT` packets. Latest-sequence-wins ordering drops stale/duplicate packets.
- **UDP `50743` (Offline Discovery):** Broadcast beacon & query listener returning room code, host IP, TCP/UDP ports, mode, player count, and protocol version.

---

## 3. Security & QR Pairing (`ARMAX1:`)

QR payloads are encoded via `QrPairingCodec` and rendered offline with `com.google.zxing` (`QRCodeWriter`). Scanned offline via CameraX `ImageAnalysis` Y-plane + ZXing `MultiFormatReader` (no Google Play Services / ML Kit).

**Fields included:**
- `hostIp` (strictly validated IPv4 / loopback for tests)
- `tcpPort` & `udpPort` (validated `1024..65535`)
- `sessionId` & `roomCode`
- `protocolVersion` (strictly matched against `ArmaxIdentity.PROTOCOL_VERSION`)
- Optional ephemeral `sessionToken` (short per-room random token used solely for local HMAC-SHA256 packet tagging)

**Never included:** Account passwords, emails, private keys, Wi-Fi PSKs, or cloud credentials.

---

## 4. Host-Authoritative Model & Reliability

- **Never trust clients for damage or kills:** Clients transmit `HitReport` containing only `shooterId`, `targetId`, `hitZone` (`HEAD`/`TORSO`/`LIMB`), and `clientSeq`. The host validates:
  1. Valid HMAC-SHA256 tag & active session membership.
  2. Match is `ACTIVE` and shooter is `ALIVE`.
  3. Server-side fire-rate cooldown window.
  4. Team / Friendly Fire policy (`RED` vs `BLUE`).
  5. Exact weapon damage & headshot multiplier from `WeaponCatalog` (ignoring any forged client damage value).
- **Host owns:** Match state, player HP/armor, damage, kills/deaths, ammo/inventory, loot spawns & pickups, 5-phase Battle Royale safe zone, match timer, respawn queue, and victory conditions.
- **Heartbeat & Timeout:** Pings every `1.5s`; clients silent beyond `6.0s` are marked disconnected with a reconnect window preserving stats via `reconnectToken`.
- **Interpolation & Prediction:** Clients interpolate remote peers smoothly via `LanSnapshotInterpolator` and track local movement/pose deltas via `ClientPredictionBuffer` with authoritative reconciliation.
- **Host Migration:** On host departure, `HostMigrationNotice` names the deterministically elected successor (lowest active `playerId` with newest heartbeat) and carries the authoritative state snapshot so the new host can resume the match.
- **Configurable Player Limit:** Default cap `8`, configurable `2–8` in the Host lobby panel. Multi-device scaling beyond loopback tests must be validated on physical OPPO F11 / iQOO Z10x hardware before claiming high-player support.

---

## 5. Offline Quick Communication

- **All / Team Chat** with message timestamps and sender badges.
- **Quick Callouts:** Enemy Spotted, Need Assistance, Need Ammunition, Need Healing, Follow Me, Revive Request, Tactical Ping, Ready, and Good Game.
- **Future optional LAN Voice:** Push-to-talk Opus/PCM LAN voice is reserved for a later optional phase to keep OPPO F11 battery/CPU headroom safe during combat.
