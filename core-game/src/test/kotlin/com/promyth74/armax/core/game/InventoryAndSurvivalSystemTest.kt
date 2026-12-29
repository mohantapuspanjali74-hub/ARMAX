package com.promyth74.armax.core.game

import com.promyth74.armax.core.common.GameMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InventoryAndSurvivalSystemTest {

    @Test
    fun layeredDamageAbsorbsShieldThenArmorThenHealth() {
        val sm = SurvivalStateMachine(squadAliveOnKnock = false)
        // 40 dmg vs 25 shield, 50 armor, 100 hp:
        // shield absorbs 25 -> 15 remains -> armor absorbs 15/2 = 7 -> hp takes 8
        val after = sm.applyDamage(
            PlayerVitalState(health = 100, armor = 50, shield = 25, maxShield = 50),
            rawDamage = 40,
        )
        assertEquals(0, after.shield)
        assertEquals(43, after.armor)
        assertEquals(92, after.health)
        assertEquals(LifeState.ALIVE, after.lifeState)
    }

    @Test
    fun allSixMedicalItemsChannelAndConsumeOnlyOnCompletion() {
        val inv = PlayerInventoryController()
        var vitals = PlayerVitalState(health = 30, maxHealth = 100, armor = 20, maxArmor = 100, shield = 0, maxShield = 50, boost = 0)

        // 1) Bandage: +15 HP, cap 75, 3.0s
        assertTrue(inv.startMedicalChannel(HealItem.BANDAGE, vitals) is InventoryResult.Ok)
        val beforeCount = inv.countOf(HealItem.BANDAGE)
        val (midVitals, midDone) = inv.tickChannel(1.5f, vitals)
        assertFalse(midDone)
        assertEquals(beforeCount, inv.countOf(HealItem.BANDAGE)) // Not consumed mid-channel
        val (afterBnd, bndDone) = inv.tickChannel(1.6f, midVitals)
        assertTrue(bndDone)
        assertEquals(45, afterBnd.health)
        assertEquals(beforeCount - 1, inv.countOf(HealItem.BANDAGE))
        vitals = afterBnd

        // 2) First-Aid Kit: restores up to 75 HP cap
        assertTrue(inv.startMedicalChannel(HealItem.FIRST_AID, vitals) is InventoryResult.Ok)
        val (afterFa, faDone) = inv.tickChannel(5.0f, vitals)
        assertTrue(faDone)
        assertEquals(75, afterFa.health)
        vitals = afterFa

        // 3) Medical Kit: restores up to 100 HP cap
        assertTrue(inv.startMedicalChannel(HealItem.MEDKIT, vitals) is InventoryResult.Ok)
        val (afterMed, medDone) = inv.tickChannel(6.5f, vitals)
        assertTrue(medDone)
        assertEquals(100, afterMed.health)
        vitals = afterMed

        // 4) Energy Drink: +40 boost
        assertTrue(inv.startMedicalChannel(HealItem.ENERGY_DRINK, vitals) is InventoryResult.Ok)
        val (afterEn, enDone) = inv.tickChannel(4.0f, vitals)
        assertTrue(enDone)
        assertEquals(40, afterEn.boost)
        vitals = afterEn

        // 5) Shield Cell: +35 shield
        assertTrue(inv.startMedicalChannel(HealItem.SHIELD_CELL, vitals) is InventoryResult.Ok)
        val (afterShd, shdDone) = inv.tickChannel(3.0f, vitals)
        assertTrue(shdDone)
        assertEquals(35, afterShd.shield)
        vitals = afterShd

        // 6) Armor Repair Kit: +50 armor
        assertTrue(inv.startMedicalChannel(HealItem.ARMOR_REPAIR_KIT, vitals) is InventoryResult.Ok)
        val (afterArm, armDone) = inv.tickChannel(4.0f, vitals)
        assertTrue(armDone)
        assertEquals(70, afterArm.armor)
        assertEquals(6, inv.medsUsedCount)
    }

    @Test
    fun damageInterruptsMedicalChannelWithoutConsumingItem() {
        val engine = GameModeMatchEngine(GameMode.FREE_FOR_ALL, CustomMatchRules.defaultsFor(GameMode.FREE_FOR_ALL))
        engine.startFromLobby(skipCountdown = true)
        engine.applyDamageToPlayer(80)
        val medBefore = engine.playerMedkits
        assertTrue(engine.startMedical(HealItem.MEDKIT) is InventoryResult.Ok)
        assertNotNull(engine.inventory.activeChannel)

        engine.step(0.2f)
        engine.applyDamageToPlayer(10)
        assertNull(engine.inventory.activeChannel)
        assertEquals(medBefore, engine.playerMedkits)
    }

    @Test
    fun inventoryCapacityOverflowDropDiscardAndWeaponSwapWork() {
        val inv = PlayerInventoryController(primaryWeaponId = "ar_01", secondaryWeaponId = "pis_tactical")
        assertEquals(50, inv.maxCapacity)
        // Heavy item exceeding remaining free weight must fail
        val tooHeavy = InventoryItem("heavy_med", "Mega Crate", InventoryCategory.MEDICAL, ItemRarity.EPIC, quantity = 5, weightPerUnit = 10, maxStack = 10)
        assertTrue(inv.tryPickup(tooHeavy) is InventoryResult.Failed)

        // Upgrade to LV2 -> 75, then LV3 -> 105
        assertTrue(inv.tryPickup(InventoryItem("p2", "Pack Lv2", InventoryCategory.BACKPACK, ItemRarity.RARE, backpackTier = BackpackTier.LV2)) is InventoryResult.Ok)
        assertEquals(75, inv.maxCapacity)
        assertTrue(inv.tryPickup(InventoryItem("p3", "Pack Lv3", InventoryCategory.BACKPACK, ItemRarity.EPIC, backpackTier = BackpackTier.LV3)) is InventoryResult.Ok)
        assertEquals(105, inv.maxCapacity)

        // Drop creates a DROP_CRATE and reduces qty
        val beforeBandages = inv.countOf(HealItem.BANDAGE)
        val dropped = inv.dropItem("med_bandage", 1)
        assertNotNull(dropped)
        assertEquals(CrateKind.DROP_CRATE, dropped!!.kind)
        assertEquals(beforeBandages - 1, inv.countOf(HealItem.BANDAGE))

        // Discard permanently removes qty
        assertTrue(inv.discardItem("med_bandage", 1))
        assertEquals(beforeBandages - 2, inv.countOf(HealItem.BANDAGE))

        // Swap primary / secondary weapons
        inv.swapWeapons()
        assertEquals("pis_tactical", inv.primaryWeaponId)
        assertEquals("ar_01", inv.secondaryWeaponId)
    }

    @Test
    fun deathCrateSpawnsOnEnemyKillAndCannotBeDoubleLooted() {
        val engine = GameModeMatchEngine(GameMode.ZOMBIE_SURVIVAL, CustomMatchRules.defaultsFor(GameMode.ZOMBIE_SURVIVAL).copy(scoreLimit = 3))
        engine.startFromLobby(skipCountdown = true)
        val initialCrates = engine.worldCrates.size
        val target = engine.enemies.first()
        val rail = WeaponCatalog.weaponById("sp_rail")
        repeat(4) { engine.applyPlayerShot(target.id, rail, isHeadshot = true) }

        val deathCrate = engine.worldCrates.firstOrNull { it.kind == CrateKind.DEATH_CRATE }
        assertNotNull("Eliminating enemy must spawn a DEATH_CRATE", deathCrate)
        assertTrue(engine.worldCrates.size > initialCrates)

        val crateItem = deathCrate!!.items.first()
        assertTrue(engine.lootCrateItem(deathCrate.crateId, crateItem.id) is InventoryResult.Ok)
        assertTrue("Second loot of same item must fail", engine.lootCrateItem(deathCrate.crateId, crateItem.id) is InventoryResult.Failed)
    }

    @Test
    fun dbnoReviveInterruptedReviveRecallStationAndBeaconWorkPerModeRules() {
        // BR Squad enables DBNO, teammate revive, recall stations, and recall beacon
        val squadRules = ModeSurvivalRules.forMode(GameMode.BATTLE_ROYALE, BrTeamFormat.SQUAD)
        assertTrue(squadRules.enableDbno && squadRules.enableTeammateRevive && squadRules.enableRecallStations && squadRules.enableRecallBeacon)

        val soloRules = ModeSurvivalRules.forMode(GameMode.BATTLE_ROYALE, BrTeamFormat.SOLO)
        assertFalse(soloRules.enableDbno)
        assertTrue(soloRules.enableRecallBeacon)

        val engine = GameModeMatchEngine(
            GameMode.BATTLE_ROYALE,
            CustomMatchRules.defaultsFor(GameMode.BATTLE_ROYALE).copy(brFormat = BrTeamFormat.SQUAD, botCount = 3),
        )
        engine.startFromLobby(skipCountdown = true)
        repeat(20) { engine.step(0.25f) } // finish drop phase

        // Knock player into DBNO
        engine.applyDamageToPlayer(300)
        assertEquals(LifeState.DBNO, engine.playerLifeState)
        assertTrue(engine.playerDowned)

        // Start revive, interrupt with damage
        assertTrue(engine.startReviveTeammate("player"))
        assertNotNull(engine.activeRevive)
        engine.applyDamageToPlayer(10)
        assertNull("Damage must interrupt active revive", engine.activeRevive)

        // Complete revive
        assertTrue(engine.startReviveTeammate("player"))
        repeat(25) { engine.step(0.25f) } // 6.25s > 5.0s hold
        assertEquals(LifeState.ALIVE, engine.playerLifeState)
        assertEquals(25, engine.playerHp)
        assertEquals(1, engine.revivesCompleted)

        // Recall station works and decrements charges
        val stId = engine.recallStations.first().stationId
        val beforeCharges = engine.recallStations.first().chargesRemaining
        assertTrue(engine.triggerRecallStation(stId) is InventoryResult.Ok)
        assertEquals(beforeCharges - 1, engine.recallStations.first().chargesRemaining)
        assertTrue("Station on cooldown cannot be reused immediately", engine.triggerRecallStation(stId) is InventoryResult.Failed)

        // Recall beacon self-redeploys after elimination
        assertTrue(engine.inventory.tryPickup(InventoryItem("bcn", "Recall Beacon", InventoryCategory.RECALL_BEACON, ItemRarity.LEGENDARY, 1, 0, 2)) is InventoryResult.Ok)
        engine.applyDamageToPlayer(500) // DBNO
        engine.applyDamageToPlayer(500) // Eliminated -> SPECTATING
        assertEquals(LifeState.ELIMINATED, engine.playerLifeState)
        assertTrue(engine.useRecallBeacon() is InventoryResult.Ok)
        assertEquals(LifeState.ALIVE, engine.playerLifeState)
        assertEquals(MatchLifecyclePhase.ACTIVE, engine.phase)
    }

    @Test
    fun matchRestartResetsInventoryCratesVitalsAndCounters() {
        val engine = GameModeMatchEngine(GameMode.BATTLE_ROYALE, CustomMatchRules.defaultsFor(GameMode.BATTLE_ROYALE).copy(brFormat = BrTeamFormat.SQUAD))
        engine.startFromLobby(skipCountdown = true)
        engine.discardInventoryItem("med_bandage", 2)
        engine.applyDamageToPlayer(60)
        engine.inventory.recordCrateLooted()

        engine.startFromLobby(skipCountdown = true)
        assertEquals(3, engine.playerBandages)
        assertEquals(engine.playerMaxHp, engine.playerHp)
        assertEquals(25, engine.playerShield)
        assertEquals(0, engine.playerBoost)
        assertEquals(0, engine.totalCratesLooted)
        assertEquals(0, engine.totalMedsUsed)
        assertEquals(0, engine.revivesCompleted)
        assertEquals(0, engine.recallsUsed)
        assertEquals(LifeState.ALIVE, engine.playerLifeState)
    }
}
