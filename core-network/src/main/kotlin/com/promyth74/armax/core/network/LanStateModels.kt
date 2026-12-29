package com.promyth74.armax.core.network

import com.promyth74.armax.core.common.ArmaxIdentity
import com.promyth74.armax.core.common.GameMode
import kotlinx.serialization.Serializable
import kotlin.math.abs

enum class LanConnectionState(val label: String) {
    DISCONNECTED("OFFLINE"),
    HOSTING("HOSTING"),
    CONNECTING("CONNECTING"),
    CONNECTED("CONNECTED"),
    RECONNECTING("RECONNECTING"),
    HOST_MIGRATING("MIGRATING HOST"),
    ERROR("ERROR"),
}

@Serializable
data class DiscoveredLanRoom(
    val hostIp: String,
    val tcpPort: Int,
    val udpPort: Int,
    val sessionId: String,
    val roomCode: String,
    val hostCallsign: String,
    val mode: GameMode,
    val playerCount: Int,
    val maxPlayers: Int,
    val protocolVersion: Int = ArmaxIdentity.PROTOCOL_VERSION,
    val requiresToken: Boolean = false,
    val lastSeenMs: Long = 0L,
)

@Serializable
data class PlayerUdpInput(
    val playerId: Int,
    val yawDeg: Float,
    val pitchDeg: Float,
    val xNorm: Float,
    val yNorm: Float,
    val clientSeq: Int,
)

@Serializable
data class RemotePeerFrame(
    val playerId: Int,
    val yawDeg: Float,
    val pitchDeg: Float,
    val xNorm: Float,
    val yNorm: Float,
    val health: Int,
    val alive: Boolean,
)

@Serializable
data class LanUdpSnapshotPacket(
    val serverTick: Long,
    val remainingSec: Int,
    val redScore: Int,
    val blueScore: Int,
    val peers: List<RemotePeerFrame>,
)

/**
 * Smooth linear + shortest-angle interpolation buffer for remote peers between UDP snapshots.
 */
class LanSnapshotInterpolator {
    private val prev = mutableMapOf<Int, RemotePeerFrame>()
    private val curr = mutableMapOf<Int, RemotePeerFrame>()
    private var lastSnapshotMs: Long = 0L
    private var intervalMs: Float = 50f // 20 Hz default

    @Synchronized
    fun pushSnapshot(peers: List<RemotePeerFrame>, nowMs: Long) {
        if (lastSnapshotMs > 0L) {
            val dt = (nowMs - lastSnapshotMs).toFloat()
            if (dt in 15f..500f) intervalMs = intervalMs * 0.7f + dt * 0.3f
        }
        lastSnapshotMs = nowMs
        peers.forEach { p ->
            curr[p.playerId]?.let { old -> prev[p.playerId] = old }
            curr[p.playerId] = p
        }
        val aliveIds = peers.mapTo(mutableSetOf()) { it.playerId }
        prev.keys.retainAll(aliveIds)
        curr.keys.retainAll(aliveIds)
    }

    @Synchronized
    fun sample(playerId: Int, nowMs: Long): RemotePeerFrame? {
        val target = curr[playerId] ?: return null
        val start = prev[playerId] ?: return target
        val alpha = ((nowMs - lastSnapshotMs) / intervalMs.coerceAtLeast(16f)).coerceIn(0f, 1.25f)
        val clamped = alpha.coerceIn(0f, 1f)
        return target.copy(
            yawDeg = lerpAngleDeg(start.yawDeg, target.yawDeg, clamped),
            pitchDeg = start.pitchDeg + (target.pitchDeg - start.pitchDeg) * clamped,
            xNorm = start.xNorm + (target.xNorm - start.xNorm) * clamped,
            yNorm = start.yNorm + (target.yNorm - start.yNorm) * clamped,
        )
    }

    private fun lerpAngleDeg(a: Float, b: Float, t: Float): Float {
        var delta = ((b - a + 540f) % 360f) - 180f
        if (delta < -180f) delta += 360f
        return a + delta * t
    }
}

/**
 * Lightweight client-side prediction & reconciliation buffer for local aim/position inputs.
 */
class ClientPredictionBuffer(private val maxHistory: Int = 32) {
    private val history = ArrayDeque<PlayerUdpInput>()
    private var seq = 0

    @Synchronized
    fun nextInput(playerId: Int, yawDeg: Float, pitchDeg: Float, xNorm: Float, yNorm: Float): PlayerUdpInput {
        seq += 1
        val input = PlayerUdpInput(playerId, yawDeg, pitchDeg, xNorm, yNorm, seq)
        history.addLast(input)
        while (history.size > maxHistory) history.removeFirst()
        return input
    }

    /** Returns true if local prediction diverged beyond threshold and should snap to authoritative state. */
    @Synchronized
    fun reconcile(ackSeq: Int, authYaw: Float, authPitch: Float, toleranceDeg: Float = 8f): Boolean {
        while (history.isNotEmpty() && history.first().clientSeq < ackSeq) {
            history.removeFirst()
        }
        val match = history.firstOrNull { it.clientSeq == ackSeq } ?: return false
        return abs(match.yawDeg - authYaw) > toleranceDeg || abs(match.pitchDeg - authPitch) > toleranceDeg
    }

    @Synchronized
    fun pendingCount(): Int = history.size
}

/**
 * Deterministic successor selection for offline host migration:
 * picks the active connected non-host player with the lowest playerId.
 */
object HostMigrationSelector {
    fun selectSuccessor(players: List<LanPlayerSummary>, departingHostId: Int): LanPlayerSummary? =
        players
            .filter { it.connected && it.playerId != departingHostId && !it.isHost }
            .minByOrNull { it.playerId }
}

data class LanSessionUiState(
    val connectionState: LanConnectionState = LanConnectionState.DISCONNECTED,
    val isHost: Boolean = false,
    val localPlayerId: Int = 0,
    val sessionToken: String = "",
    val hostIp: String = "",
    val tcpPort: Int = ArmaxIdentity.LAN_TCP_CONTROL_PORT,
    val udpPort: Int = ArmaxIdentity.LAN_UDP_STATE_PORT,
    val rttMs: Int = 0,
    val statusMessage: String = "Offline — host or join a local room",
    val snapshot: LanLobbySnapshot? = null,
    val chatLog: List<LanChatMessage> = emptyList(),
    val recentEvents: List<LanTcpMessage.MatchEvent> = emptyList(),
    val migrationNotice: LanTcpMessage.HostMigrationNotice? = null,
    val lastError: String? = null,
)
