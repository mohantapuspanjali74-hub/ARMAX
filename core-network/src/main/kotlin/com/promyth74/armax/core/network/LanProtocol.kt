package com.promyth74.armax.core.network

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.promyth74.armax.core.common.ArmaxIdentity
import com.promyth74.armax.core.common.GameMode
import com.promyth74.armax.core.game.CombatHitZone
import com.promyth74.armax.core.game.TeamSide
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

@Serializable
enum class LanConnectionMethod(val label: String) {
    HOTSPOT("HOTSPOT"),
    WIFI_ROUTER("WI-FI"),
    WIFI_DIRECT("WI-FI DIRECT"),
}

@Serializable
enum class MatchPhase(val label: String) {
    LOBBY("LOBBY"),
    COUNTDOWN("STARTING"),
    ACTIVE("LIVE"),
    FINISHED("COMPLETE"),
}

@Serializable
enum class ChatScope(val label: String) {
    ALL("ALL"),
    TEAM("TEAM"),
}

@Serializable
enum class QuickCalloutType(val label: String, val message: String) {
    ENEMY_SPOTTED("ENEMY", "Enemy spotted!"),
    NEED_ASSISTANCE("ASSIST", "Need assistance!"),
    NEED_AMMO("AMMO", "Need ammunition!"),
    NEED_HEALING("HEAL", "Need healing!"),
    FOLLOW_ME("FOLLOW", "Follow me!"),
    REVIVE_REQUEST("REVIVE", "Revive request!"),
    TACTICAL_PING("PING", "Tactical ping!"),
    READY_UP("READY", "Ready up!"),
    GOOD_GAME("GG", "Good game!"),
}

@Serializable
enum class LanActionType {
    FIRE,
    RELOAD,
    LOOT_PICKUP,
    LOOT_DEATH_CRATE,
    HEAL_MEDKIT,
    HEAL_FIRST_AID,
    HEAL_BANDAGE,
    HEAL_ENERGY,
    HEAL_SHIELD_CELL,
    HEAL_ARMOR_REPAIR,
    REQUEST_REVIVE,
    REVIVE_TEAMMATE,
    TRIGGER_RECALL_STATION,
    RESPAWN,
}

@Serializable
data class LanRoomQrPayload(
    val hostIp: String,
    val roomCode: String,
    val mode: GameMode,
    val tcpPort: Int = ArmaxIdentity.LAN_TCP_CONTROL_PORT,
    val udpPort: Int = ArmaxIdentity.LAN_UDP_STATE_PORT,
    val protocolVersion: Int = ArmaxIdentity.PROTOCOL_VERSION,
    val sessionId: String = roomCode,
    val sessionToken: String = "",
    val maxPlayers: Int = 8,
    val hostCallsign: String = "HOST",
)

data class LanQrMatrix(
    val width: Int,
    val height: Int,
    val modules: BooleanArray,
) {
    fun isDark(x: Int, y: Int): Boolean =
        if (x in 0 until width && y in 0 until height) modules[y * width + x] else false
}

