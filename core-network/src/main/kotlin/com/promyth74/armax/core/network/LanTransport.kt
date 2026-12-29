package com.promyth74.armax.core.network

import com.promyth74.armax.core.common.ArmaxIdentity
import com.promyth74.armax.core.common.GameMode
import com.promyth74.armax.core.game.CombatHitZone
import com.promyth74.armax.core.game.TeamSide
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

object LanIpHelper {
    fun localIpv4Addresses(): List<String> = runCatching {
        val out = mutableListOf<Pair<Int, String>>()
        val ifaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
        while (ifaces.hasMoreElements()) {
            val iface = ifaces.nextElement()
            if (!iface.isUp || iface.isLoopback) continue
            val name = iface.name.lowercase()
            val addrs = iface.inetAddresses
            while (addrs.hasMoreElements()) {
                val addr = addrs.nextElement()
                if (addr is Inet4Address && !addr.isLoopbackAddress) {
                    val ip = addr.hostAddress ?: continue
                    val score = when {
                        ip.startsWith("192.168.49.") -> 100 // Wi-Fi Direct Group Owner
                        ip.startsWith("192.168.43.") || ip.startsWith("192.168.137.") -> 95 // Android/Windows hotspot
                        name.startsWith("ap") || name.startsWith("swlan") || name.startsWith("wlan") -> 80
                        ip.startsWith("192.168.") -> 60
                        ip.startsWith("10.") -> 50
                        else -> 10
                    }
                    out.add(score to ip)
                }
            }
        }
        out.sortedByDescending { it.first }.map { it.second }.distinct()
    }.getOrDefault(emptyList())

    fun bestLocalIpv4(): String = localIpv4Addresses().firstOrNull() ?: "127.0.0.1"

    fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val rng = SecureRandom()
        return (1..6).map { chars[rng.nextInt(chars.length)] }.joinToString("")
    }

    fun generateEphemeralToken(): String {
        val bytes = ByteArray(8)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }
}

/**
 * Offline LAN Host Server:
 *   - TCP reliable control channel (default 50741, 0 for ephemeral tests)
 *   - UDP real-time state & input channel (default 50742, 0 for ephemeral tests)
 *   - UDP discovery responder (default 50743, <=0 disables in isolated tests)
 */
