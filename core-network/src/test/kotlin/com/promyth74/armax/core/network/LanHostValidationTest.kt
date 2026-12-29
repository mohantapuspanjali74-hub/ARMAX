package com.promyth74.armax.core.network

import com.promyth74.armax.core.common.GameMode
import com.promyth74.armax.core.game.CombatHitZone
import com.promyth74.armax.core.game.TeamSide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LanHostValidationTest {

    private fun newHost(mode: GameMode = GameMode.BATTLE_ROYALE): HostAuthoritativeEngine =
        HostAuthoritativeEngine(
            sessionId = "s-val",
            roomCode = "VAL1",
            hostIp = "192.168.43.1",
            tcpPort = 50741,
            udpPort = 50742,
            sessionToken = "tok123",
            initialConfig = LanMatchConfig(mode = mode, maxPlayers = 4, scoreLimit = 5, durationSec = 120),
            hostCallsign = "HOST",
        )

    @Test
    fun preventsDuplicateLootPickupAndDuplicateDeathCrateClaim() {
        val host = newHost(GameMode.TEAM_DEATHMATCH)
        val c1 = (host.joinOrReconnect(LanTcpMessage.JoinRequest(callsign = "P1", sessionToken = "tok123")) as LanTcpMessage.JoinAccepted).playerId
        val c2 = (host.joinOrReconnect(LanTcpMessage.JoinRequest(callsign = "P2", sessionToken = "tok123")) as LanTcpMessage.JoinAccepted).playerId
        host.setTeam(c1, TeamSide.BLUE)
        host.setTeam(c2, TeamSide.RED)
        host.startMatch(1, nowMs = 1_000L)

        // First claim succeeds; second claim by same or different player is rejected
        assertNotNull(host.handleAction(c1, LanTcpMessage.ActionRequest(LanActionType.LOOT_PICKUP, targetId = 1)))
        assertNull(host.handleAction(c1, LanTcpMessage.ActionRequest(LanActionType.LOOT_PICKUP, targetId = 1)))
        assertNull(host.handleAction(c2, LanTcpMessage.ActionRequest(LanActionType.LOOT_PICKUP, targetId = 1)))

        // Non-existent loot ID does not pollute claimed set or succeed
        assertNull(host.handleAction(c1, LanTcpMessage.ActionRequest(LanActionType.LOOT_PICKUP, targetId = 9999)))

        // Eliminate c1 to generate a DEATH_CRATE and verify single-claim protection
        var now = 2_000L
        repeat(10) {
            host.handleHitReport(1, LanTcpMessage.HitReport(it, c1, CombatHitZone.HEAD), nowMs = now)
            now += 1_000L
        }
        val crate = host.snapshot().loot.firstOrNull { it.kind == "DEATH_CRATE" }
        assertNotNull("Host must drop DEATH_CRATE on elimination", crate)
        assertNotNull(host.handleAction(1, LanTcpMessage.ActionRequest(LanActionType.LOOT_DEATH_CRATE, targetId = crate!!.lootId)))
        assertNull(host.handleAction(c2, LanTcpMessage.ActionRequest(LanActionType.LOOT_DEATH_CRATE, targetId = crate.lootId)))
    }

    @Test
    fun preventsDuplicateMatchRewardPayout() {
        val host = newHost(GameMode.TEAM_DEATHMATCH)
        host.startMatch(1, nowMs = 1_000L)
        assertFalse("Rewards cannot be claimed before match finishes", host.claimMatchRewardsOnce())
        // Advance past durationSec
        host.tick(nowMs = 130_000L)
        assertEquals(MatchPhase.FINISHED, host.snapshot().phase)
        assertTrue("First reward payout succeeds", host.claimMatchRewardsOnce())
        assertFalse("Duplicate reward payout must be rejected", host.claimMatchRewardsOnce())
    }

    @Test
    fun validatesAllSixHealsAndRejectsInvalidUsage() {
        val host = newHost(GameMode.TEAM_DEATHMATCH)
        val c1 = (host.joinOrReconnect(LanTcpMessage.JoinRequest(callsign = "P1", sessionToken = "tok123")) as LanTcpMessage.JoinAccepted).playerId
        host.setTeam(c1, TeamSide.BLUE)
        host.startMatch(1, nowMs = 1_000L)

        // Full HP/full shield -> reject unneeded heals
        assertNull(host.handleAction(c1, LanTcpMessage.ActionRequest(LanActionType.HEAL_MEDKIT)))
        assertNull(host.handleAction(c1, LanTcpMessage.ActionRequest(LanActionType.HEAL_FIRST_AID)))
        assertNull(host.handleAction(c1, LanTcpMessage.ActionRequest(LanActionType.HEAL_BANDAGE)))

        // Damage player (absorbs shield first, then armor 50%, then HP)
        val before = host.playerSummary(c1)!!
        assertEquals(25, before.shield)
        host.handleHitReport(1, LanTcpMessage.HitReport(1, c1, CombatHitZone.HEAD), nowMs = 2_000L)
        val damaged = host.playerSummary(c1)!!
        assertTrue("Shield should drop before HP", damaged.shield < before.shield)
        assertTrue("Armor should absorb post-shield hit", damaged.armor <= before.armor)

        // Energy Drink (+40 boost), Shield Cell (+35 shield), Armor Repair Kit (+50 armor)
        assertNotNull(host.handleAction(c1, LanTcpMessage.ActionRequest(LanActionType.HEAL_ENERGY)))
        assertEquals(40, host.playerSummary(c1)!!.boost)
        assertNotNull(host.handleAction(c1, LanTcpMessage.ActionRequest(LanActionType.HEAL_SHIELD_CELL)))
        assertNotNull(host.handleAction(c1, LanTcpMessage.ActionRequest(LanActionType.HEAL_ARMOR_REPAIR)))

        // Extra damage to push HP < 75 then verify Bandage / First-Aid / Medkit
        var now = 4_000L
        repeat(2) {
            host.handleHitReport(1, LanTcpMessage.HitReport(it + 2, c1, CombatHitZone.HEAD), nowMs = now)
            now += 1_000L
        }
        if (host.playerSummary(c1)!!.health in 1..74) {
            assertNotNull(host.handleAction(c1, LanTcpMessage.ActionRequest(LanActionType.HEAL_BANDAGE)))
            assertNotNull(host.handleAction(c1, LanTcpMessage.ActionRequest(LanActionType.HEAL_FIRST_AID)))
            assertNotNull(host.handleAction(c1, LanTcpMessage.ActionRequest(LanActionType.HEAL_MEDKIT)))
        }
    }

    @Test
    fun enforcesTeamReviveAndSingleRecallStationValidation() {
        val host = newHost(GameMode.BATTLE_ROYALE)
        val ally = (host.joinOrReconnect(LanTcpMessage.JoinRequest(callsign = "ALLY", sessionToken = "tok123")) as LanTcpMessage.JoinAccepted).playerId
        val enemy = (host.joinOrReconnect(LanTcpMessage.JoinRequest(callsign = "ENEMY", sessionToken = "tok123")) as LanTcpMessage.JoinAccepted).playerId
        host.setTeam(ally, TeamSide.RED)
        host.setTeam(enemy, TeamSide.BLUE)
        host.startMatch(1, nowMs = 1_000L)

        // Knock ALLY into DBNO (RED teammate host=1 is alive)
        var now = 2_000L
        repeat(8) {
            if (!host.playerSummary(ally)!!.downed) {
                host.handleHitReport(enemy, LanTcpMessage.HitReport(it, ally, CombatHitZone.HEAD), nowMs = now)
                now += 1_000L
            }
        }
        assertTrue("Squad member must enter DBNO", host.playerSummary(ally)!!.downed)

        // Enemy cannot revive RED ally
        assertNull(host.handleAction(enemy, LanTcpMessage.ActionRequest(LanActionType.REVIVE_TEAMMATE, targetId = ally)))
        // Same-team host CAN revive DBNO ally
        assertNotNull(host.handleAction(1, LanTcpMessage.ActionRequest(LanActionType.REVIVE_TEAMMATE, targetId = ally)))
        assertFalse(host.playerSummary(ally)!!.downed)
        assertEquals(25, host.playerSummary(ally)!!.health)

        // Eliminate ENEMY (no alive BLUE teammates -> immediate elimination)
        repeat(10) {
            if (host.playerSummary(enemy)!!.alive) {
                host.handleHitReport(1, LanTcpMessage.HitReport(it + 20, enemy, CombatHitZone.HEAD), nowMs = now)
                now += 1_000L
            }
        }
        assertFalse(host.playerSummary(enemy)!!.alive)
        // Cross-team recall blocked
        assertNull(host.handleAction(1, LanTcpMessage.ActionRequest(LanActionType.TRIGGER_RECALL_STATION, targetId = enemy)))
        // Add BLUE rescuer -> recall works ONCE, second recall rejected (recallAvailable == false)
        val blueRescuer = (host.joinOrReconnect(LanTcpMessage.JoinRequest(callsign = "BLU2", sessionToken = "tok123")) as LanTcpMessage.JoinAccepted).playerId
        host.setTeam(blueRescuer, TeamSide.BLUE)
        assertNotNull(host.handleAction(blueRescuer, LanTcpMessage.ActionRequest(LanActionType.TRIGGER_RECALL_STATION, targetId = enemy)))
        assertTrue(host.playerSummary(enemy)!!.alive)
        assertFalse(host.playerSummary(enemy)!!.recallAvailable)
        assertNull(host.handleAction(blueRescuer, LanTcpMessage.ActionRequest(LanActionType.TRIGGER_RECALL_STATION, targetId = enemy)))
    }
}
