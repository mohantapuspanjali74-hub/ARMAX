package com.promyth74.armax.core.common

import kotlinx.serialization.Serializable

/**
 * Pure-Kotlin ARMAX Economy, Currencies, Passes, Mastery, Achievements, Crates,
 * Offline Store & Leaderboard models (Prompt 14).
 *
 * 100% offline, zero real-money billing, zero cloud servers.
 */
@Serializable
enum class CurrencyType(val label: String, val shortCode: String, val colorHex: Long, val description: String) {
    AR_COINS(
        "AR Coins",
        "ARC",
        0xFFF5B942L,
        "Common currency earned in matches, missions, achievements & daily logins.",
    ),
    DIAMONDS(
        "Diamonds",
        "DMD",
        0xFF2CE6D6L,
        "Premium-style progression currency earned via achievements, challenges & milestones — zero real money.",
    ),
    BLASTER_TOKENS(
        "Blaster Tokens",
        "BTK",
        0xFFFF5A36L,
        "Used for blaster customization, attachments, special weapon unlocks & mastery cosmetics.",
    ),
}

@Serializable
data class CurrencyBundle(
    val arCoins: Int = 0,
    val diamonds: Int = 0,
    val blasterTokens: Int = 0,
    val xp: Long = 0L,
    val passPoints: Int = 0,
    val crateType: RewardCrateType? = null,
    val crateCount: Int = 0,
) {
    fun isNonNegative(): Boolean =
        arCoins >= 0 && diamonds >= 0 && blasterTokens >= 0 && xp >= 0L && passPoints >= 0 && crateCount >= 0
}

@Serializable
enum class RewardCrateType(
    val id: String,
    val label: String,
    val rarityLabel: String,
    val colorHex: Long,
    val costArCoins: Int,
    val costDiamonds: Int,
    val costBlasterTokens: Int,
    val description: String,
) {
    SUPPLY_CRATE(
        "crate_supply",
        "AR Supply Crate",
        "RARE",
        0xFF2CE6D6L,
        240,
        0,
        0,
        "Guaranteed AR Coins + chance for Diamonds, Blaster Tokens or a weapon skin.",
    ),
    BLASTER_CORE_CRATE(
        "crate_blaster_core",
        "Blaster Core Crate",
        "EPIC",
        0xFFFF5A36L,
        0,
        0,
        35,
        "High Blaster Token value, attachment unlocks, scope cosmetics & bonus AR Coins.",
    ),
    DIAMOND_VAULT(
        "crate_diamond_vault",
        "Diamond Vault",
        "EPIC",
        0xFFB36BFFL,
        0,
        65,
        0,
        "Rare operator cosmetics, custom UI themes, crosshairs & bonus currency jackpots.",
    ),
    APEX_MYTHIC_CRATE(
        "crate_apex_mythic",
        "Apex Mythic Crate",
        "LEGENDARY",
        0xFFFFD166L,
        0,
        120,
        60,
        "Top-tier reward crate with guaranteed high currency yield and rare mythic unlocks.",
    ),
}

@Serializable
data class CrateDropOutcome(
    val crateType: RewardCrateType,
    val title: String,
    val rarityLabel: String,
    val colorHex: Long,
    val arCoins: Int = 0,
    val diamonds: Int = 0,
    val blasterTokens: Int = 0,
    val unlockedItemId: String? = null,
    val unlockedItemLabel: String? = null,
)

@Serializable
enum class StoreCategory(val label: String) {
    ALL("ALL"),
    WEAPON_SKIN("SKINS"),
    CHARACTER("OPERATOR"),
    ATTACHMENT("ATTACHMENTS"),
    SCOPE("SCOPES"),
    UI_THEME("THEMES"),
    CROSSHAIR("CROSSHAIRS"),
    CUSTOMIZATION("CRATES & PACKS"),
}

