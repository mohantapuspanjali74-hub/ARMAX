package com.promyth74.armax.core.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeaponAndSurvivalTest {

    @Test
    fun `blaster builder stacks attachment modifiers and upgrades scope`() {
        val build = BlasterBuild(
            frameId = "arx_vector",
            attachments = mapOf(
                AttachmentSlot.OPTIC to "opt_4x",
                AttachmentSlot.EMITTER to "em_heavy_barrel",
                AttachmentSlot.GRIP to "grp_vertical",
                AttachmentSlot.CELL to "cell_ext",
            ),
        )
        val (stats, scope) = WeaponCatalog.computeEffectiveStats(build)
        assertEquals(ScopeTier.SCOPE_4X, scope)
        assertEquals(32, stats.damage)
        assertEquals(42, stats.magCapacity)
        assertEquals(130, stats.effectiveRangeMeters)
        assertTrue(stats.recoilKick < WeaponCatalog.weaponById("arx_vector").baseStats.recoilKick)
    }

    @Test
    fun `survival state machine handles armor knock revive heal and recall`() {
        val sm = SurvivalStateMachine(baseBleedOutSec = 30f, reviveHoldSec = 5f, squadAliveOnKnock = true)
        val initial = PlayerVitalState(health = 100, armor = 50)

        // Heavy hit knocks player into DBNO instead of instant elimination.
        val damaged = sm.applyDamage(initial, 80)
        assertEquals(LifeState.ALIVE, damaged.lifeState)
        assertEquals(10, damaged.armor)
        assertEquals(60, damaged.health)

        val knocked = sm.applyDamage(damaged, 100)
        assertEquals(LifeState.DBNO, knocked.lifeState)
        assertEquals(30f, knocked.bleedOutRemainingSec, 0.01f)

        val revived = sm.tickRevive(knocked, 5.0f)
        assertEquals(LifeState.ALIVE, revived.lifeState)
        assertEquals(25, revived.health)

        val bandaged = sm.applyHeal(revived, HealItem.BANDAGE)
        assertEquals(40, bandaged.health)

        val boosted = sm.applyHeal(bandaged, HealItem.ENERGY_DRINK)
        assertEquals(40, boosted.boost)

        // Bleed out then use Recall Beacon once.
        val knockedAgain = sm.applyDamage(boosted, 120)
        val eliminated = sm.tickBleedOut(knockedAgain, 20f)
        assertEquals(LifeState.ELIMINATED, eliminated.lifeState)

        val recalled = sm.triggerRecall(eliminated)
        assertEquals(LifeState.ALIVE, recalled.lifeState)
        assertFalse(recalled.recallAvailable)
        assertEquals(100, recalled.health)
    }

    @Test
    fun `safe zone interpolates radius cleanly across phases`() {
        val zone = SafeZoneController()
        assertEquals(200f, zone.interpolatedRadius(0, 0f), 0.01f)
        assertEquals(160f, zone.interpolatedRadius(0, 0.5f), 0.01f)
        assertEquals(120f, zone.interpolatedRadius(0, 1.0f), 0.01f)
        assertTrue(zone.isOutsideZone(135f, 120f))
        assertFalse(zone.isOutsideZone(110f, 120f))
    }
}