class LanHostServer(
    val hostCallsign: String,
    val hostWeaponId: String,
    val config: LanMatchConfig,
    val tcpPortRequest: Int = ArmaxIdentity.LAN_TCP_CONTROL_PORT,
    val udpPortRequest: Int = ArmaxIdentity.LAN_UDP_STATE_PORT,
    val discoveryPort: Int = ArmaxIdentity.LAN_UDP_DISCOVERY_PORT,
    val advertisedIp: String = LanIpHelper.bestLocalIpv4(),
    val sessionToken: String = LanIpHelper.generateEphemeralToken(),
    val roomCode: String = LanIpHelper.generateRoomCode(),
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val running = AtomicBoolean(false)
    private val udpSeq = AtomicInteger(0)

    private var serverSocket: ServerSocket? = null
    private var udpSocket: DatagramSocket? = null
    private var discoverySocket: DatagramSocket? = null

    lateinit var engine: HostAuthoritativeEngine
        private set

    private data class ClientConn(
        val playerId: Int,
        val socket: Socket,
        val writer: BufferedWriter,
        var udpEndpoint: InetSocketAddress? = null,
        @Volatile var lastPongMs: Long = System.currentTimeMillis(),
        @Volatile var lastPingSentMs: Long = 0L,
    )

    private val clients = ConcurrentHashMap<Int, ClientConn>()
    private val clientRemoteIps = ConcurrentHashMap<Int, String>()
    private val _state = MutableStateFlow(LanSessionUiState())
    val state: StateFlow<LanSessionUiState> = _state.asStateFlow()

    val boundTcpPort: Int get() = serverSocket?.localPort ?: tcpPortRequest
    val boundUdpPort: Int get() = udpSocket?.localPort ?: udpPortRequest
    val qrPayload: LanRoomQrPayload
        get() = LanRoomQrPayload(
            hostIp = advertisedIp,
            roomCode = roomCode,
            mode = config.mode,
            tcpPort = boundTcpPort,
            udpPort = boundUdpPort,
            protocolVersion = ArmaxIdentity.PROTOCOL_VERSION,
            sessionId = roomCode,
            sessionToken = sessionToken,
            maxPlayers = config.maxPlayers,
            hostCallsign = LanValidators.sanitizeCallsign(hostCallsign),
        )

    fun start(restoredSnapshot: LanLobbySnapshot? = null): Result<Unit> = runCatching {
        check(!running.get()) { "Host server already running" }
        val ss = ServerSocket().apply {
            reuseAddress = true
            bind(InetSocketAddress(tcpPortRequest))
        }
        val us = DatagramSocket(null).apply {
            reuseAddress = true
            bind(InetSocketAddress(udpPortRequest))
            soTimeout = 400
        }
        serverSocket = ss
        udpSocket = us

        engine = HostAuthoritativeEngine(
            sessionId = restoredSnapshot?.sessionId ?: roomCode,
            roomCode = restoredSnapshot?.roomCode ?: roomCode,
            hostIp = advertisedIp,
            tcpPort = ss.localPort,
            udpPort = us.localPort,
            sessionToken = sessionToken,
            initialConfig = restoredSnapshot?.config ?: config,
            hostCallsign = hostCallsign,
            hostWeaponId = hostWeaponId,
        )
        if (restoredSnapshot != null) {
            engine.restoreFromMigration(restoredSnapshot, newHostId = 1)
        }

        running.set(true)
        publishState(LanConnectionState.HOSTING, "Hosting $roomCode on $advertisedIp:${ss.localPort}")

        // Optional UDP discovery responder
        if (discoveryPort > 0) {
            runCatching {
                discoverySocket = DatagramSocket(null).apply {
                    reuseAddress = true
                    bind(InetSocketAddress(discoveryPort))
                    soTimeout = 500
                }
                scope.launch { runDiscoveryResponder() }
            }
        }

        scope.launch { runAcceptLoop(ss) }
        scope.launch { runUdpLoop(us) }
        scope.launch { runTickAndWatchdogLoop() }
    }

    private fun runAcceptLoop(ss: ServerSocket) {
        while (running.get() && !ss.isClosed) {
            try {
                val sock = ss.accept()
                sock.tcpNoDelay = true
                sock.soTimeout = 15_000
                scope.launch { handleTcpClient(sock) }
            } catch (_: Exception) {
                if (!running.get()) break
            }
        }
    }

    private fun handleTcpClient(socket: Socket) {
        val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
        val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
        var playerId = -1
        try {
            val joinLine = reader.readLine() ?: return
            val joinMsg = LanTcpCodec.decodeLine(joinLine, sessionToken = "", requireAuth = false) as? LanTcpMessage.JoinRequest
                ?: run {
                    sendRawLine(writer, LanTcpMessage.JoinRejected("Malformed join request"), "")
                    return
                }
            val reply = engine.joinOrReconnect(joinMsg)
            sendRawLine(writer, reply, if (reply is LanTcpMessage.JoinAccepted) "" else "")
            if (reply !is LanTcpMessage.JoinAccepted) return

            playerId = reply.playerId
            val remoteIp = socket.inetAddress?.hostAddress ?: ""
            clientRemoteIps[playerId] = remoteIp
            val conn = ClientConn(playerId, socket, writer)
            clients[playerId] = conn
            broadcastSnapshot()

            while (running.get() && !socket.isClosed) {
                val line = reader.readLine() ?: break
                val msg = LanTcpCodec.decodeLine(line, sessionToken = sessionToken, requireAuth = sessionToken.isNotEmpty())
                    ?: continue
                processClientTcpMessage(playerId, conn, msg)
            }
        } catch (_: Exception) {
            // Peer dropped unexpectedly — mark disconnected for reconnect window
        } finally {
            if (playerId > 0) {
                clients.remove(playerId)
                engine.markDisconnected(playerId)
                broadcastSnapshot()
            }
            runCatching { socket.close() }
        }
    }

    private fun processClientTcpMessage(playerId: Int, conn: ClientConn, msg: LanTcpMessage) {
        when (msg) {
            is LanTcpMessage.ReadyToggle -> {
                engine.setReady(playerId, msg.ready)
                broadcastSnapshot()
            }
            is LanTcpMessage.TeamSelect -> {
                engine.setTeam(playerId, msg.team)
                broadcastSnapshot()
            }
            is LanTcpMessage.WeaponChange -> {
                engine.setWeapon(playerId, msg.weaponId)
                broadcastSnapshot()
            }
            is LanTcpMessage.ChatMessage -> {
                val safeMsg = engine.createChatMessage(
                    senderId = playerId,
                    scope = msg.message.scope,
                    text = msg.message.text,
                    callout = msg.message.callout,
                    pingX = msg.message.pingX,
                    pingY = msg.message.pingY,
                ) ?: return
                routeChatMessage(safeMsg)
            }
            is LanTcpMessage.ActionRequest -> {
                engine.handleAction(playerId, msg)?.let { ev ->
                    broadcastTcp(ev)
                    broadcastSnapshot()
                }
            }
            is LanTcpMessage.HitReport -> {
                val events = engine.handleHitReport(playerId, msg)
                if (events.isNotEmpty()) {
                    events.forEach { broadcastTcp(it) }
                    broadcastSnapshot()
                }
            }
            is LanTcpMessage.Pong -> {
                val rtt = (System.currentTimeMillis() - msg.sentAtMs).toInt().coerceIn(0, 9999)
                conn.lastPongMs = System.currentTimeMillis()
                engine.recordHeartbeat(playerId, pingMs = rtt)
            }
            is LanTcpMessage.Ping -> {
                sendRawLine(conn.writer, LanTcpMessage.Pong(msg.sentAtMs, System.currentTimeMillis()), sessionToken)
                engine.recordHeartbeat(playerId)
            }
            is LanTcpMessage.DisconnectNotice -> {
                engine.markDisconnected(playerId)
                runCatching { conn.socket.close() }
            }
            else -> Unit
        }
    }

    private fun runUdpLoop(ds: DatagramSocket) {
        val buf = ByteArray(2048)
        while (running.get() && !ds.isClosed) {
            try {
                val pkt = DatagramPacket(buf, buf.size)
                ds.receive(pkt)
                val data = pkt.data.copyOf(pkt.length)
                val decoded = LanPacketCodec.decode(data, expectedToken = sessionToken) ?: continue
                val (header, payload) = decoded
                val pid = header.senderId
                clients[pid]?.udpEndpoint = InetSocketAddress(pkt.address, pkt.port)
                when (header.type) {
                    PacketType.PLAYER_INPUT -> {
                        val input = runCatching { json.decodeFromString<PlayerUdpInput>(payload.decodeToString()) }.getOrNull()
                        if (input != null && input.playerId == pid) {
                            engine.applyUdpInput(input)
                        }
                    }
                    PacketType.HEARTBEAT -> engine.recordHeartbeat(pid)
                    else -> Unit
                }
            } catch (_: SocketTimeoutException) {
                // Normal timeout tick
            } catch (_: Exception) {
                if (!running.get()) break
            }
        }
    }

    private fun runDiscoveryResponder() {
        val ds = discoverySocket ?: return
        val buf = ByteArray(1024)
        while (running.get() && !ds.isClosed) {
            try {
                val pkt = DatagramPacket(buf, buf.size)
                ds.receive(pkt)
                val decoded = LanPacketCodec.decode(pkt.data.copyOf(pkt.length), expectedToken = "") ?: continue
                if (decoded.first.type == PacketType.DISCOVERY_QUERY) {
                    val snap = engine.snapshot()
                    val beacon = DiscoveredLanRoom(
                        hostIp = advertisedIp,
                        tcpPort = boundTcpPort,
                        udpPort = boundUdpPort,
                        sessionId = snap.sessionId,
                        roomCode = snap.roomCode,
                        hostCallsign = hostCallsign,
                        mode = snap.config.mode,
                        playerCount = snap.players.count { it.connected },
                        maxPlayers = snap.config.maxPlayers,
                        protocolVersion = ArmaxIdentity.PROTOCOL_VERSION,
                        requiresToken = sessionToken.isNotEmpty(),
                        lastSeenMs = System.currentTimeMillis(),
                    )
                    val resp = LanPacketCodec.encode(
                        LanUdpHeader(type = PacketType.DISCOVERY_BEACON, sequence = 1, senderId = 1, timestampMs = System.currentTimeMillis().toInt()),
                        json.encodeToString(beacon).toByteArray(Charsets.UTF_8),
                    )
                    ds.send(DatagramPacket(resp, resp.size, pkt.address, pkt.port))
                }
            } catch (_: SocketTimeoutException) {
                // Normal loop check
            } catch (_: Exception) {
                if (!running.get()) break
            }
        }
    }

    private suspend fun runTickAndWatchdogLoop() {
        var tickCounter = 0
        while (running.get()) {
            val now = System.currentTimeMillis()
            val tickEvents = engine.tick(now)
            if (tickEvents.isNotEmpty()) {
                tickEvents.forEach { broadcastTcp(it) }
                broadcastSnapshot()
            }

            // 20 Hz UDP state broadcast to all registered peer endpoints
            val udpSnap = engine.buildUdpSnapshot()
            val udpBytes = LanPacketCodec.encode(
                LanUdpHeader(
                    type = PacketType.STATE_SNAPSHOT,
                    sequence = udpSeq.incrementAndGet(),
                    senderId = 1,
                    timestampMs = (now and 0x7FFFFFFFL).toInt(),
                ),
                json.encodeToString(udpSnap).toByteArray(Charsets.UTF_8),
                sessionToken = sessionToken,
            )
            clients.values.forEach { c ->
                val ep = c.udpEndpoint ?: return@forEach
                runCatching { udpSocket?.send(DatagramPacket(udpBytes, udpBytes.size, ep)) }
            }

            tickCounter += 1
            // Every ~1.5s send TCP heartbeat ping & check 6s timeouts
            if (tickCounter % 30 == 0) {
                val ping = LanTcpMessage.Ping(now)
                clients.values.forEach { c ->
                    c.lastPingSentMs = now
                    sendRawLine(c.writer, ping, sessionToken)
                }
                val timedOut = engine.sweepTimeouts(now, timeoutMs = 6_000L)
                if (timedOut.isNotEmpty()) {
                    timedOut.forEach { pid -> clients.remove(pid)?.let { runCatching { it.socket.close() } } }
                    broadcastSnapshot()
                }
                publishState(LanConnectionState.HOSTING, "Room $roomCode • ${engine.snapshot().players.count { it.connected }}/${engine.snapshot().config.maxPlayers} online")
            }
            delay(50L)
        }
    }

    // --- Host local actions ---

    fun hostUpdateConfig(newConfig: LanMatchConfig) {
        if (engine.updateConfig(1, newConfig)) broadcastSnapshot()
    }

    fun hostSetTeam(team: TeamSide) {
        engine.setTeam(1, team)
        broadcastSnapshot()
    }

    fun hostKickPlayer(targetPlayerId: Int) {
        val ev = engine.kickPlayer(1, targetPlayerId) ?: return
        clients.remove(targetPlayerId)?.let { conn ->
            sendRawLine(conn.writer, LanTcpMessage.DisconnectNotice("Removed by host"), sessionToken)
            runCatching { conn.socket.close() }
        }
        broadcastTcp(ev)
        broadcastSnapshot()
    }

    fun hostStartMatch() {
        val ev = engine.startMatch(1) ?: return
        broadcastTcp(ev)
        broadcastSnapshot()
    }

    fun hostSendChat(scope: ChatScope, text: String, callout: QuickCalloutType? = null, pingX: Float? = null, pingY: Float? = null) {
        val msg = engine.createChatMessage(1, scope, text, callout, pingX, pingY) ?: return
        routeChatMessage(msg)
    }

    fun hostSubmitHit(targetPlayerId: Int, hitZone: CombatHitZone, crosshairX: Float = 0.5f, crosshairY: Float = 0.5f) {
        val events = engine.handleHitReport(1, LanTcpMessage.HitReport(0, targetPlayerId, hitZone, crosshairX, crosshairY))
        events.forEach { broadcastTcp(it) }
        if (events.isNotEmpty()) broadcastSnapshot()
    }

    fun hostAction(action: LanActionType, targetId: Int? = null) {
        engine.handleAction(1, LanTcpMessage.ActionRequest(action, targetId))?.let { broadcastTcp(it) }
        broadcastSnapshot()
    }

    fun hostApplyLocalInput(yawDeg: Float, pitchDeg: Float, xNorm: Float, yNorm: Float) {
        engine.applyUdpInput(PlayerUdpInput(1, yawDeg, pitchDeg, xNorm, yNorm, udpSeq.incrementAndGet()))
    }

    private fun routeChatMessage(msg: LanChatMessage) {
        val hostTeam = engine.playerSummary(1)?.team
        if (msg.scope == ChatScope.ALL || hostTeam == msg.senderTeam) {
            appendLocalChat(msg)
        }
        val wire = LanTcpMessage.ChatMessage(msg)
        clients.values.forEach { conn ->
            val targetTeam = engine.playerSummary(conn.playerId)?.team
            if (msg.scope == ChatScope.ALL || targetTeam == msg.senderTeam) {
                sendRawLine(conn.writer, wire, sessionToken)
            }
        }
    }

    @Synchronized
    private fun appendLocalChat(msg: LanChatMessage) {
        val cur = _state.value
        _state.value = cur.copy(chatLog = (cur.chatLog + msg).takeLast(50))
    }

    @Synchronized
    private fun appendEvent(ev: LanTcpMessage.MatchEvent) {
        val cur = _state.value
        _state.value = cur.copy(recentEvents = (cur.recentEvents + ev).takeLast(16))
    }

    private fun broadcastTcp(msg: LanTcpMessage) {
        if (msg is LanTcpMessage.MatchEvent) appendEvent(msg)
        clients.values.forEach { c -> sendRawLine(c.writer, msg, sessionToken) }
    }

    private fun broadcastSnapshot() {
        val snap = engine.snapshot()
        val msg = LanTcpMessage.LobbySnapshot(snap)
        clients.values.forEach { c -> sendRawLine(c.writer, msg, sessionToken) }
        publishState(LanConnectionState.HOSTING, "Room $roomCode • ${snap.players.count { it.connected }}/${snap.config.maxPlayers} online", snap)
    }

    private fun sendRawLine(writer: BufferedWriter, msg: LanTcpMessage, token: String) {
        runCatching {
            synchronized(writer) {
                writer.write(LanTcpCodec.encodeLine(msg, token))
                writer.write("\n")
                writer.flush()
            }
        }
    }

    private fun publishState(conn: LanConnectionState, msg: String, snap: LanLobbySnapshot? = runCatching { engine.snapshot() }.getOrNull()) {
        _state.value = _state.value.copy(
            connectionState = conn,
            isHost = true,
            localPlayerId = 1,
            sessionToken = sessionToken,
            hostIp = advertisedIp,
            tcpPort = boundTcpPort,
            udpPort = boundUdpPort,
            statusMessage = msg,
            snapshot = snap,
        )
    }

    /** Graceful host shutdown emitting deterministic HostMigrationNotice to connected peers. */
    fun stopAndMigrateIfPossible(): LanTcpMessage.HostMigrationNotice? {
        if (!running.getAndSet(false)) return null
        val successor = runCatching { engine.electHostSuccessor() }.getOrNull()
        val notice = successor?.let { next ->
            LanTcpMessage.HostMigrationNotice(
                newHostPlayerId = next.playerId,
                newHostIp = clientRemoteIps[next.playerId]?.ifBlank { advertisedIp } ?: advertisedIp,
                newTcpPort = boundTcpPort,
                newUdpPort = boundUdpPort,
                snapshot = engine.snapshot(),
            )
        }
        if (notice != null) {
            clients.values.forEach { c -> sendRawLine(c.writer, notice, sessionToken) }
        } else {
            clients.values.forEach { c -> sendRawLine(c.writer, LanTcpMessage.DisconnectNotice("Host closed room"), sessionToken) }
        }
        clients.values.forEach { runCatching { it.socket.close() } }
        clients.clear()
        runCatching { serverSocket?.close() }
        runCatching { udpSocket?.close() }
        runCatching { discoverySocket?.close() }
        scope.cancel()
        _state.value = LanSessionUiState(
            connectionState = LanConnectionState.DISCONNECTED,
            statusMessage = "Host room closed",
            migrationNotice = notice,
        )
        return notice
    }
}

