package com.promyth74.armax.core.network

import com.promyth74.armax.core.common.ArmaxIdentity
import com.promyth74.armax.core.common.GameMode
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.ByteBuffer
import java.nio.ByteOrder

@Serializable
data class LanRoomQrPayload(
    val hostIp: String,
    val roomCode: String,
    val mode: GameMode,
    val tcpPort: Int = ArmaxIdentity.LAN_TCP_CONTROL_PORT,
    val udpPort: Int = ArmaxIdentity.LAN_UDP_STATE_PORT,
    val protocolVersion: Int = ArmaxIdentity.PROTOCOL_VERSION,
)

object QrPairingCodec {
    private const val PREFIX = "ARMAX1:"
    private val json = Json { ignoreUnknownKeys = true }

    fun encode(payload: LanRoomQrPayload): String {
        require(payload.hostIp.isNotBlank()) { "hostIp must not be blank" }
        require(payload.roomCode.length in 4..8) { "roomCode must be 4..8 chars" }
        return PREFIX + json.encodeToString(payload)
    }

    fun decode(raw: String): LanRoomQrPayload? {
        if (!raw.startsWith(PREFIX)) return null
        return runCatching {
            val parsed = json.decodeFromString<LanRoomQrPayload>(raw.removePrefix(PREFIX))
            if (parsed.protocolVersion != ArmaxIdentity.PROTOCOL_VERSION) null
            else if (parsed.hostIp.isBlank() || parsed.tcpPort !in 1024..65535 || parsed.udpPort !in 1024..65535) null
            else parsed
        }.getOrNull()
    }
}

enum class PacketType(val id: Byte) {
    HEARTBEAT(1),
    STATE_SNAPSHOT(2),
    FIRE_EVENT(3),
    HIT_CLAIM(4),
    CALLOUT_PING(5);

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
) {
    companion object {
        const val MAGIC: Short = 0x4158 // "AX"
        const val HEADER_SIZE_BYTES = 16
    }
}

/**
 * Compact 16-byte binary header inspired by ENet's dual-channel UDP design.
 * Little-endian layout: [magic:2][type:1][reserved:1][seq:4][senderId:4][timestampMs:4]
 */
object LanPacketCodec {
    fun encode(header: LanUdpHeader, payload: ByteArray): ByteArray {
        val buf = ByteBuffer.allocate(LanUdpHeader.HEADER_SIZE_BYTES + payload.size)
            .order(ByteOrder.LITTLE_ENDIAN)
        buf.putShort(header.magic)
        buf.put(header.type.id)
        buf.put(0)
        buf.putInt(header.sequence)
        buf.putInt(header.senderId)
        buf.putInt(header.timestampMs)
        buf.put(payload)
        return buf.array()
    }

    fun decode(bytes: ByteArray): Pair<LanUdpHeader, ByteArray>? {
        if (bytes.size < LanUdpHeader.HEADER_SIZE_BYTES) return null
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = buf.short
        if (magic != LanUdpHeader.MAGIC) return null
        val type = PacketType.fromId(buf.get()) ?: return null
        buf.get() // reserved byte
        val seq = buf.int
        val senderId = buf.int
        val ts = buf.int
        val payload = ByteArray(bytes.size - LanUdpHeader.HEADER_SIZE_BYTES)
        buf.get(payload)
        return LanUdpHeader(magic, type, seq, senderId, ts) to payload
    }

    /** Latest-packet-wins sequence check for unreliable real-time state streams. */
    fun isNewerSequence(candidate: Int, lastAccepted: Int?): Boolean {
        if (lastAccepted == null) return true
        return (candidate - lastAccepted) > 0
    }
}
