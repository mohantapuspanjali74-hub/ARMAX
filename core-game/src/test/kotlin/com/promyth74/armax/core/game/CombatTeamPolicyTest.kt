package com.promyth74.armax.core.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CombatTeamPolicyTest {

    @Test
    fun `explicit team assignment overrides hsv color heuristic`() {
        val decision = TeamHitPolicy.evaluate(
            shooterTeam = TeamSide.RED,
            explicitTargetTeam = TeamSide.BLUE,
            hsvColorHint = TeamSide.RED, // lighting tricked color hint!
            friendlyFireEnabled = false,
            allowColorHeuristicFallback = true,
        )
        assertEquals(TeamSide.BLUE, decision.effectiveTeam)
        assertEquals(TeamDecisionSource.EXPLICIT_ASSIGNMENT, decision.source)
        assertFalse(decision.friendlyFireBlocked)
    }

    @Test
    fun `friendly fire toggle blocks or allows teammate hits`() {
        val blocked = TeamHitPolicy.evaluate(
            shooterTeam = TeamSide.BLUE,
            explicitTargetTeam = TeamSide.NONE,
            hsvColorHint = TeamSide.BLUE,
            friendlyFireEnabled = false,
            allowColorHeuristicFallback = true,
        )
        assertTrue(blocked.friendlyFireBlocked)
        assertEquals(TeamDecisionSource.HSV_COLOR_HEURISTIC, blocked.source)

        val allowed = TeamHitPolicy.evaluate(
            shooterTeam = TeamSide.BLUE,
            explicitTargetTeam = TeamSide.BLUE,
            hsvColorHint = TeamSide.NONE,
            friendlyFireEnabled = true,
            allowColorHeuristicFallback = false,
        )
        assertFalse(allowed.friendlyFireBlocked)
    }

    @Test
    fun `local match authority tracks eliminations and ignores blocked friendly fire`() {
        val auth = LocalMatchAuthority(maxHp = 100)
        val blockedEvent = CombatHitEvent(
            eventId = 1,
            timestampMs = 10L,
            shooterId = "p1",
            shooterTeam = TeamSide.RED,
            targetTrackId = 2,
            targetTeam = TeamSide.RED,
            teamDecisionSource = TeamDecisionSource.EXPLICIT_ASSIGNMENT,
            hitZone = CombatHitZone.HEAD,
            isCrit = true,
            damage = 0,
            blockedByFriendlyFire = true,
            crosshairX = 0.5f,
            crosshairY = 0.5f,
            confidence = 0.9f,
        )
        assertNull(auth.submitHit(blockedEvent))
        assertEquals(1, auth.totalBlockedFriendly)
        assertEquals(100, auth.healthOf(2))

        val killEvent = blockedEvent.copy(
            eventId = 2,
            targetTeam = TeamSide.BLUE,
            blockedByFriendlyFire = false,
            damage = 110,
        )
        val notif = auth.submitHit(killEvent)
        assertNotNull(notif)
        assertTrue(notif!!.message.contains("HEADSHOT ELIMINATION"))
        assertEquals(1, auth.totalEliminations)
        assertEquals(1, auth.totalHeadshots)
    }
}