@Serializable
data class StoreCatalogItem(
    val id: String,
    val category: StoreCategory,
    val label: String,
    val subtitle: String,
    val rarityLabel: String,
    val rarityHex: Long,
    val arCoinsCost: Int = 0,
    val diamondsCost: Int = 0,
    val blasterTokensCost: Int = 0,
    val grantsCrate: RewardCrateType? = null,
    val isConsumable: Boolean = false,
)

@Serializable
data class DailyLoginDay(
    val day: Int,
    val title: String,
    val reward: CurrencyBundle,
)

@Serializable
data class AchievementDef(
    val id: String,
    val title: String,
    val description: String,
    val category: String, // COMBAT, SURVIVAL, PROGRESSION, MASTERY
    val target: Int,
    val reward: CurrencyBundle,
)

@Serializable
data class PassTierDef(
    val tier: Int,
    val requiredPoints: Long,
    val title: String,
    val subtitle: String,
    val reward: CurrencyBundle,
    val exclusiveUnlockId: String? = null,
)

@Serializable
data class MissionEntryDef(
    val id: String,
    val title: String,
    val description: String,
    val bucket: String, // DAILY, WEEKLY, MILESTONE
    val target: Int,
    val metric: String, // MATCHES, KILLS, WINS, MEDS, REVIVES, CRATES, LEVEL, MASTERY_LV, BEST_WAVE
    val reward: CurrencyBundle,
)

@Serializable
data class WeaponMasteryTier(
    val level: Int,
    val requiredXp: Long,
    val title: String,
    val reward: CurrencyBundle,
)

@Serializable
data class LeaderboardEntry(
    val rank: Int,
    val callsign: String,
    val level: Int,
    val totalXp: Long,
    val kills: Int,
    val wins: Int,
    val rating: Int,
    val isLocalPlayer: Boolean = false,
)