/**
 * Offline LAN Client Session with dual TCP/UDP channels, HMAC-SHA256 auth,
 * sequence-ordered snapshot interpolation, client-side prediction, reconnect, and host migration callbacks.
 */
class LanClientSession(
    private val hostIp: String,
    private val tcpPort: Int,
    private val callsign: String,
    private val weaponId: String = "arx_vector",
    private val sessionToken: String = "",
    private val onHostMigration: ((LanTcpMessage.HostMigrationNotice) -> Unit)? = null,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val active = AtomicBoolean(false)
    private var socket: Socket? = null
    private var writer: BufferedWriter? = null
    private var udpSocket: DatagramSocket? = null
    private var udpPort: Int = ArmaxIdentity.LAN_UDP_STATE_PORT
    private var lastServerUdpSeq: Int? = null
    private var reconnectToken: String? = null
    private var localPlayerId: Int = 0
    private var currentHostIp: String = hostIp
    private var currentTcpPort: Int = tcpPort

    val interpolator = LanSnapshotInterpolator()
    val prediction = ClientPredictionBuffer()

    private val _state = MutableStateFlow(LanSessionUiState(hostIp = hostIp, tcpPort = tcpPort))
    val state: StateFlow<LanSessionUiState> = _state.asStateFlow()

    fun connect() {
        if (active.getAndSet(true)) return
        scope.launch { connectLoop(allowReconnect = true) }
    }

    private suspend fun connectLoop(allowReconnect: Boolean) {
        var attempt = 0
        while (active.get()) {
            val isRetry = attempt > 0
            _state.value = _state.value.copy(
                connectionState = if (isRetry) LanConnectionState.RECONNECTING else LanConnectionState.CONNECTING,
                statusMessage = if (isRetry) "Reconnecting (attempt $attempt)..." else "Connecting to $currentHostIp:$currentTcpPort...",
                lastError = null,
            )
            try {
                val sock = Socket()
                sock.connect(InetSocketAddress(currentHostIp, currentTcpPort), 4_000)
                sock.tcpNoDelay = true
                sock.soTimeout = 15_000
                socket = sock
                val r = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
                val w = BufferedWriter(OutputStreamWriter(sock.getOutputStream(), Charsets.UTF_8))
                writer = w

                val joinReq = LanTcpMessage.JoinRequest(
                    protocolVersion = ArmaxIdentity.PROTOCOL_VERSION,
                    callsign = LanValidators.sanitizeCallsign(callsign),
                    weaponId = weaponId,
                    sessionToken = sessionToken,
                    reconnectToken = reconnectToken,
                )
                sendLine(joinReq, token = "")
                val replyLine = r.readLine() ?: throw IllegalStateException("Server closed connection during join")
                val reply = LanTcpCodec.decodeLine(replyLine, sessionToken = sessionToken, requireAuth = false)
                when (reply) {
                    is LanTcpMessage.JoinAccepted -> {
                        localPlayerId = reply.playerId
                        reconnectToken = reply.reconnectToken
                        udpPort = reply.udpPort
                        attempt = 0
                        _state.value = _state.value.copy(
                            connectionState = LanConnectionState.CONNECTED,
                            isHost = false,
                            localPlayerId = reply.playerId,
                            sessionToken = sessionToken,
                            udpPort = udpPort,
                            snapshot = reply.snapshot,
                            statusMessage = "Connected to ${reply.snapshot.roomCode} as #${reply.playerId}",
                        )
                        startUdpClient()
                        readLoop(r)
                    }
                    is LanTcpMessage.JoinRejected -> {
                        active.set(false)
                        _state.value = _state.value.copy(
                            connectionState = LanConnectionState.ERROR,
                            statusMessage = "Join rejected: ${reply.reason}",
                            lastError = reply.reason,
                        )
                        return
                    }
                    else -> throw IllegalStateException("Unexpected join reply")
                }
            } catch (e: Exception) {
                if (!active.get()) return
                _state.value = _state.value.copy(
                    connectionState = LanConnectionState.RECONNECTING,
                    lastError = e.message,
                    statusMessage = "Connection lost (${e.message ?: "error"})",
                )
            } finally {
                runCatching { socket?.close() }
                runCatching { udpSocket?.close() }
                socket = null
                writer = null
                udpSocket = null
            }

            if (!active.get() || !allowReconnect || attempt >= 3) break
            attempt += 1
            delay((500L * (1 shl (attempt - 1))).coerceAtMost(2_000L))
        }
        if (active.get()) {
            active.set(false)
            _state.value = _state.value.copy(
                connectionState = LanConnectionState.DISCONNECTED,
                statusMessage = "Disconnected from LAN host",
            )
        }
    }

    private fun startUdpClient() {
        val ds = DatagramSocket()
        ds.soTimeout = 500
        udpSocket = ds
        // Send initial heartbeat so host registers our UDP endpoint immediately
        sendUdpPacket(PacketType.HEARTBEAT, ByteArray(0))
        scope.launch {
            val buf = ByteArray(4096)
            while (active.get() && !ds.isClosed) {
                try {
                    val pkt = DatagramPacket(buf, buf.size)
                    ds.receive(pkt)
                    val decoded = LanPacketCodec.decode(pkt.data.copyOf(pkt.length), expectedToken = sessionToken) ?: continue
                    val (header, payload) = decoded
                    if (header.type == PacketType.STATE_SNAPSHOT && LanPacketCodec.isNewerSequence(header.sequence, lastServerUdpSeq)) {
                        lastServerUdpSeq = header.sequence
                        val snap = runCatching { json.decodeFromString<LanUdpSnapshotPacket>(payload.decodeToString()) }.getOrNull()
                        if (snap != null) {
                            interpolator.pushSnapshot(snap.peers, System.currentTimeMillis())
                        }
                    }
                } catch (_: SocketTimeoutException) {
                    // Normal
                } catch (_: Exception) {
                    break
                }
            }
        }
    }

    private fun readLoop(reader: BufferedReader) {
        while (active.get()) {
            val line = reader.readLine() ?: break
            val msg = LanTcpCodec.decodeLine(line, sessionToken = sessionToken, requireAuth = sessionToken.isNotEmpty()) ?: continue
            when (msg) {
                is LanTcpMessage.LobbySnapshot -> {
                    _state.value = _state.value.copy(snapshot = msg.snapshot)
                }
                is LanTcpMessage.ChatMessage -> {
                    val cur = _state.value
                    _state.value = cur.copy(chatLog = (cur.chatLog + msg.message).takeLast(50))
                }
                is LanTcpMessage.MatchEvent -> {
                    val cur = _state.value
                    _state.value = cur.copy(recentEvents = (cur.recentEvents + msg).takeLast(16))
                }
                is LanTcpMessage.Ping -> {
                    sendLine(LanTcpMessage.Pong(msg.sentAtMs, System.currentTimeMillis()), sessionToken)
                }
                is LanTcpMessage.Pong -> {
                    val rtt = (System.currentTimeMillis() - msg.sentAtMs).toInt().coerceIn(0, 9999)
                    _state.value = _state.value.copy(rttMs = rtt)
                }
                is LanTcpMessage.HostMigrationNotice -> {
                    _state.value = _state.value.copy(
                        connectionState = LanConnectionState.HOST_MIGRATING,
                        statusMessage = "Host departed — migrating to Player #${msg.newHostPlayerId}",
                        migrationNotice = msg,
                        snapshot = msg.snapshot,
                    )
                    onHostMigration?.invoke(msg)
                    currentHostIp = msg.newHostIp
                    currentTcpPort = msg.newTcpPort
                    active.set(false)
                    return
                }
                is LanTcpMessage.DisconnectNotice -> {
                    active.set(false)
                    _state.value = _state.value.copy(
                        connectionState = LanConnectionState.DISCONNECTED,
                        statusMessage = msg.reason,
                    )
                    return
                }
                else -> Unit
            }
        }
    }

    fun sendReady(ready: Boolean) = sendAsync(LanTcpMessage.ReadyToggle(ready))
    fun sendTeam(team: TeamSide) = sendAsync(LanTcpMessage.TeamSelect(team))
    fun sendWeapon(weaponId: String) = sendAsync(LanTcpMessage.WeaponChange(weaponId))
    fun sendAction(action: LanActionType, targetId: Int? = null) = sendAsync(LanTcpMessage.ActionRequest(action, targetId))
    fun sendPingNow() = sendAsync(LanTcpMessage.Ping(System.currentTimeMillis()))

    fun sendChat(scope: ChatScope, text: String, callout: QuickCalloutType? = null, pingX: Float? = null, pingY: Float? = null) {
        val me = _state.value.snapshot?.players?.firstOrNull { it.playerId == localPlayerId }
        val msg = LanChatMessage(
            id = 0L,
            senderId = localPlayerId,
            senderName = me?.callsign ?: callsign,
            senderTeam = me?.team ?: TeamSide.RED,
            scope = scope,
            text = callout?.message ?: LanValidators.sanitizeChatText(text),
            callout = callout,
            pingX = pingX,
            pingY = pingY,
            timestampMs = System.currentTimeMillis(),
        )
        sendAsync(LanTcpMessage.ChatMessage(msg))
    }

    fun sendHitReport(targetPlayerId: Int, hitZone: CombatHitZone, crosshairX: Float = 0.5f, crosshairY: Float = 0.5f) {
        val seq = prediction.pendingCount() + 1
        sendAsync(LanTcpMessage.HitReport(seq, targetPlayerId, hitZone, crosshairX, crosshairY))
    }

    fun sendInput(yawDeg: Float, pitchDeg: Float, xNorm: Float, yNorm: Float) {
        if (localPlayerId <= 0) return
        val input = prediction.nextInput(localPlayerId, yawDeg, pitchDeg, xNorm, yNorm)
        val payload = json.encodeToString(input).toByteArray(Charsets.UTF_8)
        scope.launch { sendUdpPacket(PacketType.PLAYER_INPUT, payload, seq = input.clientSeq) }
    }

    private fun sendUdpPacket(type: PacketType, payload: ByteArray, seq: Int = 1) {
        val ds = udpSocket ?: return
        runCatching {
            val bytes = LanPacketCodec.encode(
                LanUdpHeader(type = type, sequence = seq, senderId = localPlayerId, timestampMs = (System.currentTimeMillis() and 0x7FFFFFFFL).toInt()),
                payload,
                sessionToken = sessionToken,
            )
            ds.send(DatagramPacket(bytes, bytes.size, InetAddress.getByName(currentHostIp), udpPort))
        }
    }

    private fun sendAsync(msg: LanTcpMessage) {
        scope.launch { sendLine(msg, sessionToken) }
    }

    private fun sendLine(msg: LanTcpMessage, token: String) {
        val w = writer ?: return
        runCatching {
            synchronized(w) {
                w.write(LanTcpCodec.encodeLine(msg, token))
                w.write("\n")
                w.flush()
            }
        }
    }

    fun disconnect() {
        if (!active.getAndSet(false)) return
        runCatching { sendLine(LanTcpMessage.DisconnectNotice("Client left"), sessionToken) }
        runCatching { socket?.close() }
        runCatching { udpSocket?.close() }
        scope.cancel()
        _state.value = _state.value.copy(
            connectionState = LanConnectionState.DISCONNECTED,
            statusMessage = "Left room",
        )
    }
}

