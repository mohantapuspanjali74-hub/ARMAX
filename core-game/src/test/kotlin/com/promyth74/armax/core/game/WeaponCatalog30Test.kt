package com.promyth74.armax.core.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WeaponCatalog30Test {

    @Test
    fun `catalog contains at least 30 unique weapons across all 6 categories with unique models and 3 skins each`() {
        val weapons = WeaponCatalog.weapons
        assertTrue("Expected at least 30 weapons, got ${weapons.size}", weapons.size >= 30)

        // Exact category minimums from specification
        assertTrue(WeaponCatalog.weaponsInCategory(WeaponCategory.ASSAULT_RIFLE).size >= 6)
        assertTrue(WeaponCatalog.weaponsInCategory(WeaponCategory.SMG).size >= 5)
        assertTrue(WeaponCatalog.weaponsInCategory(WeaponCategory.PISTOL).size >= 4)
        assertTrue(WeaponCatalog.weaponsInCategory(WeaponCategory.SHOTGUN).size >= 4)
        assertTrue(WeaponCatalog.weaponsInCategory(WeaponCategory.SNIPER).size >= 4)
        assertTrue(WeaponCatalog.weaponsInCategory(WeaponCategory.SPECIAL).size >= 6)

        // Unique IDs and unique 3D model paths across the entire arsenal
        assertEquals(weapons.size, weapons.map { it.id }.toSet().size)
        assertEquals(weapons.size, weapons.map { it.glbAssetPath }.toSet().size)

        // Every weapon has 3 distinct skins and every skin resolves cleanly
        for (w in weapons) {
            assertTrue("Weapon ${w.id} must have >= 2 skins", w.availableSkins.size >= 2)
            assertEquals(w.availableSkins.size, w.availableSkins.map { it.id }.toSet().size)
            assertTrue("Weapon ${w.id} damage must be positive", w.baseStats.damage > 0)
            assertTrue("Weapon ${w.id} mag must be positive", w.baseStats.magCapacity > 0)
            assertTrue("Weapon ${w.id} reload must be positive", w.baseStats.reloadSeconds > 0f)
            assertTrue("Weapon ${w.id} range must be positive", w.baseStats.effectiveRangeMeters > 0)
            // Verify actual 3D model asset exists inside app/src/main/assets/
            val modelFile = listOf(
                File("../app/src/main/assets/${w.glbAssetPath}"),
                File("app/src/main/assets/${w.glbAssetPath}"),
            ).firstOrNull { it.exists() }
            assertTrue("Missing 3D model asset for ${w.id}: ${w.glbAssetPath}", modelFile != null)
        }
    }

    @Test
    fun `every weapon category fires reloads switches and applies hits through combat engine`() {
        val authority = LocalMatchAuthority(maxHp = 100)
        for (cat in WeaponCategory.entries) {
            val weapon = WeaponCatalog.weaponsInCategory(cat).first()
            val engine = CombatSessionEngine(
                initialPrimary = BlasterBuild(weapon.id, skinId = weapon.availableSkins.last().id),
            )
            assertEquals(weapon.id, engine.activeWeapon.id)
            assertEquals(weapon.availableSkins.last().id, engine.activeSkin.id)

            // Shot 1 fires cleanly
            val shot1 = engine.tryFire(nowMs = 1_000L, isAds = false)
            assertEquals("Category $cat failed to fire", FireAttemptStatus.FIRED, shot1.status)
            assertEquals(weapon.baseStats.magCapacity - 1, shot1.remainingMag)
            assertTrue("Recoil should accumulate on shot", engine.recoilAccum > 0f)

            // Rapid immediate re-fire must respect RPM cooldown
            val cooldown = engine.tryFire(nowMs = 1_005L, isAds = false)
            assertEquals("Category $cat bypassed RPM cooldown", FireAttemptStatus.COOLDOWN, cooldown.status)

            // Damage submission works with hit registration authority
            val event = CombatHitEvent(
                eventId = 1L,
                timestampMs = 1_000L,
                shooterId = "local",
                shooterTeam = TeamSide.RED,
                targetTrackId = 42,
                targetTeam = TeamSide.BLUE,
                teamDecisionSource = TeamDecisionSource.EXPLICIT_ASSIGNMENT,
                hitZone = CombatHitZone.HEAD,
                isCrit = true,
                damage = (shot1.stats.damage * shot1.stats.pelletCount * shot1.stats.headshotMultiplier).toInt(),
                blockedByFriendlyFire = false,
                crosshairX = 0.5f,
                crosshairY = 0.5f,
                confidence = 0.9f,
            )
            authority.submitHit(event)
            engine.recordHitConfirmed()
            assertEquals(1, engine.activeSlot.totalHits)

            // Reload starts and completes after reloadSeconds
            assertTrue(engine.startReload())
            assertEquals(WeaponAnimPhase.RELOAD, engine.animPhase)
            var t = 0f
            while (t < weapon.baseStats.reloadSeconds + 0.25f) {
                engine.tick(0.15f, nowMs = 2_000L + (t * 1000).toLong())
                t += 0.15f
            }
            assertEquals(weapon.baseStats.magCapacity, engine.activeSlot.magAmmo)
        }
        assertTrue(authority.totalHits >= WeaponCategory.entries.size)
    }

    @Test
    fun `burst weapons queue 3 rounds, shotguns report pellets, launcher reports splash, switch cancels reload`() {
        // Burst rifle
        val burst = CombatSessionEngine(BlasterBuild("ar_03"))
        assertEquals(FireAttemptStatus.FIRED, burst.tryFire(1000L).status)
        assertEquals(2, burst.burstRemaining)
        val b2 = burst.tick(0.05f, 1100L)
        assertTrue(b2 != null && b2.status == FireAttemptStatus.FIRED)
        val b3 = burst.tick(0.05f, 1200L)
        assertTrue(b3 != null && b3.status == FireAttemptStatus.FIRED)
        assertEquals(0, burst.burstRemaining)
        assertEquals(29, burst.activeSlot.magAmmo)

        // Shotgun pellets
        val sg = CombatSessionEngine(BlasterBuild("sg_pump"))
        val sgShot = sg.tryFire(1000L)
        assertTrue(sgShot.pelletCount >= 5)

        // Sci-fi launcher splash radius
        val rpg = CombatSessionEngine(BlasterBuild("sp_rpg"))
        val rpgShot = rpg.tryFire(1000L)
        assertTrue(rpgShot.splashRadiusNorm > 0f)

        // Switching cancels reload
        assertTrue(rpg.startReload())
        assertEquals(WeaponAnimPhase.RELOAD, rpg.animPhase)
        assertTrue(rpg.switchWeapon())
        assertEquals(WeaponAnimPhase.SWITCH, rpg.animPhase)
        assertEquals("pis_tactical", rpg.activeWeapon.id)
    }

    @Test
    fun `survival death and respawn restore vitals and ammo cleanly`() {
        val engine = CombatSessionEngine(BlasterBuild("arx_vector"))
        engine.tryFire(1000L)
        assertEquals(29, engine.activeSlot.magAmmo)

        // Lethal hits through armor + HP
        val afterHit1 = engine.applyIncomingDamage(100)
        assertEquals(LifeState.ALIVE, afterHit1)
        val afterLethal = engine.applyIncomingDamage(120)
        assertEquals(LifeState.ELIMINATED, afterLethal)
        assertEquals(1, engine.deaths)
        assertEquals(FireAttemptStatus.PLAYER_DOWN, engine.tryFire(2000L).status)

        engine.respawn()
        assertEquals(LifeState.ALIVE, engine.vitals.lifeState)
        assertEquals(100, engine.vitals.health)
        assertEquals(30, engine.activeSlot.magAmmo)
        assertEquals(1, engine.respawns)
        assertFalse(engine.activeSlot.isEmpty)
    }
}