object EconomyCatalog {
    val storeItems: List<StoreCatalogItem> = listOf(
        // Weapon Skins
        StoreCatalogItem("skin_neon_ar01", StoreCategory.WEAPON_SKIN, "AR-01 Neon Cyber", "Emissive cyan/magenta shader", "EPIC", 0xFFB36BFFL, arCoinsCost = 420, blasterTokensCost = 15),
        StoreCatalogItem("skin_golden_awm", StoreCategory.WEAPON_SKIN, "AWM Golden Apex", "Brushed gold tactical finish", "LEGENDARY", 0xFFFFD166L, diamondsCost = 95, blasterTokensCost = 30),
        StoreCatalogItem("skin_lava_shotgun", StoreCategory.WEAPON_SKIN, "M870 Lava Forge", "Molten fissure pattern", "RARE", 0xFF2CE6D6L, arCoinsCost = 360),
        StoreCatalogItem("skin_holo_vector", StoreCategory.WEAPON_SKIN, "VEX-9 Holographic", "Prismatic cyber sheen", "EPIC", 0xFFB36BFFL, diamondsCost = 60, blasterTokensCost = 18),
        StoreCatalogItem("skin_arctic_mp5", StoreCategory.WEAPON_SKIN, "VX-5 Arctic Recon", "Snowline camo plating", "RARE", 0xFF2CE6D6L, arCoinsCost = 290),
        StoreCatalogItem("skin_plasma_rail", StoreCategory.WEAPON_SKIN, "RX-90 Plasma Core", "Overcharged ion veins", "LEGENDARY", 0xFFFFD166L, diamondsCost = 110, blasterTokensCost = 40),
        // Character Cosmetics
        StoreCatalogItem("op_aegis", StoreCategory.CHARACTER, "AEGIS Operator Suit", "Support visor armor preset", "RARE", 0xFF2CE6D6L, arCoinsCost = 450),
        StoreCatalogItem("op_solaris", StoreCategory.CHARACTER, "SOLARIS Operator Suit", "Amber striker exoskeleton", "EPIC", 0xFFB36BFFL, arCoinsCost = 650, diamondsCost = 25),
        StoreCatalogItem("op_valkyrie", StoreCategory.CHARACTER, "VALKYRIE Operator Suit", "Elite amethyst stealth rig", "EPIC", 0xFFB36BFFL, diamondsCost = 85),
        StoreCatalogItem("op_apex", StoreCategory.CHARACTER, "APEX GOLD Operator", "Champion mythic armor", "LEGENDARY", 0xFFFFD166L, arCoinsCost = 1400, diamondsCost = 120),
        // Blaster Attachments
        StoreCatalogItem("att_silencer_pro", StoreCategory.ATTACHMENT, "Carbon Suppressor Pro", "Workshop barrel cosmetic", "RARE", 0xFF2CE6D6L, blasterTokensCost = 20),
        StoreCatalogItem("att_tactical_grip_v2", StoreCategory.ATTACHMENT, "Apex Angled Grip", "Low-profile rail grip pack", "RARE", 0xFF2CE6D6L, blasterTokensCost = 18),
        StoreCatalogItem("att_plasma_emitter", StoreCategory.ATTACHMENT, "Ion Arc Muzzle", "Special blaster emitter tip", "EPIC", 0xFFB36BFFL, blasterTokensCost = 35),
        StoreCatalogItem("att_laser_crimson", StoreCategory.ATTACHMENT, "Crimson Tactical Laser", "High-contrast optic beam", "RARE", 0xFF2CE6D6L, arCoinsCost = 220, blasterTokensCost = 12),
        // Scope Cosmetics
        StoreCatalogItem("scope_skin_cyber_gold", StoreCategory.SCOPE, "Cyber Gold Housing", "Premium ADS tube finish", "EPIC", 0xFFB36BFFL, diamondsCost = 45, blasterTokensCost = 15),
        StoreCatalogItem("scope_reticle_nova", StoreCategory.SCOPE, "Nova Hex Reticle Pack", "Custom holographic optics", "RARE", 0xFF2CE6D6L, arCoinsCost = 260, blasterTokensCost = 10),
        StoreCatalogItem("scope_tint_thermal", StoreCategory.SCOPE, "Ion Visor Glass Tint", "High-contrast amber/cyan", "LEGENDARY", 0xFFFFD166L, diamondsCost = 70),
        // UI Themes
        StoreCatalogItem("theme_neon_cyber", StoreCategory.UI_THEME, "Neon Cyber UI Theme", "Holographic glass palette", "EPIC", 0xFFB36BFFL, diamondsCost = 55),
        StoreCatalogItem("theme_desert_strike", StoreCategory.UI_THEME, "Desert Strike UI Theme", "Warm tactical sand palette", "RARE", 0xFF2CE6D6L, arCoinsCost = 380),
        StoreCatalogItem("theme_phantom_stealth", StoreCategory.UI_THEME, "Phantom Stealth Theme", "Deep obsidian stealth HUD", "LEGENDARY", 0xFFFFD166L, diamondsCost = 90),
        // Crosshairs
        StoreCatalogItem("crosshair_diamond_pro", StoreCategory.CROSSHAIR, "Diamond Pro Crosshair", "Precision diamond brackets", "RARE", 0xFF2CE6D6L, arCoinsCost = 180),
        StoreCatalogItem("crosshair_cyber_tri", StoreCategory.CROSSHAIR, "Cyber Tri-Dot Reticle", "Futuristic target ring", "EPIC", 0xFFB36BFFL, blasterTokensCost = 22),
        // Crates & Customization Packs
        StoreCatalogItem("pack_supply_crate", StoreCategory.CUSTOMIZATION, "AR Supply Crate", "Open for coins, tokens & skins", "RARE", 0xFF2CE6D6L, arCoinsCost = 240, grantsCrate = RewardCrateType.SUPPLY_CRATE, isConsumable = true),
        StoreCatalogItem("pack_blaster_crate", StoreCategory.CUSTOMIZATION, "Blaster Core Crate", "Attachment & token drops", "EPIC", 0xFFB36BFFL, blasterTokensCost = 35, grantsCrate = RewardCrateType.BLASTER_CORE_CRATE, isConsumable = true),
        StoreCatalogItem("pack_diamond_vault", StoreCategory.CUSTOMIZATION, "Diamond Vault Crate", "High-value cosmetic vault", "EPIC", 0xFFB36BFFL, diamondsCost = 65, grantsCrate = RewardCrateType.DIAMOND_VAULT, isConsumable = true),
        StoreCatalogItem("pack_apex_crate", StoreCategory.CUSTOMIZATION, "Apex Mythic Crate", "Guaranteed mythic loot roll", "LEGENDARY", 0xFFFFD166L, diamondsCost = 120, blasterTokensCost = 60, grantsCrate = RewardCrateType.APEX_MYTHIC_CRATE, isConsumable = true),
    )

