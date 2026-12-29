package com.promyth74.armax.core.game

import com.promyth74.armax.core.common.GameMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AllGameModesTest {

    @Test
    fun mapCatalogCoversAllSixArenaArchetypesWithValidPoints() {
        assertEquals(6, MapCatalog.maps.size)
        val envs = MapCatalog.maps.map { it.environment }.toSet()
        assertEquals(ArenaEnvironment.entries.toSet(), envs)
        MapCatalog.maps.forEach { m ->
            assertTrue("Map ${m.id} must have >=4 spawns", m.spawnPoints.size >= 4)
            assertTrue("Map ${m.id} must have >=4 loot points", m.lootPoints.size >= 4)
            assertTrue("Map ${m.id} must have cover objects", m.coverObjects.isNotEmpty())
            assertTrue("Map ${m.id} size must be compact for OPPO F11", m.sizeMeters in 20f..150f)
        }
    }

    @Test
    fun freeForAllTracksIndividualScoreboardRespawnAndVictory() {
        val rules = CustomMatchRules.defaultsFor(GameMode.FREE_FOR_ALL).copy(scoreLimit = 2, botCount = 3)
        val engine = GameModeMatchEngine(GameMode.FREE_FOR_ALL, rules, previousHighScore = 50)
        engine.startFromLobby(skipCountdown = true)
        assertEquals(MatchLifecyclePhase.ACTIVE, engine.phase)
        assertEquals(3, engine.enemies.size)

        val rifle = WeaponCatalog.weaponById("sn_awm")
        engine.applyPlayerShot(engine.enemies[0].id, rifle, isHeadshot = true)
        assertEquals(1, engine.playerKills)
        assertTrue(engine.enemies[0].alive) // bots respawn in FFA!

        engine.applyPlayerShot(engine.enemies[1].id, rifle, isHeadshot = true)
        assertEquals(MatchLifecyclePhase.FINISHED, engine.phase)
        assertTrue(engine.rewards!!.newHighScore)
        assertTrue(engine.buildScoreboard().first().isMvp)
    }

    @Test
    fun teamDeathmatchBalancesTeamsBlocksFriendlyFireAndDeclaresMvp() {
        val rules = CustomMatchRules.defaultsFor(GameMode.TEAM_DEATHMATCH).copy(scoreLimit = 2, botCount = 5, friendlyFireEnabled = false)
        val engine = GameModeMatchEngine(GameMode.TEAM_DEATHMATCH, rules)
        engine.startFromLobby(skipCountdown = true)

        val redCount = 1 + engine.enemies.count { it.team == TeamSide.RED }
        val blueCount = engine.enemies.count { it.team == TeamSide.BLUE }
        assertTrue("Teams should be balanced: red=$redCount blue=$blueCount", kotlin.math.abs(redCount - blueCount) <= 1)

        val sniper = WeaponCatalog.weaponById("sn_awm")
        val ally = engine.enemies.firstOrNull { it.team == TeamSide.RED }
        if (ally != null) {
            val ffMsg = engine.applyPlayerShot(ally.id, sniper, isHeadshot = true)
            assertTrue(ffMsg!!.text.contains("Friendly fire blocked"))
        }

        val foe = engine.enemies.first { it.team == TeamSide.BLUE }
        engine.applyPlayerShot(foe.id, sniper, isHeadshot = true)
        engine.applyPlayerShot(foe.id, sniper, isHeadshot = true)
        assertEquals(2, engine.redTeamScore)
        assertEquals(MatchLifecyclePhase.FINISHED, engine.phase)
        assertTrue(engine.rewards!!.outcomeLabel.contains("RED TEAM"))
    }

    @Test
    fun battleRoyaleCoversDropLootZoneEliminationSpectatorAndWinner() {
        val rules = CustomMatchRules.defaultsFor(GameMode.BATTLE_ROYALE).copy(brFormat = BrTeamFormat.DUO, botCount = 3, durationSec = 100)
        val engine = GameModeMatchEngine(GameMode.BATTLE_ROYALE, rules)
        engine.startFromLobby(skipCountdown = true)
        assertEquals(MatchLifecyclePhase.DROP_PHASE, engine.phase)

        // Advance past drop phase
        repeat(20) { engine.step(0.25f) }
        assertEquals(MatchLifecyclePhase.ACTIVE, engine.phase)
        assertTrue(engine.safeZoneActive)

        // Loot pickup
        val lootId = engine.loot.first().id
        assertTrue(engine.collectLoot(lootId))
        assertTrue(engine.loot.first().claimed)

        // Safe zone shrinks over time
        val r0 = engine.safeZoneRadiusNorm
        repeat(160) { engine.step(0.25f) }
        assertTrue("Safe zone must shrink: $r0 -> ${engine.safeZoneRadiusNorm}", engine.safeZoneRadiusNorm < r0)

        // First fatal hit in BR Duo knocks player into DBNO; finishing hit eliminates into SPECTATING
        engine.applyDamageToPlayer(500)
        assertEquals(LifeState.DBNO, engine.playerLifeState)
        assertTrue(engine.playerDowned)
        engine.applyDamageToPlayer(500)
        assertEquals(LifeState.ELIMINATED, engine.playerLifeState)
        assertEquals(MatchLifecyclePhase.SPECTATING, engine.phase)
        assertNotNull(engine.spectatingTargetId)
        engine.cycleSpectateTarget()
    }

    @Test
    fun soloZombieAndDroneModesSpawnWavesBossesAndMovementPatterns() {
        // Solo Survival
        val solo = GameModeMatchEngine(GameMode.SOLO_OPS, CustomMatchRules.defaultsFor(GameMode.SOLO_OPS).copy(scoreLimit = 3))
        solo.startFromLobby(skipCountdown = true)
        assertTrue(solo.enemies.any { it.kind == EnemyKind.BOT } && solo.enemies.any { it.kind.name.startsWith("DRONE") })

        // Zombie Survival wave 1 -> clear -> wave 2 -> clear -> wave 3 boss!
        val zRules = CustomMatchRules.defaultsFor(GameMode.ZOMBIE_SURVIVAL).copy(scoreLimit = 3)
        val zombies = GameModeMatchEngine(GameMode.ZOMBIE_SURVIVAL, zRules)
        zombies.startFromLobby(skipCountdown = true)
        val rail = WeaponCatalog.weaponById("sp_rail")
        assertTrue(zombies.enemies.any { it.kind == EnemyKind.ZOMBIE_RUNNER })
        assertTrue(zombies.enemies.any { it.kind == EnemyKind.ZOMBIE_SHAMBLER })
        while (zombies.waveNumber < 3 && zombies.phase == MatchLifecyclePhase.ACTIVE) {
            val alive = zombies.enemies.filter { it.alive }
            alive.forEach { zombies.applyPlayerShot(it.id, rail, isHeadshot = true); zombies.applyPlayerShot(it.id, rail, isHeadshot = true) }
        }
        assertEquals(3, zombies.waveNumber)
        assertTrue("Wave 3 must spawn Zombie Boss", zombies.enemies.any { it.kind == EnemyKind.ZOMBIE_BOSS })

        // Drone Combat verifies distinct patterns update bearing/elevation over time
        val drones = GameModeMatchEngine(GameMode.DRONE_COMBAT, CustomMatchRules.defaultsFor(GameMode.DRONE_COMBAT))
        drones.startFromLobby(skipCountdown = true)
        repeat(6) { drones.step(0.25f) } // finish spawn timer
        val before = drones.enemies.map { it.bearingDeg to it.elevationDeg }
        repeat(8) { drones.step(0.25f) }
        val after = drones.enemies.map { it.bearingDeg to it.elevationDeg }
        assertTrue("Flying drones must move along patterns", before != after)
    }

    @Test
    fun customMatchEnforcesWeaponRestrictionsCustomHpAndBotParity() {
        val rules = CustomMatchRules(
            baseMode = GameMode.FREE_FOR_ALL,
            mapId = "map_tactical_range",
            startingHealth = 200,
            weaponRestriction = WeaponRestriction.PISTOLS_ONLY,
            respawnEnabled = false,
            botDifficulty = BotDifficulty.HARD,
            botCount = 2,
            environmentEffect = EnvironmentEffect.NIGHT_OPS,
        )
        val custom = GameModeMatchEngine(GameMode.CUSTOM_LAN, rules)
        custom.startFromLobby(skipCountdown = true)
        assertEquals(200, custom.playerMaxHp)
        assertEquals(200, custom.playerHp)

        // All AI bots obey PISTOLS_ONLY restriction just like human players!
        custom.enemies.forEach { bot ->
            val w = WeaponCatalog.weaponById(bot.weaponId)
            assertEquals("Bot weapon must obey PISTOLS_ONLY", WeaponCategory.PISTOL, w.category)
        }

        // Player shot with disallowed AR MUST be rejected
        val ar = WeaponCatalog.weaponById("arx_vector")
        val target = custom.enemies.first()
        custom.applyPlayerShot(target.id, ar, isHeadshot = true)
        assertEquals(target.maxHp, custom.enemies.first().hp)

        // Player shot with allowed Pistol MUST deal damage
        val pistol = WeaponCatalog.weaponById("pis_deagle")
        custom.applyPlayerShot(target.id, pistol, isHeadshot = false)
        assertTrue(custom.enemies.first().hp < target.maxHp)

        // Respawn OFF means death ends the match immediately
        custom.applyDamageToPlayer(999)
        assertFalse(custom.playerAlive)
        assertEquals(MatchLifecyclePhase.FINISHED, custom.phase)
    }
}
