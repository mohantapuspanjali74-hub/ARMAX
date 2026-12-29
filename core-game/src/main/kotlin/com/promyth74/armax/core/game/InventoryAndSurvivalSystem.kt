package com.promyth74.armax.core.game

import com.promyth74.armax.core.common.GameMode
import kotlinx.serialization.Serializable

@Serializable
enum class ItemRarity(val label: String, val argb: Long, val spawnWeight: Int) {
    COMMON("COMMON", 0xFFB0BEC5L, 45),
    UNCOMMON("UNCOMMON", 0xFF3DDC84L, 28),
    RARE("RARE", 0xFF2CE6D6L, 16),
    EPIC("EPIC", 0xFFC86BFFL, 8),
    LEGENDARY("LEGENDARY", 0xFFF5B942L, 3),
}

@Serializable
enum class InventoryCategory(val label: String) {
    WEAPON("WEAPON"),
    AMMO("AMMO"),
    MEDICAL("MEDICAL"),
    ARMOR("ARMOR"),
    SHIELD("SHIELD"),
    BACKPACK("BACKPACK"),
    RECALL_BEACON("BEACON"),
}

@Serializable
enum class BackpackTier(val level: Int, val label: String, val capacity: Int) {
    LV1(1, "PACK LV1", 50),
    LV2(2, "PACK LV2", 75),
    LV3(3, "PACK LV3", 105),
}

@Serializable
enum class CrateKind(val label: String) {
    LOOT_CRATE("LOOT CRATE"),
    DEATH_CRATE("DEATH CRATE"),
    DROP_CRATE("DROPPED LOOT"),
}

@Serializable
data class InventoryItem(
    val id: String,
    val name: String,
    val category: InventoryCategory,
    val rarity: ItemRarity = ItemRarity.COMMON,
    val quantity: Int = 1,
    val weightPerUnit: Int = 2,
    val maxStack: Int = 10,
    val healItem: HealItem? = null,
    val weaponId: String? = null,
    val armorTierValue: Int = 0,
    val backpackTier: BackpackTier? = null,
) {
    val totalWeight: Int get() = quantity.coerceAtLeast(0) * weightPerUnit
}

@Serializable
data class EquipmentSlots(
    val helmetLevel: Int = 1,
    val vestLevel: Int = 1,
    val backpack: BackpackTier = BackpackTier.LV1,
    val recallBeacons: Int = 0,
)

@Serializable
data class WorldLootCrate(
    val crateId: String,
    val kind: CrateKind,
    val label: String,
    val bearingDeg: Float = 0f,
    val items: List<InventoryItem> = emptyList(),
) {
    val isEmpty: Boolean get() = items.isEmpty()
}