    val dailyLoginStreak: List<DailyLoginDay> = listOf(
        DailyLoginDay(1, "Day 1 Check-In", CurrencyBundle(arCoins = 120, blasterTokens = 5, xp = 60L, passPoints = 20)),
        DailyLoginDay(2, "Day 2 Recon Bonus", CurrencyBundle(arCoins = 160, diamonds = 10, xp = 80L, passPoints = 25)),
        DailyLoginDay(3, "Day 3 Armorer Drop", CurrencyBundle(arCoins = 200, blasterTokens = 10, xp = 100L, passPoints = 30)),
        DailyLoginDay(4, "Day 4 Supply Crate", CurrencyBundle(arCoins = 180, diamonds = 15, crateType = RewardCrateType.SUPPLY_CRATE, crateCount = 1, passPoints = 40)),
        DailyLoginDay(5, "Day 5 Blaster Pack", CurrencyBundle(arCoins = 260, blasterTokens = 18, xp = 140L, passPoints = 45)),
        DailyLoginDay(6, "Day 6 Elite Cache", CurrencyBundle(arCoins = 320, diamonds = 25, xp = 180L, passPoints = 60)),
        DailyLoginDay(7, "Day 7 Apex Vault", CurrencyBundle(arCoins = 500, diamonds = 50, blasterTokens = 30, crateType = RewardCrateType.APEX_MYTHIC_CRATE, crateCount = 1, xp = 250L, passPoints = 100)),
    )

    val dailyMissions: List<MissionEntryDef> = listOf(
        MissionEntryDef("dm_deploy_1", "First Deployment", "Complete 1 match in any mode.", "DAILY", 1, "MATCHES", CurrencyBundle(arCoins = 120, blasterTokens = 5, xp = 100L, passPoints = 40)),
        MissionEntryDef("dm_kills_5", "Target Acquisition", "Score 5 total eliminations.", "DAILY", 5, "KILLS", CurrencyBundle(arCoins = 200, diamonds = 10, blasterTokens = 8, xp = 160L, passPoints = 60)),
        MissionEntryDef("dm_med_2", "Field Medic", "Use 2 medical items in survival.", "DAILY", 2, "MEDS", CurrencyBundle(arCoins = 150, blasterTokens = 6, xp = 120L, passPoints = 45)),
        MissionEntryDef("dm_crates_2", "Loot Runner", "Open or loot 2 world crates.", "DAILY", 2, "CRATES", CurrencyBundle(arCoins = 160, diamonds = 8, xp = 120L, passPoints = 50)),
    )

    val weeklyMissions: List<MissionEntryDef> = listOf(
        MissionEntryDef("wm_matches_5", "Frontline Regular", "Play 5 matches this week.", "WEEKLY", 5, "MATCHES", CurrencyBundle(arCoins = 350, diamonds = 20, blasterTokens = 15, xp = 300L, passPoints = 120)),
        MissionEntryDef("wm_kills_20", "Marksman Week", "Accumulate 20 eliminations.", "WEEKLY", 20, "KILLS", CurrencyBundle(arCoins = 450, diamonds = 30, blasterTokens = 20, xp = 400L, passPoints = 150)),
        MissionEntryDef("wm_revive_2", "Squad Guardian", "Complete 2 teammate revives.", "WEEKLY", 2, "REVIVES", CurrencyBundle(arCoins = 320, diamonds = 25, blasterTokens = 12, xp = 260L, passPoints = 110)),
        MissionEntryDef("wm_crates_6", "Supply Specialist", "Loot 6 survival crates.", "WEEKLY", 6, "CRATES", CurrencyBundle(arCoins = 300, diamonds = 20, crateType = RewardCrateType.SUPPLY_CRATE, crateCount = 1, xp = 250L, passPoints = 100)),
    )

