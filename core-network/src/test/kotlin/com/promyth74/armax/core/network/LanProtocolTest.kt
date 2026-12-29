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
    fun `qr pairing payload round trips generates matrix and rejects invalid protocol or ip`() {
        val original = LanRoomQrPayload(
            hostIp = "192.168.43.1",
            roomCode = "MYTH74",
            mode = GameMode.TEAM_DEATHMATCH,
            sessionId = "MYTH74",
            sessionToken = "a1b2c3d4e5f60718",
            maxPlayers = 6,
            hostCallsign = "PRO_MYTH",
        )
        val encoded = QrPairingCodec.encode(original)
        assertTrue(encoded.startsWith("ARMAX1:"))

        val decoded = QrPairingCodec.decode(encoded)
        assertEquals(original, decoded)

        val matrix = QrPairingCodec.generateQrMatrix(original, sizePx = 41)
        assertTrue(matrix.width >= 41 && matrix.height >= 41)
        assertTrue("QR matrix must contain dark modules", matrix.modules.any { it })

        assertNull(QrPairingCodec.decode("INVALID:{}"))
        assertNull(QrPairingCodec.decode("""ARMAX1:{"hostIp":"999.0.0.1","roomCode":"ABCD","mode":"SOLO_OPS"}"""))
        assertNull(QrPairingCodec.decode("""ARMAX1:{"hostIp":"10.0.0.1","roomCode":"ABCD","mode":"SOLO_OPS","protocolVersion":99}"""))
    }

    @Test
    fun `udp packet codec preserves header payload hmac auth and rejects tampered bytes`() {
        val token = "0f1e2d3c4b5a6978"
        val header = LanUdpHeader(
            type = PacketType.STATE_SNAPSHOT,
            sequence = 42,
            senderId = 7,
            timestampMs = 123456,
        )
        val payload = byteArrayOf(1, 2, 3, 4, 5)
        val encoded = LanPacketCodec.encode(header, payload, sessionToken = token)
        assertEquals(LanUdpHeader.HEADER_SIZE_BYTES + payload.size + LanUdpHeader.AUTH_TAG_SIZE_BYTES, encoded.size)

        val decoded = LanPacketCodec.decode(encoded, expectedToken = token)
        assertNotNull(decoded)
        val (outHeader, outPayload) = decoded!!
        assertEquals(header.type, outHeader.type)
        assertEquals(header.sequence, outHeader.sequence)
        assertEquals(header.senderId, outHeader.senderId)
        assertArrayEquals(payload, outPayload)

        // Tampered payload MUST fail HMAC verification
        val tampered = encoded.copyOf()
        tampered[LanUdpHeader.HEADER_SIZE_BYTES] = 99
        assertNull(LanPacketCodec.decode(tampered, expectedToken = token))
        // Wrong token MUST fail HMAC verification
        assertNull(LanPacketCodec.decode(encoded, expectedToken = "deadbeefdeadbeef"))

        assertTrue(LanPacketCodec.isNewerSequence(10, null))
        assertTrue(LanPacketCodec.isNewerSequence(11, 10))
        assertFalse(LanPacketCodec.isNewerSequence(10, 10))
        assertFalse(LanPacketCodec.isNewerSequence(9, 10))
    }

    @Test
    fun `tcp codec verifies hmac auth and drops forged lines`() {
        val token = "abcdef1234567890"
        val msg = LanTcpMessage.ReadyToggle(true)
        val wire = LanTcpCodec.encodeLine(msg, token)
        assertEquals(msg, LanTcpCodec.decodeLine(wire, token, requireAuth = true))
        val forged = wire.replace("true", "false")
        assertNull(LanTcpCodec.decodeLine(forged, token, requireAuth = true))
    }
}
