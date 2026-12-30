package com.promyth74.armax.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EconomyProgressionTest {

    @Test
    fun `three currencies and all store categories are populated offline`() {
        assertEquals(3, CurrencyType.entries.size)
        assertTrue(EconomyCatalog.storeItems.size >= 24)
        StoreCategory.entries.filter { it != StoreCategory.ALL }.forEach { cat ->
            assertTrue(
                "Store must include category ${cat.label}",
                EconomyCatalog.storeItems.any { it.category == cat },
            )
        }
        EconomyCatalog.storeItems.forEach { item ->
            assertTrue(item.arCoinsCost >= 0 && item.diamondsCost >= 0 && item.blasterTokensCost >= 0)
            assertTrue(item.arCoinsCost > 0 || item.diamondsCost > 0 || item.blasterTokensCost > 0)
        }
    }

    @Test
    fun `elite pass and unique armax pass have distinct tracks and valid rewards`() {
        assertEquals(20, EconomyCatalog.elitePassTiers.size)
        assertEquals(10, EconomyCatalog.armaxPassTiers.size)
        EconomyCatalog.elitePassTiers.forEach { t ->
            assertTrue(t.reward.isNonNegative())
        }
        EconomyCatalog.armaxPassTiers.forEach { t ->
            assertTrue(t.reward.isNonNegative())
        }
        assertTrue(EconomyCatalog.armaxPassTiers.any { it.exclusiveUnlockId != null })
    }

    @Test
    fun `daily login streak, missions, achievements, and mastery tiers are consistent`() {
        assertEquals(7, EconomyCatalog.dailyLoginStreak.size)
        assertEquals(4, EconomyCatalog.dailyMissions.size)
        assertEquals(4, EconomyCatalog.weeklyMissions.size)
        assertTrue(EconomyCatalog.milestoneMissions.size >= 6)
        assertTrue(EconomyCatalog.achievements.size >= 12)
        assertEquals(10, EconomyCatalog.weaponMasteryLevels.size)

        assertEquals(1, EconomyCatalog.masteryLevelForXp(0L))
        assertEquals(2, EconomyCatalog.masteryLevelForXp(150L))
        assertEquals(10, EconomyCatalog.masteryLevelForXp(5000L))
        assertTrue(EconomyCatalog.masteryProgress(75L) in 0.45f..0.55f)
    }

    @Test
    fun `crate drops are deterministic and always grant positive currency`() {
        RewardCrateType.entries.forEach { ct ->
            val dropA = EconomyCatalog.deterministicCrateDrop(ct, rollSeed = 42_000L, ownedItems = emptySet())
            val dropB = EconomyCatalog.deterministicCrateDrop(ct, rollSeed = 42_000L, ownedItems = emptySet())
            assertEquals(dropA, dropB)
            assertNotNull(dropA.title)
            assertTrue(dropA.arCoins > 0)
            assertTrue(dropA.blasterTokens >= 0 && dropA.diamonds >= 0)
        }
    }

    @Test
    fun `offline leaderboard sorts local player accurately by rating`() {
        val boardLow = EconomyCatalog.buildOfflineLeaderboard("MYTH_OP", level = 1, totalXp = 50L, kills = 1, wins = 0)
        assertEquals(EconomyCatalog.seedRivals.size + 1, boardLow.size)
        assertEquals(boardLow.size, boardLow.first { it.isLocalPlayer }.rank)

        val boardHigh = EconomyCatalog.buildOfflineLeaderboard("MYTH_OP", level = 20, totalXp = 10_000L, kills = 250, wins = 40)
        assertEquals(1, boardHigh.first { it.isLocalPlayer }.rank)
        assertEquals((1..boardHigh.size).toList(), boardHigh.map { it.rank })
    }
}