    val milestoneMissions: List<MissionEntryDef> = listOf(
        MissionEntryDef("ms_kills_10", "10 Eliminations Medal", "Kill Milestone Tier I", "MILESTONE", 10, "KILLS", CurrencyBundle(arCoins = 250, diamonds = 20, blasterTokens = 10, xp = 180L, passPoints = 80)),
        MissionEntryDef("ms_kills_50", "50 Eliminations Medal", "Kill Milestone Tier II", "MILESTONE", 50, "KILLS", CurrencyBundle(arCoins = 600, diamonds = 55, blasterTokens = 25, crateType = RewardCrateType.BLASTER_CORE_CRATE, crateCount = 1, xp = 450L, passPoints = 160)),
        MissionEntryDef("ms_meds_10", "Combat Survivor (10 Meds)", "Survival Milestone Tier I", "MILESTONE", 10, "MEDS", CurrencyBundle(arCoins = 280, diamonds = 20, xp = 200L, passPoints = 80)),
        MissionEntryDef("ms_crates_15", "Quartermaster (15 Crates)", "Survival Milestone Tier II", "MILESTONE", 15, "CRATES", CurrencyBundle(arCoins = 400, diamonds = 35, crateType = RewardCrateType.SUPPLY_CRATE, crateCount = 1, xp = 300L, passPoints = 120)),
        MissionEntryDef("ms_wins_3", "Triple Victor", "Win 3 matches across any mode.", "MILESTONE", 3, "WINS", CurrencyBundle(arCoins = 500, diamonds = 45, blasterTokens = 20, xp = 350L, passPoints = 140)),
        MissionEntryDef("ms_level_5", "Rank Level 5 Veteran", "Reach Player Level 5.", "MILESTONE", 5, "LEVEL", CurrencyBundle(arCoins = 650, diamonds = 60, blasterTokens = 30, crateType = RewardCrateType.DIAMOND_VAULT, crateCount = 1, passPoints = 180)),
    )

    val achievements: List<AchievementDef> = listOf(
        AchievementDef("ach_first_match", "Bootcamp Cleared", "Finish your very first ARMAX match.", "PROGRESSION", 1, CurrencyBundle(arCoins = 150, diamonds = 15, blasterTokens = 8, xp = 120L, passPoints = 60)),
        AchievementDef("ach_kills_10", "First Bloodlines", "Reach 10 career eliminations.", "COMBAT", 10, CurrencyBundle(arCoins = 220, diamonds = 20, blasterTokens = 10, xp = 150L, passPoints = 80)),
        AchievementDef("ach_kills_25", "Sharpshooter", "Reach 25 career eliminations.", "COMBAT", 25, CurrencyBundle(arCoins = 400, diamonds = 40, blasterTokens = 20, xp = 300L, passPoints = 120)),
        AchievementDef("ach_kills_100", "Apex Hunter", "Reach 100 career eliminations.", "COMBAT", 100, CurrencyBundle(arCoins = 1000, diamonds = 120, blasterTokens = 60, crateType = RewardCrateType.APEX_MYTHIC_CRATE, crateCount = 1, passPoints = 300)),
        AchievementDef("ach_wins_1", "First Victory", "Claim your first win.", "COMBAT", 1, CurrencyBundle(arCoins = 200, diamonds = 25, xp = 150L, passPoints = 80)),
        AchievementDef("ach_wins_10", "Tactical Champion", "Win 10 offline or LAN matches.", "COMBAT", 10, CurrencyBundle(arCoins = 700, diamonds = 80, blasterTokens = 35, passPoints = 220)),
        AchievementDef("ach_med_5", "Self-Sufficient", "Use 5 medical items.", "SURVIVAL", 5, CurrencyBundle(arCoins = 180, diamonds = 15, xp = 120L, passPoints = 50)),
        AchievementDef("ach_revive_1", "Lifesaver", "Complete 1 teammate revive.", "SURVIVAL", 1, CurrencyBundle(arCoins = 250, diamonds = 25, blasterTokens = 10, passPoints = 80)),
        AchievementDef("ach_crate_5", "Scavenger", "Loot 5 survival or death crates.", "SURVIVAL", 5, CurrencyBundle(arCoins = 200, diamonds = 15, blasterTokens = 8, passPoints = 60)),
        AchievementDef("ach_level_3", "Rising Operator", "Reach Player Level 3.", "PROGRESSION", 3, CurrencyBundle(arCoins = 300, diamonds = 30, blasterTokens = 15, passPoints = 100)),
        AchievementDef("ach_mastery_2", "Gunsmith Apprentice", "Reach Weapon Mastery Lv. 2 on any gun.", "MASTERY", 2, CurrencyBundle(arCoins = 220, diamonds = 20, blasterTokens = 25, passPoints = 100)),
        AchievementDef("ach_mastery_5", "Blaster Virtuoso", "Reach Weapon Mastery Lv. 5 on any gun.", "MASTERY", 5, CurrencyBundle(arCoins = 550, diamonds = 65, blasterTokens = 55, crateType = RewardCrateType.BLASTER_CORE_CRATE, crateCount = 1, passPoints = 220)),
    )

