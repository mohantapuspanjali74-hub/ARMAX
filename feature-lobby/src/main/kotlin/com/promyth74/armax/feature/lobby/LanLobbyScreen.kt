package com.promyth74.armax.feature.lobby

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promyth74.armax.core.common.ArmaxIdentity
import com.promyth74.armax.core.common.GameMode
import com.promyth74.armax.core.game.TeamSide
import com.promyth74.armax.core.network.ChatScope
import com.promyth74.armax.core.network.DiscoveredLanRoom
import com.promyth74.armax.core.network.LanClientSession
import com.promyth74.armax.core.network.LanConnectionMethod
import com.promyth74.armax.core.network.LanConnectionState
import com.promyth74.armax.core.network.LanDiscoveryScanner
import com.promyth74.armax.core.network.LanHostServer
import com.promyth74.armax.core.network.LanIpHelper
import com.promyth74.armax.core.network.LanMatchConfig
import com.promyth74.armax.core.network.LanSessionHolder
import com.promyth74.armax.core.network.LanSessionUiState
import com.promyth74.armax.core.network.LanValidators
import com.promyth74.armax.core.network.MatchPhase
import com.promyth74.armax.core.network.QrPairingCodec
import com.promyth74.armax.core.network.QuickCalloutType
import com.promyth74.armax.core.theme.ArmaxColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LanLobbyScreen(
    initialMode: GameMode,
    callsign: String,
    activeWeaponId: String,
    hasLanPermission: Boolean,
    onRequestLanPermission: () -> Unit,
    onEnterMatch: (GameMode) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val wifiDirect = remember { WifiDirectController(context) }

    var connectionMethod by remember { mutableStateOf(LanConnectionMethod.HOTSPOT) }
    var hostMode by remember { mutableStateOf(initialMode) }
    var maxPlayers by remember { mutableIntStateOf(initialMode.maxPlayers.coerceIn(2, 8)) }
    var friendlyFire by remember { mutableStateOf(false) }
    var scoreLimit by remember { mutableIntStateOf(20) }
    var durationSec by remember { mutableIntStateOf(300) }
    var safeZoneEnabled by remember { mutableStateOf(initialMode == GameMode.BATTLE_ROYALE) }
    var localIp by remember { mutableStateOf(LanIpHelper.bestLocalIpv4()) }

    var manualIp by remember { mutableStateOf("192.168.43.1") }
    var manualPort by remember { mutableStateOf(ArmaxIdentity.LAN_TCP_CONTROL_PORT.toString()) }
    var manualToken by remember { mutableStateOf("") }
    var showQrScanner by remember { mutableStateOf(false) }
    var scanStatus by remember { mutableStateOf("Tap SCAN NEARBY to discover local rooms.") }
    val discoveredRooms = remember { mutableStateListOf<DiscoveredLanRoom>() }

    var draftChat by remember { mutableStateOf("") }
    var chatScope by remember { mutableStateOf(ChatScope.ALL) }
    var sessionNonce by remember { mutableIntStateOf(0) }

    val activeStateFlow = remember(sessionNonce) { LanSessionHolder.currentUiState }
    val sessionState = activeStateFlow?.collectAsState()?.value ?: LanSessionUiState()

    val isConnectedOrHosting = sessionState.connectionState == LanConnectionState.HOSTING ||
        sessionState.connectionState == LanConnectionState.CONNECTED ||
        sessionState.connectionState == LanConnectionState.RECONNECTING

    // Auto-enter AR Combat Screen when host flips match phase to ACTIVE
    val activeSnap = sessionState.snapshot
    LaunchedEffect(activeSnap?.phase, isConnectedOrHosting) {
        if (isConnectedOrHosting && activeSnap?.phase == MatchPhase.ACTIVE) {
            onEnterMatch(activeSnap.config.mode)
        }
    }

    fun startHost() {
        val ip = LanIpHelper.bestLocalIpv4()
        localIp = ip
        val cfg = LanMatchConfig(
            mode = hostMode,
            maxPlayers = maxPlayers.coerceIn(2, 8),
            friendlyFireEnabled = friendlyFire,
            scoreLimit = scoreLimit,
            durationSec = durationSec,
            safeZoneEnabled = safeZoneEnabled || hostMode == GameMode.BATTLE_ROYALE,
        )
        val server = LanHostServer(
            hostCallsign = callsign,
            hostWeaponId = activeWeaponId,
            config = cfg,
            advertisedIp = ip,
        )
        scope.launch(Dispatchers.IO) {
            server.start().onSuccess {
                LanSessionHolder.attachHost(server)
                sessionNonce += 1
            }.onFailure { err ->
                scanStatus = "Host failed: ${err.message}"
            }
        }
    }

    fun joinRoom(ip: String, port: Int, token: String) {
        if (!LanValidators.isValidIpv4(ip) || !LanValidators.isValidPort(port)) {
            scanStatus = "Invalid IPv4 or port ($ip:$port)"
            return
        }
        val client = LanClientSession(
            hostIp = ip.trim(),
            tcpPort = port,
            callsign = callsign,
            weaponId = activeWeaponId,
            sessionToken = token.trim(),
            onHostMigration = { notice ->
                // Automatic migration: if we are elected successor, spin up new host with snapshot
                val myId = LanSessionHolder.clientSession?.state?.value?.localPlayerId ?: -1
                if (notice.newHostPlayerId == myId) {
                    val migratedHost = LanHostServer(
                        hostCallsign = callsign,
                        hostWeaponId = activeWeaponId,
                        config = notice.snapshot.config,
                        tcpPortRequest = notice.newTcpPort,
                        udpPortRequest = notice.newUdpPort,
                        advertisedIp = LanIpHelper.bestLocalIpv4(),
                        roomCode = notice.snapshot.roomCode,
                    )
                    scope.launch(Dispatchers.IO) {
                        migratedHost.start(restoredSnapshot = notice.snapshot).onSuccess {
                            LanSessionHolder.attachHost(migratedHost)
                            sessionNonce += 1
                        }
                    }
                }
            },
        )
        LanSessionHolder.attachClient(client)
        client.connect()
        sessionNonce += 1
    }

    fun leaveSession() {
        LanSessionHolder.leaveAll()
        sessionNonce += 1
        scanStatus = "Left room."
    }

    fun runDiscovery() {
        scanStatus = "Scanning UDP 50743 for local ARMAX rooms..."
        scope.launch {
            val found = withContext(Dispatchers.IO) { LanDiscoveryScanner.scanNearby(timeoutMs = 1200) }
            discoveredRooms.clear()
            discoveredRooms.addAll(found)
            scanStatus = if (found.isEmpty()) "No local rooms found. Try QR or Manual IP." else "Found ${found.size} room(s)."
        }
    }

    if (showQrScanner) {
        OfflineQrScannerDialog(
            onDecoded = { payload ->
                showQrScanner = false
                manualIp = payload.hostIp
                manualPort = payload.tcpPort.toString()
                manualToken = payload.sessionToken
                joinRoom(payload.hostIp, payload.tcpPort, payload.sessionToken)
            },
            onDismiss = { showQrScanner = false },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = if (isConnectedOrHosting) "LAN ROOM • ${sessionState.snapshot?.roomCode ?: "---"}" else "OFFLINE LAN MULTIPLAYER",
                    color = ArmaxColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.6.sp,
                )
                Text(
                    text = "Zero internet • ${sessionState.connectionState.label} • IP $localIp • ${sessionState.statusMessage}",
                    color = if (sessionState.connectionState == LanConnectionState.ERROR) ArmaxColors.Crimson else ArmaxColors.Cyan,
                    fontSize = 9.sp,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!hasLanPermission) {
                    SmallPill("GRANT NEARBY", true) { onRequestLanPermission() }
                }
                if (isConnectedOrHosting) {
                    SmallPill("LEAVE ROOM", false) { leaveSession() }
                }
                SmallPill("← BACK", false) {
                    if (!isConnectedOrHosting) onBack() else {
                        leaveSession()
                        onBack()
                    }
                }
            }
        }

        if (!isConnectedOrHosting) {
            // === SETUP / HOST / JOIN ===
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // LEFT: Host Game + Connection Methods
                Column(
                    modifier = Modifier
                        .weight(0.48f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(ArmaxColors.Carbon)
                        .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Text("CONNECTION METHOD", color = ArmaxColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LanConnectionMethod.entries.forEach { method ->
                            SmallPill(method.label, connectionMethod == method) { connectionMethod = method }
                        }
                    }
                    if (connectionMethod == LanConnectionMethod.WIFI_DIRECT) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SmallPill("CREATE P2P GROUP", false) {
                                wifiDirect.createGroup { msg ->
                                    scanStatus = msg
                                    localIp = LanIpHelper.bestLocalIpv4()
                                }
                            }
                            SmallPill("SCAN P2P PEERS", false) {
                                wifiDirect.discoverPeers({ scanStatus = it }) { peers ->
                                    scanStatus = "Wi-Fi Direct peers: ${peers.size}"
                                }
                            }
                        }
                    } else {
                        Text(
                            text = if (connectionMethod == LanConnectionMethod.HOTSPOT) {
                                "Turn ON Mobile Hotspot on Host phone. Other players connect to it, then scan QR or tap Discover."
                            } else {
                                "Connect all phones to the same local Wi-Fi router (no internet required)."
                            },
                            color = ArmaxColors.TextSecondary,
                            fontSize = 9.sp,
                        )
                    }

                    Text("HOST NEW ROOM", color = ArmaxColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        GameMode.entries.filter { it.maxPlayers > 1 }.forEach { m ->
                            SmallPill(m.title, hostMode == m) { hostMode = m }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("MAX PLAYERS: $maxPlayers (2–8)", color = ArmaxColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            SmallPill("-", false) { maxPlayers = (maxPlayers - 1).coerceAtLeast(2) }
                            SmallPill("+", false) { maxPlayers = (maxPlayers + 1).coerceAtMost(8) }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("SCORE LIMIT: $scoreLimit  •  ${durationSec / 60}m", color = ArmaxColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            SmallPill("15", scoreLimit == 15) { scoreLimit = 15 }
                            SmallPill("25", scoreLimit == 25) { scoreLimit = 25 }
                            SmallPill("5m", durationSec == 300) { durationSec = 300 }
                            SmallPill("8m", durationSec == 480) { durationSec = 480 }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("FRIENDLY FIRE", color = ArmaxColors.TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Switch(checked = friendlyFire, onCheckedChange = { friendlyFire = it })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("BR SAFE ZONE SHRINK", color = ArmaxColors.TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Switch(checked = safeZoneEnabled, onCheckedChange = { safeZoneEnabled = it })
                    }
                    Button(
                        onClick = { startHost() },
                        colors = ButtonDefaults.buttonColors(containerColor = ArmaxColors.Amber, contentColor = ArmaxColors.Obsidian),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.fillMaxWidth().height(38.dp),
                    ) {
                        Text("HOST GAME (TCP 50741 / UDP 50742)", fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                }

                // RIGHT: Join Game (Discovery + QR + Manual IP)
                Column(
                    modifier = Modifier
                        .weight(0.52f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(ArmaxColors.Carbon)
                        .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("JOIN NEARBY GAME", color = ArmaxColors.Cyan, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SmallPill("SCAN QR", true) { showQrScanner = true }
                            SmallPill("SCAN NEARBY", false) { runDiscovery() }
                        }
                    }
                    Text(scanStatus, color = ArmaxColors.TextSecondary, fontSize = 9.sp)

                    if (discoveredRooms.isNotEmpty()) {
                        LazyColumn(modifier = Modifier.weight(0.45f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(discoveredRooms, key = { "${it.hostIp}:${it.tcpPort}" }) { room ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(ArmaxColors.SurfaceElevated)
                                        .border(1.dp, ArmaxColors.Cyan.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                                        .clickable { joinRoom(room.hostIp, room.tcpPort, manualToken) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text("${room.roomCode} • ${room.mode.title}", color = ArmaxColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                        Text("${room.hostCallsign} • ${room.hostIp}:${room.tcpPort} • ${room.playerCount}/${room.maxPlayers}P", color = ArmaxColors.TextSecondary, fontSize = 8.sp)
                                    }
                                    Text("JOIN →", color = ArmaxColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                }
                            }
                        }
                    }

                    Text("MANUAL IP CONNECTION", color = ArmaxColors.TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = manualIp,
                            onValueChange = { manualIp = it },
                            label = { Text("Host IP", fontSize = 9.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f),
                        )
                        OutlinedTextField(
                            value = manualPort,
                            onValueChange = { manualPort = it.filter(Char::isDigit).take(5) },
                            label = { Text("Port", fontSize = 9.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(0.7f),
                        )
                    }
                    OutlinedTextField(
                        value = manualToken,
                        onValueChange = { manualToken = it.trim().take(32) },
                        label = { Text("Session Token (optional / auto-filled by QR)", fontSize = 9.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            joinRoom(
                                ip = manualIp,
                                port = manualPort.toIntOrNull() ?: ArmaxIdentity.LAN_TCP_CONTROL_PORT,
                                token = manualToken,
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ArmaxColors.Crimson, contentColor = Color.White),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.fillMaxWidth().height(38.dp),
                    ) {
                        Text("CONNECT TO HOST", fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        } else {
            // === ACTIVE ROOM: Players, QR Pairing, Team/Ready/Host Controls, Quick Chat ===
            val snap = sessionState.snapshot
            val myPlayer = snap?.players?.firstOrNull { it.playerId == sessionState.localPlayerId }
            val hostServer = LanSessionHolder.hostServer
            val clientSession = LanSessionHolder.clientSession

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // LEFT: Player List & Team/Ready/Host Controls
                Column(
                    modifier = Modifier
                        .weight(0.46f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(ArmaxColors.Carbon)
                        .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "PLAYERS (${snap?.players?.count { it.connected } ?: 0}/${snap?.config?.maxPlayers ?: maxPlayers}) • ${snap?.config?.mode?.title ?: hostMode.title}",
                        color = ArmaxColors.Amber,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                    )
                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(snap?.players ?: emptyList(), key = { it.playerId }) { p ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(ArmaxColors.SurfaceElevated)
                                    .border(1.dp, if (p.team == TeamSide.BLUE) ArmaxColors.Cyan.copy(alpha = 0.5f) else ArmaxColors.Crimson.copy(alpha = 0.5f), RoundedCornerShape(3.dp))
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    val tags = buildList {
                                        if (p.isHost) add("HOST")
                                        if (p.playerId == sessionState.localPlayerId) add("YOU")
                                        if (!p.connected) add("DROPPED")
                                    }.joinToString(" • ")
                                    Text(
                                        text = "${p.callsign} ${if (tags.isNotEmpty()) "[$tags]" else ""}",
                                        color = if (p.connected) ArmaxColors.TextPrimary else ArmaxColors.TextMuted,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                    )
                                    Text(
                                        text = "TEAM ${p.team.label} • ${if (p.ready) "READY" else "WAITING"} • ${p.pingMs}ms",
                                        color = if (p.ready) ArmaxColors.Cyan else ArmaxColors.TextSecondary,
                                        fontSize = 8.sp,
                                    )
                                }
                                if (sessionState.isHost && !p.isHost) {
                                    SmallPill("KICK", false) { hostServer?.hostKickPlayer(p.playerId) }
                                }
                            }
                        }
                    }

                    // Team & Ready Controls
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        SmallPill("RED", myPlayer?.team == TeamSide.RED) {
                            if (sessionState.isHost) hostServer?.hostSetTeam(TeamSide.RED) else clientSession?.sendTeam(TeamSide.RED)
                        }
                        SmallPill("BLUE", myPlayer?.team == TeamSide.BLUE) {
                            if (sessionState.isHost) hostServer?.hostSetTeam(TeamSide.BLUE) else clientSession?.sendTeam(TeamSide.BLUE)
                        }
                        if (!sessionState.isHost) {
                            val isReady = myPlayer?.ready == true
                            SmallPill(if (isReady) "READY ✓" else "READY UP", isReady) {
                                clientSession?.sendReady(!isReady)
                            }
                        }
                    }

                    if (sessionState.isHost && hostServer != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                onClick = { hostServer.hostStartMatch() },
                                colors = ButtonDefaults.buttonColors(containerColor = ArmaxColors.Amber, contentColor = ArmaxColors.Obsidian),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier.weight(1f).height(36.dp),
                            ) {
                                Text("START MATCH", fontSize = 10.sp, fontWeight = FontWeight.Black)
                            }
                            SmallPill(if (snap?.config?.isLocked == true) "UNLOCK" else "LOCK", snap?.config?.isLocked == true) {
                                snap?.config?.let { hostServer.hostUpdateConfig(it.copy(isLocked = !it.isLocked)) }
                            }
                        }
                    } else {
                        Text("Waiting for Host to start match... (RTT ${sessionState.rttMs}ms)", color = ArmaxColors.TextSecondary, fontSize = 9.sp)
                    }
                }

                // CENTER: Live Scannable QR Pairing Code (Zero private credentials!)
                Column(
                    modifier = Modifier
                        .weight(0.24f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(ArmaxColors.Carbon)
                        .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("QR PAIRING", color = ArmaxColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    Spacer(modifier = Modifier.height(6.dp))
                    val qr = remember(snap?.roomCode, sessionState.hostIp, sessionState.tcpPort, sessionState.sessionToken) {
                        hostServer?.qrPayload ?: snap?.let {
                            com.promyth74.armax.core.network.LanRoomQrPayload(
                                hostIp = sessionState.hostIp.ifBlank { "127.0.0.1" },
                                roomCode = it.roomCode,
                                mode = it.config.mode,
                                tcpPort = sessionState.tcpPort,
                                udpPort = sessionState.udpPort,
                                sessionId = it.sessionId,
                                sessionToken = sessionState.sessionToken,
                                maxPlayers = it.config.maxPlayers,
                                hostCallsign = callsign,
                            )
                        }
                    }
                    if (qr != null) {
                        QrCodeCanvas(payload = qr, size = 128.dp)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("${qr.hostIp}:${qr.tcpPort}", color = ArmaxColors.Cyan, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        Text("CODE ${qr.roomCode}", color = ArmaxColors.TextPrimary, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        Text("TOKEN ${qr.sessionToken.take(6)}…", color = ArmaxColors.TextMuted, fontSize = 7.sp)
                    }
                }

                // RIGHT: Quick Chat & Callouts
                Column(
                    modifier = Modifier
                        .weight(0.30f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(ArmaxColors.Carbon)
                        .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("COMMS", color = ArmaxColors.Cyan, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            ChatScope.entries.forEach { sc ->
                                SmallPill(sc.label, chatScope == sc) { chatScope = sc }
                            }
                        }
                    }
                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        items(sessionState.chatLog, key = { it.id }) { m ->
                            val scopeColor = if (m.scope == ChatScope.TEAM) ArmaxColors.Cyan else ArmaxColors.Amber
                            Text(
                                text = "[${m.scope.label}] ${m.senderName}: ${m.text}",
                                color = scopeColor,
                                fontSize = 9.sp,
                            )
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(
                            QuickCalloutType.ENEMY_SPOTTED,
                            QuickCalloutType.NEED_ASSISTANCE,
                            QuickCalloutType.NEED_AMMO,
                            QuickCalloutType.NEED_HEALING,
                            QuickCalloutType.FOLLOW_ME,
                            QuickCalloutType.REVIVE_REQUEST,
                        ).forEach { call ->
                            SmallPill(call.label, false) {
                                LanSessionHolder.sendChat(chatScope, call.message, callout = call)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = draftChat,
                            onValueChange = { if (it.length <= 120) draftChat = it },
                            label = { Text("Message", fontSize = 8.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        SmallPill("SEND", true) {
                            if (draftChat.isNotBlank()) {
                                LanSessionHolder.sendChat(chatScope, draftChat)
                                draftChat = ""
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallPill(text: String, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(if (active) ArmaxColors.Amber else ArmaxColors.SurfaceElevated)
            .border(1.dp, if (active) ArmaxColors.Amber else ArmaxColors.SurfaceBorder, RoundedCornerShape(3.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (active) ArmaxColors.Obsidian else ArmaxColors.TextPrimary,
            fontSize = 8.sp,
            fontWeight = FontWeight.Black,
        )
    }
}
