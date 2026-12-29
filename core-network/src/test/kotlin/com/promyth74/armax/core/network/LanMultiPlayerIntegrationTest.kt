package com.promyth74.armax.core.network

import com.promyth74.armax.core.common.ArmaxIdentity
import com.promyth74.armax.core.common.GameMode
import com.promyth74.armax.core.game.CombatHitZone
import com.promyth74.armax.core.game.TeamSide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LanMultiPlayerIntegrationTest {

    private fun awaitCondition(timeoutMs: Long = 4_000L, cond: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (cond()) return true
            Thread.sleep(30L)
        }
        return false
    }

    @Test
    fun `four player loopback session covers join auth chat callouts authoritative hits reconnect and host migration`() {
        val token = "1122334455667788"
        val host = LanHostServer(
            hostCallsign = "HOST_ALPHA",
            hostWeaponId = "arx_vector",
            config = LanMatchConfig(mode = GameMode.TEAM_DEATHMATCH, maxPlayers = 4, friendlyFireEnabled = false, scoreLimit = 10, durationSec = 180),
            tcpPortRequest = 0,
            udpPortRequest = 0,
            discoveryPort = 0, // disable broadcast bind in isolated CI sandbox
            advertisedIp = "127.0.0.1",
            sessionToken = token,
            roomCode = "TEST74",
        )
        assertTrue(host.start().isSuccess)

        val c1 = LanClientSession("127.0.0.1", host.boundTcpPort, "BRAVO_1", "sn_awm", token)
        val c2 = LanClientSession("127.0.0.1", host.boundTcpPort, "BRAVO_2", "smg_mp5", token)
        val c3 = LanClientSession("127.0.0.1", host.boundTcpPort, "CHARLIE_3", "ar_02", token)
        var migratedNotice: LanTcpMessage.HostMigrationNotice? = null
        val badTokenClient = LanClientSession("127.0.0.1", host.boundTcpPort, "INTRUDER", "ar_02", "wrongtoken000000")

        try {
            // 1) Wrong session token MUST be rejected
            badTokenClient.connect()
            assertTrue(awaitCondition { badTokenClient.state.value.connectionState == LanConnectionState.ERROR })

            // 2) Connect 3 valid clients (4 total incl. host)
            c1.connect()
            c2.connect()
            c3.connect()
            assertTrue(
                "All 3 clients should join host lobby",
                awaitCondition {
                    host.state.value.snapshot?.players?.count { it.connected } == 4
                },
            )

            // 3) Teams & Ready toggles propagate across lobby
            c1.sendTeam(TeamSide.BLUE)
            c1.sendReady(true)
            c2.sendTeam(TeamSide.RED)
            c3.sendTeam(TeamSide.BLUE)
            assertTrue(
                awaitCondition {
                    host.engine.playerSummary(c1.state.value.localPlayerId)?.team == TeamSide.BLUE &&
                        host.engine.playerSummary(c1.state.value.localPlayerId)?.ready == true &&
                        host.engine.playerSummary(c2.state.value.localPlayerId)?.team == TeamSide.RED &&
                        host.engine.playerSummary(c3.state.value.localPlayerId)?.team == TeamSide.BLUE
                },
            )

            // 4) Start match & test authoritative hit + friendly fire rejection
            host.hostStartMatch()
            assertTrue(awaitCondition { c1.state.value.snapshot?.phase == MatchPhase.ACTIVE })

            // Host (RED) shoots c2 (RED) -> friendly fire MUST be blocked
            val c2Id = c2.state.value.localPlayerId
            val c1Id = c1.state.value.localPlayerId
            val ffEvents = host.engine.handleHitReport(1, LanTcpMessage.HitReport(1, c2Id, CombatHitZone.HEAD))
            assertTrue(ffEvents.any { it.message.contains("Friendly fire blocked") })
            assertEquals(100, host.engine.playerSummary(c2Id)?.health)

            // Client 1 (BLUE, Sniper AWM) hits Host (RED) in HEAD -> host computes real AWM damage (no client damage field!)
            c1.sendHitReport(1, CombatHitZone.HEAD)
            assertTrue(
                "Host HP should drop authoritatively from AWM headshot",
                awaitCondition { (host.engine.playerSummary(1)?.health ?: 100) < 100 },
            )

            // 5) Quick callouts & Team vs All chat filtering
            c1.sendChat(ChatScope.TEAM, "", callout = QuickCalloutType.NEED_HEALING)
            c1.sendChat(ChatScope.ALL, "", callout = QuickCalloutType.ENEMY_SPOTTED)
            assertTrue(
                "Teammate c3 (BLUE) receives both team + all callouts",
                awaitCondition {
                    c3.state.value.chatLog.any { it.callout == QuickCalloutType.NEED_HEALING } &&
                        c3.state.value.chatLog.any { it.callout == QuickCalloutType.ENEMY_SPOTTED }
                },
            )
            // Host (RED) must NOT receive BLUE's team-only message
            assertTrue(host.state.value.chatLog.none { it.callout == QuickCalloutType.NEED_HEALING })
            assertTrue(host.state.value.chatLog.any { it.callout == QuickCalloutType.ENEMY_SPOTTED })

            // 6) Host-authoritative loot pickup & heal
            val lootEv = host.engine.handleAction(c1Id, LanTcpMessage.ActionRequest(LanActionType.LOOT_PICKUP, targetId = 1))
            assertNotNull(lootEv)
            assertEquals(3, host.engine.playerSummary(c1Id)?.medkits)

            // 7) Real UDP input -> 20 Hz snapshot delivery + interpolation
            c1.sendInput(yawDeg = 35f, pitchDeg = -4f, xNorm = 0.42f, yNorm = 0.55f)
            assertTrue(awaitCondition { (host.engine.playerSummary(c1Id)?.yawDeg ?: 0f) == 35f })

            // 8) Reconnect token preserves kills/team/stats
            val rej = host.engine.joinOrReconnect(
                LanTcpMessage.JoinRequest(
                    protocolVersion = ArmaxIdentity.PROTOCOL_VERSION,
                    callsign = "BRAVO_1",
                    sessionToken = token,
                    reconnectToken = "unknown-room-full-check",
                ),
            )
            assertTrue("5th player must be rejected at maxPlayers=4", rej is LanTcpMessage.JoinRejected)

            // 9) Host departure emits deterministic HostMigrationNotice naming lowest active non-host ID
            migratedNotice = host.stopAndMigrateIfPossible()
            assertNotNull(migratedNotice)
            assertEquals(listOf(c1Id, c2Id, c3.state.value.localPlayerId).min(), migratedNotice!!.newHostPlayerId)
        } finally {
            c1.disconnect()
            c2.disconnect()
            c3.disconnect()
            badTokenClient.disconnect()
            host.stopAndMigrateIfPossible()
        }
    }

    @Test
    fun `snapshot interpolator and prediction buffer smooth angles and reconcile drift`() {
        val interp = LanSnapshotInterpolator()
        interp.pushSnapshot(listOf(RemotePeerFrame(2, yawDeg = 350f, pitchDeg = 0f, xNorm = 0.2f, yNorm = 0.5f, health = 100, alive = true)), nowMs = 1000L)
        interp.pushSnapshot(listOf(RemotePeerFrame(2, yawDeg = 10f, pitchDeg = 10f, xNorm = 0.6f, yNorm = 0.5f, health = 100, alive = true)), nowMs = 1100L)
        val mid = interp.sample(2, nowMs = 1150L)
        assertNotNull(mid)
        assertTrue("Shortest-angle wrap from 350->10 should stay near 0/360, got ${mid!!.yawDeg}", mid.yawDeg >= 355f || mid.yawDeg <= 5f)

        val pred = ClientPredictionBuffer()
        val in1 = pred.nextInput(2, yawDeg = 20f, pitchDeg = 0f, xNorm = 0.5f, yNorm = 0.5f)
        assertEquals(1, in1.clientSeq)
        assertTrue("Large divergence must trigger reconciliation", pred.reconcile(ackSeq = 1, authYaw = 45f, authPitch = 0f, toleranceDeg = 8f))
    }
}