    // Seasonal 20-tier free track unlocked by player XP
    val elitePassTiers: List<PassTierDef> = (1..20).map { tier ->
        val label = when (tier) {
            1 -> "Phantom Calling Card"
            5 -> "AR Supply Crate"
            10 -> "Blaster Core Crate"
            15 -> "Valkyrie Emblem"
            20 -> "Apex Legend Vault"
            else -> "Elite Drop Tier $tier"
        }
        val crate = when (tier) {
            5 -> RewardCrateType.SUPPLY_CRATE
            10 -> RewardCrateType.BLASTER_CORE_CRATE
            20 -> RewardCrateType.APEX_MYTHIC_CRATE
            else -> null
        }
        PassTierDef(
            tier = tier,
            requiredPoints = (tier - 1) * 200L,
            title = label,
            subtitle = "Free Track • Req ${(tier - 1) * 200} XP",
            reward = CurrencyBundle(
                arCoins = 100 + tier * 25,
                diamonds = if (tier % 2 == 0) 10 + tier * 2 else 0,
                blasterTokens = if (tier % 3 == 0 || tier == 1) 8 + tier else 0,
                crateType = crate,
                crateCount = if (crate != null) 1 else 0,
            ),
        )
    }

    // Unique 10-tier collectible ARMAX Pass unlocked by Pass Points
    val armaxPassTiers: List<PassTierDef> = listOf(
        PassTierDef(1, 0L, "PRO.MYTH.74 Starter Crest", "ARMAX Pass • Req 0 PP", CurrencyBundle(arCoins = 150, blasterTokens = 10)),
        PassTierDef(2, 100L, "Pulse Token Bundle", "ARMAX Pass • Req 100 PP", CurrencyBundle(arCoins = 200, diamonds = 15, blasterTokens = 12)),
        PassTierDef(3, 220L, "Arctic Sight Charm", "ARMAX Pass • Req 220 PP", CurrencyBundle(arCoins = 240, blasterTokens = 15, crateType = RewardCrateType.SUPPLY_CRATE, crateCount = 1), "scope_reticle_nova"),
        PassTierDef(4, 360L, "Diamond Reserve I", "ARMAX Pass • Req 360 PP", CurrencyBundle(arCoins = 260, diamonds = 30, blasterTokens = 15)),
        PassTierDef(5, 520L, "Cyber Crosshair Unlock", "ARMAX Pass • Req 520 PP", CurrencyBundle(arCoins = 300, diamonds = 25, blasterTokens = 20), "crosshair_cyber_tri"),
        PassTierDef(6, 700L, "Blaster Forge Crate", "ARMAX Pass • Req 700 PP", CurrencyBundle(arCoins = 350, blasterTokens = 25, crateType = RewardCrateType.BLASTER_CORE_CRATE, crateCount = 1)),
        PassTierDef(7, 900L, "Neon Tactical Accent", "ARMAX Pass • Req 900 PP", CurrencyBundle(arCoins = 400, diamonds = 40, blasterTokens = 25), "theme_neon_cyber"),
        PassTierDef(8, 1120L, "Diamond Vault Cache", "ARMAX Pass • Req 1120 PP", CurrencyBundle(arCoins = 450, diamonds = 45, crateType = RewardCrateType.DIAMOND_VAULT, crateCount = 1)),
        PassTierDef(9, 1360L, "Forged Master Pack", "ARMAX Pass • Req 1360 PP", CurrencyBundle(arCoins = 550, diamonds = 55, blasterTokens = 40)),
        PassTierDef(10, 1650L, "Mythic ARMAX Sovereign", "ARMAX Pass • Req 1650 PP", CurrencyBundle(arCoins = 1000, diamonds = 120, blasterTokens = 75, crateType = RewardCrateType.APEX_MYTHIC_CRATE, crateCount = 1), "skin_plasma_rail"),
    )