/**
 * Offline UDP broadcast scanner for nearby rooms on Hotspot / Wi-Fi / Wi-Fi Direct.
 */
object LanDiscoveryScanner {
    private val json = Json { ignoreUnknownKeys = true }

    fun scanNearby(discoveryPort: Int = ArmaxIdentity.LAN_UDP_DISCOVERY_PORT, timeoutMs: Int = 1200): List<DiscoveredLanRoom> {
        val found = linkedMapOf<String, DiscoveredLanRoom>()
        runCatching {
            DatagramSocket().use { ds ->
                ds.broadcast = true
                ds.soTimeout = 350
                val query = LanPacketCodec.encode(
                    LanUdpHeader(type = PacketType.DISCOVERY_QUERY, sequence = 1, senderId = 0, timestampMs = (System.currentTimeMillis() and 0x7FFFFFFFL).toInt()),
                    ByteArray(0),
                )
                val targets = mutableSetOf("255.255.255.255")
                LanIpHelper.localIpv4Addresses().forEach { ip ->
                    val parts = ip.split('.')
                    if (parts.size == 4) targets.add("${parts[0]}.${parts[1]}.${parts[2]}.255")
                }
                targets.forEach { host ->
                    runCatching { ds.send(DatagramPacket(query, query.size, InetAddress.getByName(host), discoveryPort)) }
                }
                val deadline = System.currentTimeMillis() + timeoutMs
                val buf = ByteArray(2048)
                while (System.currentTimeMillis() < deadline) {
                    try {
                        val pkt = DatagramPacket(buf, buf.size)
                        ds.receive(pkt)
                        val decoded = LanPacketCodec.decode(pkt.data.copyOf(pkt.length)) ?: continue
                        if (decoded.first.type == PacketType.DISCOVERY_BEACON) {
                            val room = json.decodeFromString<DiscoveredLanRoom>(decoded.second.decodeToString())
                            if (room.protocolVersion == ArmaxIdentity.PROTOCOL_VERSION) {
                                found["${room.hostIp}:${room.tcpPort}"] = room.copy(lastSeenMs = System.currentTimeMillis())
                            }
                        }
                    } catch (_: SocketTimeoutException) {
                        // Continue until deadline
                    }
                }
            }
        }
        return found.values.toList()
    }
}

