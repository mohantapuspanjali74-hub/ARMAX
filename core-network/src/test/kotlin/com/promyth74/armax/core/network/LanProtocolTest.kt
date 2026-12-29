package com.promyth74.armax.core.network

import com.promyth74.armax.core.common.GameMode
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LanProtocolTest {

    @Test
    fun `qr pairing payload round trips and rejects invalid protocol`() {
        val original = LanRoomQrPayload(
            hostIp = "192.168.43.1",
            roomCode = "MYTH74",
            mode = GameMode.TEAM_DEATHMATCH,
        )
        val encoded = QrPairingCodec.encode(original)
        assertTrue(encoded.startsWith("ARMAX1:"))

        val decoded = QrPairingCodec.decode(encoded)
        assertEquals(original, decoded)

        assertNull(QrPairingCodec.decode("INVALID:{}"))
        assertNull(QrPairingCodec.decode("""ARMAX1:{"hostIp":"10.0.0.1","roomCode":"ABCD","mode":"SOLO_OPS","protocolVersion":99}"""))
    }

    @Test
    fun `udp packet codec preserves header and payload and rejects stale sequences`() {
        val header = LanUdpHeader(
            type = PacketType.STATE_SNAPSHOT,
            sequence = 42,
            senderId = 7,
            timestampMs = 123456,
        )
        val payload = byteArrayOf(1, 2, 3, 4, 5)
        val encoded = LanPacketCodec.encode(header, payload)
        assertEquals(LanUdpHeader.HEADER_SIZE_BYTES + payload.size, encoded.size)

        val decoded = LanPacketCodec.decode(encoded)
        assertNotNull(decoded)
        val (outHeader, outPayload) = decoded!!
        assertEquals(header, outHeader)
        assertArrayEquals(payload, outPayload)

        assertTrue(LanPacketCodec.isNewerSequence(10, null))
        assertTrue(LanPacketCodec.isNewerSequence(11, 10))
        assertFalse(LanPacketCodec.isNewerSequence(10, 10))
        assertFalse(LanPacketCodec.isNewerSequence(9, 10))
    }
}