    val weaponMasteryLevels: List<WeaponMasteryTier> = (1..10).map { lv ->
        val reqXp = (lv - 1) * 150L
        WeaponMasteryTier(
            level = lv,
            requiredXp = reqXp,
            title = when (lv) {
                1 -> "Rookie"
                2 -> "Trained"
                3 -> "Marksman"
                4 -> "Veteran"
                5 -> "Specialist"
                6 -> "Sharpshooter"
                7 -> "Master"
                8 -> "Grandmaster"
                9 -> "Mythic"
                else -> "ARMAX Sovereign"
            },
            reward = CurrencyBundle(
                arCoins = 80 * lv,
                diamonds = if (lv % 2 == 0) 10 * lv else 5,
                blasterTokens = 6 + lv * 4,
            ),
        )
    }

    fun masteryLevelForXp(xp: Long): Int {
        var lv = 1
        for (tier in weaponMasteryLevels) {
            if (xp >= tier.requiredXp) lv = tier.level
        }
        return lv
    }

    fun masteryProgress(xp: Long): Float {
        val lv = masteryLevelForXp(xp)
        if (lv >= 10) return 1f
        val curReq = weaponMasteryLevels[lv - 1].requiredXp
        val nextReq = weaponMasteryLevels[lv].requiredXp
        return ((xp - curReq).toFloat() / (nextReq - curReq).coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    }

    fun deterministicCrateDrop(crateType: RewardCrateType, rollSeed: Long, ownedItems: Set<String>): CrateDropOutcome {
        val roll = kotlin.math.abs((rollSeed * 1103515245L + 12345L) ushr 16) % 100L
        val pool = when (crateType) {
            RewardCrateType.SUPPLY_CRATE -> storeItems.filter { it.rarityLabel == "RARE" && it.grantsCrate == null && it.id !in ownedItems }
            RewardCrateType.BLASTER_CORE_CRATE -> storeItems.filter { (it.category == StoreCategory.ATTACHMENT || it.category == StoreCategory.SCOPE || it.category == StoreCategory.WEAPON_SKIN) && it.id !in ownedItems }
            RewardCrateType.DIAMOND_VAULT -> storeItems.filter { (it.category == StoreCategory.CHARACTER || it.category == StoreCategory.UI_THEME || it.category == StoreCategory.CROSSHAIR) && it.id !in ownedItems }
            RewardCrateType.APEX_MYTHIC_CRATE -> storeItems.filter { it.rarityLabel == "LEGENDARY" && it.grantsCrate == null && it.id !in ownedItems }
        }
        val unlockChance = when (crateType) {
            RewardCrateType.SUPPLY_CRATE -> 25L
            RewardCrateType.BLASTER_CORE_CRATE -> 45L
            RewardCrateType.DIAMOND_VAULT -> 55L
            RewardCrateType.APEX_MYTHIC_CRATE -> 70L
        }
        val bonusCoins = when (crateType) {
            RewardCrateType.SUPPLY_CRATE -> 160 + (roll % 120).toInt()
            RewardCrateType.BLASTER_CORE_CRATE -> 240 + (roll % 160).toInt()
            RewardCrateType.DIAMOND_VAULT -> 300 + (roll % 200).toInt()
            RewardCrateType.APEX_MYTHIC_CRATE -> 600 + (roll % 400).toInt()
        }
        val bonusDiamonds = when (crateType) {
            RewardCrateType.SUPPLY_CRATE -> if (roll >= 60L) 12 else 0
            RewardCrateType.BLASTER_CORE_CRATE -> 15 + (roll % 15).toInt()
            RewardCrateType.DIAMOND_VAULT -> 40 + (roll % 30).toInt()
            RewardCrateType.APEX_MYTHIC_CRATE -> 85 + (roll % 50).toInt()
        }
        val bonusTokens = when (crateType) {
            RewardCrateType.SUPPLY_CRATE -> 8 + (roll % 10).toInt()
            RewardCrateType.BLASTER_CORE_CRATE -> 28 + (roll % 22).toInt()
            RewardCrateType.DIAMOND_VAULT -> 18 + (roll % 15).toInt()
            RewardCrateType.APEX_MYTHIC_CRATE -> 45 + (roll % 35).toInt()
        }
        val unlocked = if (pool.isNotEmpty() && roll < unlockChance) pool[(roll.toInt()) % pool.size] else null
        return CrateDropOutcome(
            crateType = crateType,
            title = unlocked?.label ?: "${crateType.label} Jackpot",
            rarityLabel = unlocked?.rarityLabel ?: crateType.rarityLabel,
            colorHex = unlocked?.rarityHex ?: crateType.colorHex,
            arCoins = bonusCoins,
            diamonds = bonusDiamonds,
            blasterTokens = bonusTokens,
            unlockedItemId = unlocked?.id,
            unlockedItemLabel = unlocked?.label,
        )
    }

    /** Offline rival bots seeded so players have a competitive local leaderboard. */
    val seedRivals: List<LeaderboardEntry> = listOf(
        LeaderboardEntry(0, "VORTEX_74", 12, 5900L, 148, 22, 2460),
        LeaderboardEntry(0, "KESTREL_X", 9, 4350L, 112, 16, 1940),
        LeaderboardEntry(0, "NOVA_RECON", 7, 3150L, 84, 11, 1520),
        LeaderboardEntry(0, "SPECTRE_IN", 5, 2200L, 58, 7, 1180),
        LeaderboardEntry(0, "IRON_PULSE", 4, 1600L, 36, 4, 860),
        LeaderboardEntry(0, "ROOKIE_BOT", 2, 700L, 14, 1, 440),
    )

    fun playerRating(level: Int, totalXp: Long, kills: Int, wins: Int): Int =
        (level * 90 + (totalXp / 15L).toInt() + kills * 8 + wins * 45).coerceAtLeast(0)

    fun buildOfflineLeaderboard(
        localCallsign: String,
        level: Int,
        totalXp: Long,
        kills: Int,
        wins: Int,
    ): List<LeaderboardEntry> {
        val local = LeaderboardEntry(
            rank = 0,
            callsign = localCallsign.ifBlank { "MYTH_OP" },
            level = level,
            totalXp = totalXp,
            kills = kills,
            wins = wins,
            rating = playerRating(level, totalXp, kills, wins),
            isLocalPlayer = true,
        )
        return (seedRivals + local)
            .sortedByDescending { it.rating }
            .mapIndexed { idx, entry -> entry.copy(rank = idx + 1) }
    }
}