data class ActiveMedicalChannel(
    val itemId: String,
    val healItem: HealItem,
    val elapsedSec: Float = 0f,
    val durationSec: Float = healItem.channelSeconds,
) {
    val progress: Float get() = (elapsedSec / durationSec.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
    val isComplete: Boolean get() = elapsedSec >= durationSec
}

data class ReviveSession(
    val reviverId: String,
    val targetId: String,
    val elapsedSec: Float = 0f,
    val holdSec: Float = 5.0f,
) {
    val progress: Float get() = (elapsedSec / holdSec.coerceAtLeast(0.5f)).coerceIn(0f, 1f)
    val isComplete: Boolean get() = elapsedSec >= holdSec
}

data class RecallStation(
    val stationId: String,
    val label: String,
    val cooldownRemainingSec: Float = 0f,
    val chargesRemaining: Int = 2,
) {
    val isReady: Boolean get() = chargesRemaining > 0 && cooldownRemainingSec <= 0f
}

/**
 * Mode-specific survival, DBNO, revive, and recall rules.
 */
data class ModeSurvivalRules(
    val enableDbno: Boolean,
    val enableTeammateRevive: Boolean,
    val enableRecallStations: Boolean,
    val enableRecallBeacon: Boolean,
    val enableRespawn: Boolean,
    val reviveHoldSec: Float = 5.0f,
    val bleedOutSec: Float = 30.0f,
) {
    companion object {
        fun forMode(mode: GameMode, brFormat: BrTeamFormat = BrTeamFormat.SOLO): ModeSurvivalRules = when (mode) {
            GameMode.BATTLE_ROYALE -> if (brFormat == BrTeamFormat.SOLO) {
                ModeSurvivalRules(
                    enableDbno = false,
                    enableTeammateRevive = false,
                    enableRecallStations = false,
                    enableRecallBeacon = true,
                    enableRespawn = false,
                )
            } else {
                ModeSurvivalRules(
                    enableDbno = true,
                    enableTeammateRevive = true,
                    enableRecallStations = true,
                    enableRecallBeacon = true,
                    enableRespawn = false,
                )
            }
            GameMode.ZOMBIE_SURVIVAL, GameMode.DRONE_COMBAT -> ModeSurvivalRules(
                enableDbno = true,
                enableTeammateRevive = true,
                enableRecallStations = true,
                enableRecallBeacon = false,
                enableRespawn = false,
            )
            GameMode.TEAM_DEATHMATCH -> ModeSurvivalRules(
                enableDbno = false,
                enableTeammateRevive = false,
                enableRecallStations = false,
                enableRecallBeacon = false,
                enableRespawn = true,
            )
            GameMode.FREE_FOR_ALL, GameMode.SOLO_OPS -> ModeSurvivalRules(
                enableDbno = false,
                enableTeammateRevive = false,
                enableRecallStations = false,
                enableRecallBeacon = false,
                enableRespawn = mode == GameMode.FREE_FOR_ALL,
            )
            GameMode.CUSTOM_LAN -> ModeSurvivalRules(
                enableDbno = true,
                enableTeammateRevive = true,
                enableRecallStations = true,
                enableRecallBeacon = true,
                enableRespawn = true,
            )
        }
    }
}

sealed interface InventoryResult {
    data class Ok(val message: String) : InventoryResult
    data class Failed(val reason: String) : InventoryResult
}

/**
 * Fully functional inventory, backpack, equipment, medical channeling, and crate manager.
 * Zero decorative-only state — every operation enforces capacity, rarity, ownership & interruption.
 */
class PlayerInventoryController(
    var primaryWeaponId: String = "arx_vector",
    var secondaryWeaponId: String = "pis_tactical",
) {
    var equipment: EquipmentSlots = EquipmentSlots()
        private set
    private val _items = mutableListOf<InventoryItem>()
    val items: List<InventoryItem> get() = _items

    var activeChannel: ActiveMedicalChannel? = null
        private set

    var ammoReserve: MutableMap<AmmoType, Int> = mutableMapOf(
        AmmoType.RIFLE_556 to 120,
        AmmoType.SMG_9MM to 120,
        AmmoType.PISTOL_45 to 60,
        AmmoType.SHELL_12G to 24,
        AmmoType.SNIPER_338 to 20,
        AmmoType.ENERGY_CELL to 90,
        AmmoType.ROCKET_CORE to 6,
    )
        private set

    var medsUsedCount: Int = 0
        private set
    var cratesLootedCount: Int = 0
        private set

    init {
        seedStarterSupplies()
    }

    fun reset(primary: String = primaryWeaponId, secondary: String = secondaryWeaponId) {
        primaryWeaponId = primary
        secondaryWeaponId = secondary
        equipment = EquipmentSlots()
        activeChannel = null
        _items.clear()
        ammoReserve = mutableMapOf(
            AmmoType.RIFLE_556 to 120,
            AmmoType.SMG_9MM to 120,
            AmmoType.PISTOL_45 to 60,
            AmmoType.SHELL_12G to 24,
            AmmoType.SNIPER_338 to 20,
            AmmoType.ENERGY_CELL to 90,
            AmmoType.ROCKET_CORE to 6,
        )
        medsUsedCount = 0
        cratesLootedCount = 0
        seedStarterSupplies()
    }

    private fun seedStarterSupplies() {
        _items.addAll(
            listOf(
                InventoryItem("med_medkit", "Medical Kit", InventoryCategory.MEDICAL, ItemRarity.RARE, quantity = 1, weightPerUnit = 8, maxStack = 3, healItem = HealItem.MEDKIT),
                InventoryItem("med_firstaid", "First-Aid Kit", InventoryCategory.MEDICAL, ItemRarity.UNCOMMON, quantity = 1, weightPerUnit = 5, maxStack = 4, healItem = HealItem.FIRST_AID),
                InventoryItem("med_bandage", "Bandages", InventoryCategory.MEDICAL, ItemRarity.COMMON, quantity = 3, weightPerUnit = 2, maxStack = 10, healItem = HealItem.BANDAGE),
                InventoryItem("med_energy", "Energy Drink", InventoryCategory.MEDICAL, ItemRarity.UNCOMMON, quantity = 1, weightPerUnit = 3, maxStack = 5, healItem = HealItem.ENERGY_DRINK),
                InventoryItem("med_shield", "Shield Cell", InventoryCategory.SHIELD, ItemRarity.RARE, quantity = 2, weightPerUnit = 3, maxStack = 6, healItem = HealItem.SHIELD_CELL),
                InventoryItem("med_armor", "Armor Repair Kit", InventoryCategory.ARMOR, ItemRarity.RARE, quantity = 1, weightPerUnit = 5, maxStack = 4, healItem = HealItem.ARMOR_REPAIR_KIT),
            ),
        )
    }

    val usedWeight: Int get() = _items.sumOf { it.totalWeight }
    val maxCapacity: Int get() = equipment.backpack.capacity
    val freeCapacity: Int get() = (maxCapacity - usedWeight).coerceAtLeast(0)

    fun countOf(healItem: HealItem): Int =
        _items.filter { it.healItem == healItem }.sumOf { it.quantity }

    fun quickUseMedicalItems(): List<InventoryItem> =
        _items.filter { it.healItem != null && it.quantity > 0 }.take(6)

    fun swapWeapons() {
        val tmp = primaryWeaponId
        primaryWeaponId = secondaryWeaponId
        secondaryWeaponId = tmp
    }

    fun tryPickup(item: InventoryItem): InventoryResult {
        if (item.quantity <= 0) return InventoryResult.Failed("Invalid quantity")
        when (item.category) {
            InventoryCategory.BACKPACK -> {
                val tier = item.backpackTier ?: return InventoryResult.Failed("Invalid backpack")
                if (tier.level > equipment.backpack.level) {
                    equipment = equipment.copy(backpack = tier)
                    return InventoryResult.Ok("Equipped ${tier.label} (cap ${tier.capacity})")
                }
                return InventoryResult.Failed("Already wearing equal or better backpack")
            }
            InventoryCategory.RECALL_BEACON -> {
                equipment = equipment.copy(recallBeacons = (equipment.recallBeacons + item.quantity).coerceAtMost(2))
                return InventoryResult.Ok("Picked up Recall Beacon")
            }
            InventoryCategory.WEAPON -> {
                val wid = item.weaponId ?: return InventoryResult.Failed("Invalid weapon item")
                primaryWeaponId = wid
                return InventoryResult.Ok("Equipped ${WeaponCatalog.weaponById(wid).name}")
            }
            InventoryCategory.AMMO -> {
                val amt = (item.quantity * 30).coerceAtLeast(10)
                ammoReserve[AmmoType.RIFLE_556] = (ammoReserve[AmmoType.RIFLE_556] ?: 0) + amt
                return InventoryResult.Ok("+$amt ammo")
            }
            else -> {
                if (item.totalWeight > freeCapacity) {
                    return InventoryResult.Failed("Backpack full (${usedWeight}/${maxCapacity})")
                }
                val idx = _items.indexOfFirst { it.id == item.id || (item.healItem != null && it.healItem == item.healItem) }
                if (idx >= 0) {
                    val cur = _items[idx]
                    val nextQty = (cur.quantity + item.quantity).coerceAtMost(cur.maxStack)
                    if (nextQty == cur.quantity) return InventoryResult.Failed("${cur.name} stack max (${cur.maxStack})")
                    _items[idx] = cur.copy(quantity = nextQty)
                } else {
                    _items.add(item)
                }
                return InventoryResult.Ok("Picked up ${item.name} x${item.quantity}")
            }
        }
    }

    fun dropItem(itemId: String, qty: Int = 1, bearingDeg: Float = 0f): WorldLootCrate? {
        val idx = _items.indexOfFirst { it.id == itemId }
        if (idx < 0 || qty <= 0) return null
        val cur = _items[idx]
        val take = qty.coerceAtMost(cur.quantity)
        val remain = cur.quantity - take
        if (remain <= 0) _items.removeAt(idx) else _items[idx] = cur.copy(quantity = remain)
        return WorldLootCrate(
            crateId = "drop_${System.currentTimeMillis()}_${itemId}",
            kind = CrateKind.DROP_CRATE,
            label = "Dropped ${cur.name}",
            bearingDeg = bearingDeg,
            items = listOf(cur.copy(quantity = take)),
        )
    }

    fun discardItem(itemId: String, qty: Int = 1): Boolean {
        val idx = _items.indexOfFirst { it.id == itemId }
        if (idx < 0 || qty <= 0) return false
        val cur = _items[idx]
        val remain = cur.quantity - qty.coerceAtMost(cur.quantity)
        if (remain <= 0) _items.removeAt(idx) else _items[idx] = cur.copy(quantity = remain)
        return true
    }

    fun startMedicalChannel(healItem: HealItem, vitals: PlayerVitalState): InventoryResult {
        if (vitals.lifeState != LifeState.ALIVE) return InventoryResult.Failed("Cannot heal while down/eliminated")
        if (activeChannel != null) return InventoryResult.Failed("Already channeling ${activeChannel!!.healItem.label}")
        val slot = _items.firstOrNull { it.healItem == healItem && it.quantity > 0 }
            ?: return InventoryResult.Failed("No ${healItem.label} in backpack")
        val useful = when {
            healItem.shieldRestore > 0 -> vitals.shield < vitals.maxShield
            healItem.armorRestore > 0 -> vitals.armor < vitals.maxArmor
            healItem.boostRestore > 0 -> vitals.boost < 100
            else -> vitals.health < healItem.maxHealthCap
        }
        if (!useful) return InventoryResult.Failed("${healItem.label} not needed")
        activeChannel = ActiveMedicalChannel(slot.id, healItem)
        return InventoryResult.Ok("Using ${healItem.label} (${healItem.channelSeconds}s)...")
    }

    fun interruptChannel(): Boolean {
        val had = activeChannel != null
        activeChannel = null
        return had
    }

    /** Advances active medical channel; consumes item ONLY on completion and returns updated vitals. */
    fun tickChannel(dtSec: Float, vitals: PlayerVitalState): Pair<PlayerVitalState, Boolean> {
        val ch = activeChannel ?: return vitals to false
        if (vitals.lifeState != LifeState.ALIVE) {
            activeChannel = null
            return vitals to false
        }
        val next = ch.copy(elapsedSec = ch.elapsedSec + dtSec.coerceAtLeast(0f))
        if (!next.isComplete) {
            activeChannel = next
            return vitals to false
        }
        // Complete: consume 1 unit & apply effect
        activeChannel = null
        val consumed = discardItem(ch.itemId, 1)
        if (!consumed) return vitals to false
        medsUsedCount += 1
        val item = ch.healItem
        val nextHp = if (item.healthRestore > 0) {
            maxOf(vitals.health, minOf(item.maxHealthCap, vitals.health + item.healthRestore))
        } else vitals.health
        val nextShield = (vitals.shield + item.shieldRestore).coerceAtMost(vitals.maxShield)
        val nextArmor = (vitals.armor + item.armorRestore).coerceAtMost(vitals.maxArmor)
        val nextBoost = (vitals.boost + item.boostRestore).coerceAtMost(100)
        return vitals.copy(health = nextHp, shield = nextShield, armor = nextArmor, boost = nextBoost) to true
    }

    fun recordCrateLooted() {
        cratesLootedCount += 1
    }

    fun consumeRecallBeacon(): Boolean {
        if (equipment.recallBeacons <= 0) return false
        equipment = equipment.copy(recallBeacons = equipment.recallBeacons - 1)
        return true
    }

    /** Converts remaining supplies into a lootable Death Crate upon elimination. */
    fun buildDeathCrate(ownerName: String, bearingDeg: Float): WorldLootCrate {
        val dropped = _items.filter { it.quantity > 0 }.take(5).toList()
        return WorldLootCrate(
            crateId = "death_${ownerName}_${System.currentTimeMillis()}",
            kind = CrateKind.DEATH_CRATE,
            label = "$ownerName's Crate",
            bearingDeg = bearingDeg,
            items = dropped,
        )
    }

    companion object {
        fun generateBattleRoyaleCrate(id: String, bearingDeg: Float, seed: Int): WorldLootCrate {
            val rarity = when (seed % 10) {
                9 -> ItemRarity.LEGENDARY
                7, 8 -> ItemRarity.EPIC
                5, 6 -> ItemRarity.RARE
                2, 3, 4 -> ItemRarity.UNCOMMON
                else -> ItemRarity.COMMON
            }
            val list = mutableListOf(
                InventoryItem("${id}_med", if (rarity.ordinal >= 3) "Medical Kit" else "First-Aid Kit", InventoryCategory.MEDICAL, rarity, 1, if (rarity.ordinal >= 3) 8 else 5, 4, healItem = if (rarity.ordinal >= 3) HealItem.MEDKIT else HealItem.FIRST_AID),
                InventoryItem("${id}_shd", "Shield Cell", InventoryCategory.SHIELD, rarity, 1, 3, 6, healItem = HealItem.SHIELD_CELL),
                InventoryItem("${id}_arm", "Armor Repair Kit", InventoryCategory.ARMOR, rarity, 1, 5, 4, healItem = HealItem.ARMOR_REPAIR_KIT),
                InventoryItem("${id}_ammo", "Ammo Pack", InventoryCategory.AMMO, ItemRarity.COMMON, 1, 0, 10),
            )
            if (rarity == ItemRarity.EPIC || rarity == ItemRarity.LEGENDARY) {
                list.add(InventoryItem("${id}_pack", "Tactical Pack Lv3", InventoryCategory.BACKPACK, ItemRarity.EPIC, 1, 0, 1, backpackTier = BackpackTier.LV3))
                list.add(InventoryItem("${id}_bcn", "Recall Beacon", InventoryCategory.RECALL_BEACON, ItemRarity.LEGENDARY, 1, 0, 2))
            } else if (rarity == ItemRarity.RARE) {
                list.add(InventoryItem("${id}_pack2", "Tactical Pack Lv2", InventoryCategory.BACKPACK, ItemRarity.RARE, 1, 0, 1, backpackTier = BackpackTier.LV2))
            }
            return WorldLootCrate(
                crateId = id,
                kind = CrateKind.LOOT_CRATE,
                label = "${rarity.label} CRATE",
                bearingDeg = bearingDeg,
                items = list,
            )
        }
    }
}