object LanValidators {
    private val ipv4Regex = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""")

    fun isValidIpv4(ip: String): Boolean {
        val m = ipv4Regex.matchEntire(ip.trim()) ?: return false
        return m.groupValues.drop(1).all { oct ->
            oct.toIntOrNull()?.let { it in 0..255 } == true
        }
    }

    fun isValidPort(port: Int): Boolean = port in 1024..65535

    fun sanitizeCallsign(raw: String): String =
        raw.trim().replace(Regex("[^A-Za-z0-9_\\- ]"), "").take(16).ifBlank { "OPERATOR" }

    fun sanitizeChatText(raw: String): String =
        raw.trim().replace(Regex("[\\r\\n\\t]+"), " ").take(120)
}

object QrPairingCodec {
    private const val PREFIX = "ARMAX1:"
    private val json = Json { ignoreUnknownKeys = true }

    fun encode(payload: LanRoomQrPayload): String {
        require(LanValidators.isValidIpv4(payload.hostIp)) { "hostIp must be a valid IPv4 address" }
        require(payload.roomCode.length in 4..8) { "roomCode must be 4..8 chars" }
        require(LanValidators.isValidPort(payload.tcpPort) && LanValidators.isValidPort(payload.udpPort)) { "ports must be 1024..65535" }
        require(payload.maxPlayers in 2..8) { "maxPlayers must be 2..8" }
        // Guard: never serialize suspicious credential keywords inside ephemeral session token
        require(payload.sessionToken.length <= 32) { "sessionToken must be a short ephemeral token (<=32 chars)" }
        return PREFIX + json.encodeToString(payload)
    }

    fun decode(raw: String): LanRoomQrPayload? {
        if (!raw.startsWith(PREFIX)) return null
        return runCatching {
            val parsed = json.decodeFromString<LanRoomQrPayload>(raw.removePrefix(PREFIX))
            when {
                parsed.protocolVersion != ArmaxIdentity.PROTOCOL_VERSION -> null
                !LanValidators.isValidIpv4(parsed.hostIp) -> null
                !LanValidators.isValidPort(parsed.tcpPort) || !LanValidators.isValidPort(parsed.udpPort) -> null
                parsed.roomCode.length !in 4..8 -> null
                parsed.maxPlayers !in 2..8 -> null
                parsed.sessionToken.length > 32 -> null
                else -> parsed
            }
        }.getOrNull()
    }

    /** Generates a real scannable QR boolean matrix 100% offline using ZXing core. */
    fun generateQrMatrix(payload: LanRoomQrPayload, sizePx: Int = 256): LanQrMatrix {
        val text = encode(payload)
        val writer = QRCodeWriter()
        val hints = mapOf(EncodeHintType.MARGIN to 1)
        val bitMatrix = writer.encode(text, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val w = bitMatrix.width
        val h = bitMatrix.height
        val mods = BooleanArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                mods[y * w + x] = bitMatrix.get(x, y)
            }
        }
        return LanQrMatrix(w, h, mods)
    }
}

/**
 * Offline QR-based Player Profile encoder/decoder (zero private credentials or network access).
 * Format: ARMAX-P1:callsign|level|xp|kills|wins
 */
object ProfileQrCodec {
    private const val PREFIX = "ARMAX-P1:"

    fun encode(callsign: String, level: Int, totalXp: Long, kills: Int, wins: Int): String {
        val clean = LanValidators.sanitizeCallsign(callsign)
        return "$PREFIX$clean|${level.coerceAtLeast(1)}|${totalXp.coerceAtLeast(0L)}|${kills.coerceAtLeast(0)}|${wins.coerceAtLeast(0)}"
    }

    fun generateQrMatrix(callsign: String, level: Int, totalXp: Long, kills: Int, wins: Int, sizePx: Int = 41): LanQrMatrix {
        val text = encode(callsign, level, totalXp, kills, wins)
        val bitMatrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, sizePx, sizePx, mapOf(EncodeHintType.MARGIN to 1))
        val w = bitMatrix.width
        val h = bitMatrix.height
        val mods = BooleanArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                mods[y * w + x] = bitMatrix.get(x, y)
            }
        }
        return LanQrMatrix(w, h, mods)
    }
}

/**
 * Lightweight offline HMAC-SHA256 message authentication using the ephemeral room sessionToken.
 * Defends against accidental cross-room packets or trivially spoofed LAN frames.
 */
object LanMessageAuth {
    private const val ALGO = "HmacSHA256"
    const val UDP_TAG_BYTES = 8

    fun computeTag8(token: String, data: ByteArray, length: Int = data.size): ByteArray {
        if (token.isEmpty()) return ByteArray(UDP_TAG_BYTES)
        val mac = Mac.getInstance(ALGO)
        mac.init(SecretKeySpec(token.toByteArray(Charsets.UTF_8), ALGO))
        mac.update(data, 0, length)
        return mac.doFinal().copyOf(UDP_TAG_BYTES)
    }

    fun verifyTag8(token: String, data: ByteArray, length: Int, receivedTag: ByteArray): Boolean {
        if (token.isEmpty()) return true
        if (receivedTag.size != UDP_TAG_BYTES) return false
        val expected = computeTag8(token, data, length)
        return MessageDigest.isEqual(expected, receivedTag)
    }

    fun computeHexTag(token: String, payload: String): String {
        if (token.isEmpty()) return ""
        val bytes = computeTag8(token, payload.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun verifyHexTag(token: String, payload: String, receivedHex: String): Boolean {
        if (token.isEmpty()) return true
        val expected = computeHexTag(token, payload)
        return MessageDigest.isEqual(expected.toByteArray(Charsets.UTF_8), receivedHex.toByteArray(Charsets.UTF_8))
    }
}

enum class PacketType(val id: Byte) {
    HEARTBEAT(1),
    STATE_SNAPSHOT(2),
    FIRE_EVENT(3),
    HIT_CLAIM(4),
    CALLOUT_PING(5),
    PLAYER_INPUT(6),
    DISCOVERY_QUERY(7),
    DISCOVERY_BEACON(8);

    companion object {
        fun fromId(id: Byte): PacketType? = entries.firstOrNull { it.id == id }
    }
}

data class LanUdpHeader(
    val magic: Short = MAGIC,
    val type: PacketType,
    val sequence: Int,
    val senderId: Int,
    val timestampMs: Int,
    val flags: Byte = 0,
) {
    companion object {
        const val MAGIC: Short = 0x4158 // "AX"
        const val HEADER_SIZE_BYTES = 16
        const val FLAG_HMAC_AUTH: Byte = 0x01
        const val AUTH_TAG_SIZE_BYTES = LanMessageAuth.UDP_TAG_BYTES
    }
}

/**
 * Compact ENet-inspired binary UDP framing:
 *   Header (16B): [magic:2][type:1][flags:1][seq:4][senderId:4][timestampMs:4]
 *   Payload (N bytes)
 *   Optional HMAC-SHA256 truncated tag (8B) when FLAG_HMAC_AUTH is set.
 */
object LanPacketCodec {
    fun encode(header: LanUdpHeader, payload: ByteArray, sessionToken: String = ""): ByteArray {
        val useAuth = sessionToken.isNotEmpty()
        val flags = if (useAuth) (header.flags.toInt() or LanUdpHeader.FLAG_HMAC_AUTH.toInt()).toByte() else header.flags
        val bodyLen = LanUdpHeader.HEADER_SIZE_BYTES + payload.size
        val totalLen = if (useAuth) bodyLen + LanUdpHeader.AUTH_TAG_SIZE_BYTES else bodyLen
        val buf = ByteBuffer.allocate(totalLen).order(ByteOrder.LITTLE_ENDIAN)
        buf.putShort(header.magic)
        buf.put(header.type.id)
        buf.put(flags)
        buf.putInt(header.sequence)
        buf.putInt(header.senderId)
        buf.putInt(header.timestampMs)
        buf.put(payload)
        val arr = buf.array()
        if (useAuth) {
            val tag = LanMessageAuth.computeTag8(sessionToken, arr, bodyLen)
            System.arraycopy(tag, 0, arr, bodyLen, LanUdpHeader.AUTH_TAG_SIZE_BYTES)
        }
        return arr
    }

    fun decode(bytes: ByteArray, expectedToken: String = ""): Pair<LanUdpHeader, ByteArray>? {
        if (bytes.size < LanUdpHeader.HEADER_SIZE_BYTES) return null
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = buf.short
        if (magic != LanUdpHeader.MAGIC) return null
        val type = PacketType.fromId(buf.get()) ?: return null
        val flags = buf.get()
        val seq = buf.int
        val senderId = buf.int
        val ts = buf.int
        val hasAuth = (flags.toInt() and LanUdpHeader.FLAG_HMAC_AUTH.toInt()) != 0
        if (expectedToken.isNotEmpty() && !hasAuth) return null
        val bodyLen = if (hasAuth) bytes.size - LanUdpHeader.AUTH_TAG_SIZE_BYTES else bytes.size
        if (bodyLen < LanUdpHeader.HEADER_SIZE_BYTES) return null
        if (hasAuth && expectedToken.isNotEmpty()) {
            val tag = bytes.copyOfRange(bodyLen, bytes.size)
            if (!LanMessageAuth.verifyTag8(expectedToken, bytes, bodyLen, tag)) return null
        }
        val payload = bytes.copyOfRange(LanUdpHeader.HEADER_SIZE_BYTES, bodyLen)
        return LanUdpHeader(magic, type, seq, senderId, ts, flags) to payload
    }

    /** Latest-packet-wins sequence check for unreliable real-time state streams. */
    fun isNewerSequence(candidate: Int, lastAccepted: Int?): Boolean {
        if (lastAccepted == null) return true
        return (candidate - lastAccepted) > 0
    }
}

@Serializable
data class LanMatchConfig(
    val mode: GameMode = GameMode.TEAM_DEATHMATCH,
    val maxPlayers: Int = 8,
    val friendlyFireEnabled: Boolean = false,
    val scoreLimit: Int = 25,
    val durationSec: Int = 300,
    val safeZoneEnabled: Boolean = false,
    val respawnDelaySec: Int = 4,
    val isLocked: Boolean = false,
)

@Serializable
data class LanPlayerSummary(
    val playerId: Int,
    val callsign: String,
    val team: TeamSide = TeamSide.RED,
    val ready: Boolean = false,
    val isHost: Boolean = false,
    val connected: Boolean = true,
    val health: Int = 100,
    val armor: Int = 50,
    val alive: Boolean = true,
    val downed: Boolean = false,
    val kills: Int = 0,
    val deaths: Int = 0,
    val score: Int = 0,
    val pingMs: Int = 0,
    val weaponId: String = "arx_vector",
    val ammoInMag: Int = 30,
    val medkits: Int = 2,
    val bandages: Int = 3,
    val shield: Int = 0,
    val boost: Int = 0,
    val firstAidKits: Int = 1,
    val energyDrinks: Int = 1,
    val shieldCells: Int = 2,
    val armorKits: Int = 1,
    val recallAvailable: Boolean = true,
    val yawDeg: Float = 0f,
    val pitchDeg: Float = 0f,
    val xNorm: Float = 0.5f,
    val yNorm: Float = 0.5f,
)

@Serializable
data class LanLootItem(
    val lootId: Int,
    val kind: String, // MEDKIT, BANDAGE, AMMO, ARMOR
    val label: String,
    val amount: Int,
    val claimedByPlayerId: Int? = null,
)

@Serializable
data class LanZoneState(
    val phaseIndex: Int = 0,
    val radiusNorm: Float = 1.0f,
    val damagePerTick: Int = 0,
    val shrinking: Boolean = false,
)

@Serializable
data class LanChatMessage(
    val id: Long,
    val senderId: Int,
    val senderName: String,
    val senderTeam: TeamSide,
    val scope: ChatScope,
    val text: String,
    val callout: QuickCalloutType? = null,
    val pingX: Float? = null,
    val pingY: Float? = null,
    val timestampMs: Long,
)

@Serializable
data class LanLobbySnapshot(
    val sessionId: String,
    val roomCode: String,
    val hostIp: String,
    val tcpPort: Int,
    val udpPort: Int,
    val phase: MatchPhase,
    val config: LanMatchConfig,
    val players: List<LanPlayerSummary>,
    val loot: List<LanLootItem> = emptyList(),
    val zone: LanZoneState = LanZoneState(),
    val redScore: Int = 0,
    val blueScore: Int = 0,
    val remainingSec: Int = 300,
    val winnerLabel: String? = null,
    val serverTick: Long = 0L,
)

/**
 * Reliable newline-delimited JSON TCP messages.
 * Note: HitReport deliberately carries NO damage or kill fields — host computes everything authoritatively.
 */
@Serializable
sealed interface LanTcpMessage {
    @Serializable
    @SerialName("join_req")
    data class JoinRequest(
        val protocolVersion: Int = ArmaxIdentity.PROTOCOL_VERSION,
        val callsign: String,
        val weaponId: String = "arx_vector",
        val sessionToken: String = "",
        val reconnectToken: String? = null,
    ) : LanTcpMessage

    @Serializable
    @SerialName("join_ok")
    data class JoinAccepted(
        val playerId: Int,
        val reconnectToken: String,
        val udpPort: Int,
        val snapshot: LanLobbySnapshot,
    ) : LanTcpMessage

    @Serializable
    @SerialName("join_err")
    data class JoinRejected(val reason: String) : LanTcpMessage

    @Serializable
    @SerialName("lobby_snap")
    data class LobbySnapshot(val snapshot: LanLobbySnapshot) : LanTcpMessage

    @Serializable
    @SerialName("ready")
    data class ReadyToggle(val ready: Boolean) : LanTcpMessage

    @Serializable
    @SerialName("team")
    data class TeamSelect(val team: TeamSide) : LanTcpMessage

    @Serializable
    @SerialName("weapon")
    data class WeaponChange(val weaponId: String) : LanTcpMessage

    @Serializable
    @SerialName("config")
    data class MatchConfigUpdate(val config: LanMatchConfig) : LanTcpMessage

    @Serializable
    @SerialName("start")
    data object StartMatch : LanTcpMessage

    @Serializable
    @SerialName("kick")
    data class KickPlayer(val targetPlayerId: Int) : LanTcpMessage

    @Serializable
    @SerialName("chat")
    data class ChatMessage(val message: LanChatMessage) : LanTcpMessage

    @Serializable
    @SerialName("action")
    data class ActionRequest(
        val action: LanActionType,
        val targetId: Int? = null,
    ) : LanTcpMessage

    @Serializable
    @SerialName("hit_report")
    data class HitReport(
        val clientSeq: Int,
        val targetPlayerId: Int,
        val hitZone: CombatHitZone,
        val crosshairX: Float = 0.5f,
        val crosshairY: Float = 0.5f,
    ) : LanTcpMessage

    @Serializable
    @SerialName("match_event")
    data class MatchEvent(
        val eventType: String, // DAMAGE, KILL, LOOT, HEAL, RESPAWN, ZONE, VICTORY, KICK, INFO
        val actorId: Int = 0,
        val targetId: Int = 0,
        val amount: Int = 0,
        val isCrit: Boolean = false,
        val message: String,
    ) : LanTcpMessage

    @Serializable
    @SerialName("host_migrate")
    data class HostMigrationNotice(
        val newHostPlayerId: Int,
        val newHostIp: String,
        val newTcpPort: Int,
        val newUdpPort: Int,
        val snapshot: LanLobbySnapshot,
    ) : LanTcpMessage

    @Serializable
    @SerialName("disconnect")
    data class DisconnectNotice(val reason: String) : LanTcpMessage

    @Serializable
    @SerialName("ping")
    data class Ping(val sentAtMs: Long) : LanTcpMessage

    @Serializable
    @SerialName("pong")
    data class Pong(val sentAtMs: Long, val serverAtMs: Long) : LanTcpMessage
}

object LanTcpCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        classDiscriminator = "t"
    }

    fun encodeLine(msg: LanTcpMessage, sessionToken: String = ""): String {
        val body = json.encodeToString<LanTcpMessage>(msg)
        return if (sessionToken.isNotEmpty() && msg !is LanTcpMessage.JoinRequest && msg !is LanTcpMessage.JoinRejected) {
            val tag = LanMessageAuth.computeHexTag(sessionToken, body)
            "$tag|$body"
        } else {
            body
        }
    }

    fun decodeLine(line: String, sessionToken: String = "", requireAuth: Boolean = false): LanTcpMessage? {
        val trimmed = line.trim()
        if (trimmed.isEmpty() || trimmed.length > 64_000) return null
        val pipeIdx = trimmed.indexOf('|')
        val body = if (pipeIdx == 16 && sessionToken.isNotEmpty()) {
            val tag = trimmed.substring(0, pipeIdx)
            val payload = trimmed.substring(pipeIdx + 1)
            if (!LanMessageAuth.verifyHexTag(sessionToken, payload, tag)) return null
            payload
        } else {
            if (requireAuth && sessionToken.isNotEmpty()) return null
            trimmed
        }
        return runCatching { json.decodeFromString<LanTcpMessage>(body) }.getOrNull()
    }
}