/**
 * Shared process-wide handle linking LanLobbyScreen & UniversalArCombatScreen
 * so active TCP/UDP sockets stay alive seamlessly across navigation transitions.
 */
object LanSessionHolder {
    @Volatile var hostServer: LanHostServer? = null
        private set
    @Volatile var clientSession: LanClientSession? = null
        private set

    fun attachHost(server: LanHostServer) {
        leaveAll()
        hostServer = server
    }

    fun attachClient(client: LanClientSession) {
        leaveAll()
        clientSession = client
    }

    val isActive: Boolean get() = hostServer != null || clientSession != null

    val currentUiState: StateFlow<LanSessionUiState>?
        get() = hostServer?.state ?: clientSession?.state

    fun leaveAll() {
        hostServer?.stopAndMigrateIfPossible()
        hostServer = null
        clientSession?.disconnect()
        clientSession = null
    }

    fun sendChat(scope: ChatScope, text: String, callout: QuickCalloutType? = null, pingX: Float? = null, pingY: Float? = null) {
        hostServer?.hostSendChat(scope, text, callout, pingX, pingY)
        clientSession?.sendChat(scope, text, callout, pingX, pingY)
    }

    fun sendHitReport(targetPlayerId: Int, hitZone: CombatHitZone) {
        hostServer?.hostSubmitHit(targetPlayerId, hitZone)
        clientSession?.sendHitReport(targetPlayerId, hitZone)
    }

    fun sendAction(action: LanActionType, targetId: Int? = null) {
        hostServer?.hostAction(action, targetId)
        clientSession?.sendAction(action, targetId)
    }

    fun sendPoseInput(yawDeg: Float, pitchDeg: Float, xNorm: Float = 0.5f, yNorm: Float = 0.5f) {
        hostServer?.hostApplyLocalInput(yawDeg, pitchDeg, xNorm, yNorm)
        clientSession?.sendInput(yawDeg, pitchDeg, xNorm, yNorm)
    }
}
