package com.promyth74.armax.core.data

import com.promyth74.armax.core.common.EconomyCatalog
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.WeekFields
import java.util.Locale

data class WalletBalanceRecord(
    val credits: Int = 1200,      // AR Coins
    val shards: Int = 250,        // Diamonds
    val blasterTokens: Int = 45,  // Blaster Tokens
    val checksum: String = "",
    val integrityOk: Boolean = true,
    val updatedAtMs: Long = System.currentTimeMillis(),
) {
    val arCoins: Int get() = credits
    val diamonds: Int get() = shards
}

data class WalletTransactionRecord(
    val id: Long = 0L,
    val reason: String,
    val creditsDelta: Int,
    val shardsDelta: Int,
    val blasterTokensDelta: Int = 0,
    val createdAtMs: Long = System.currentTimeMillis(),
) {
    val arCoinsDelta: Int get() = creditsDelta
    val diamondsDelta: Int get() = shardsDelta
}

data class WeaponMasteryRecord(
    val weaponId: String,
    val xp: Long = 0L,
    val kills: Int = 0,
    val matches: Int = 0,
    val updatedAtMs: Long = System.currentTimeMillis(),
) {
    val level: Int get() = EconomyCatalog.masteryLevelForXp(xp)
    val progress: Float get() = EconomyCatalog.masteryProgress(xp)
}

data class EconomyMetaRecord(
    val passPoints: Long = 0L,
    val loginStreakDay: Int = 0,
    val lastLoginEpochDay: Long = -1L,
    val cratesOpened: Int = 0,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

data class FriendRecord(
    val id: Long = 0L,
    val callsign: String,
    val roleTag: String = "ASSAULT",
    val status: String = "LAN READY",
    val inSquad: Boolean = false,
)

data class TripleBalance(
    val arCoins: Int,
    val diamonds: Int,
    val blasterTokens: Int,
)

/**
 * Pure-Kotlin offline wallet & progression validator ensuring:
 * - Zero negative balances
 * - Overflow protection (capped at MAX_BALANCE)
 * - Invalid negative purchase cost rejection
 * - Deterministic SHA-256 save checksum against accidental/corrupted data
 * - Safe font extension check
 */
object EconomyValidator {
    const val MAX_BALANCE = 999_999_999
    private const val CHECKSUM_SALT = "ARMAX-PRO-MYTH-74-ECONOMY-V2"

    fun applyDelta(currentCredits: Int, currentShards: Int, creditsDelta: Int, shardsDelta: Int): Pair<Int, Int>? {
        val next = applyDelta3(currentCredits, currentShards, 0, creditsDelta, shardsDelta, 0) ?: return null
        return next.arCoins to next.diamonds
    }

    fun applyDelta3(
        currentArCoins: Int,
        currentDiamonds: Int,
        currentBlasterTokens: Int,
        arCoinsDelta: Int,
        diamondsDelta: Int,
        blasterTokensDelta: Int,
    ): TripleBalance? {
        if (currentArCoins < 0 || currentDiamonds < 0 || currentBlasterTokens < 0) return null
        val nextCoins = currentArCoins.toLong() + arCoinsDelta.toLong()
        val nextDiamonds = currentDiamonds.toLong() + diamondsDelta.toLong()
        val nextTokens = currentBlasterTokens.toLong() + blasterTokensDelta.toLong()
        if (nextCoins < 0L || nextDiamonds < 0L || nextTokens < 0L) return null
        if (nextCoins > MAX_BALANCE || nextDiamonds > MAX_BALANCE || nextTokens > MAX_BALANCE) return null
        return TripleBalance(nextCoins.toInt(), nextDiamonds.toInt(), nextTokens.toInt())
    }

    fun areValidCosts(arCoinsCost: Int, diamondsCost: Int, blasterTokensCost: Int): Boolean =
        arCoinsCost >= 0 && diamondsCost >= 0 && blasterTokensCost >= 0 &&
            (arCoinsCost > 0 || diamondsCost > 0 || blasterTokensCost > 0)

    fun computeWalletChecksum(arCoins: Int, diamonds: Int, blasterTokens: Int): String {
        val payload = "$arCoins|$diamonds|$blasterTokens|$CHECKSUM_SALT"
        val digest = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }

    fun verifyWalletChecksum(arCoins: Int, diamonds: Int, blasterTokens: Int, storedChecksum: String): Boolean {
        if (storedChecksum.isBlank()) return true // legacy pre-v2 row before first upgrade write
        return computeWalletChecksum(arCoins, diamonds, blasterTokens) == storedChecksum
    }

    fun dailyBucketKey(epochMillis: Long = System.currentTimeMillis()): String {
        val d = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate()
        return String.format(Locale.US, "%04d-%02d-%02d", d.year, d.monthValue, d.dayOfMonth)
    }

    fun weeklyBucketKey(epochMillis: Long = System.currentTimeMillis()): String {
        val d = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate()
        val wf = WeekFields.ISO
        return String.format(Locale.US, "%04d-W%02d", d.get(wf.weekBasedYear()), d.get(wf.weekOfWeekBasedYear()))
    }

    fun currentEpochDay(epochMillis: Long = System.currentTimeMillis()): Long =
        LocalDate.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneId.systemDefault()).toEpochDay()

    fun isSafeFontPath(path: String): Boolean {
        if (path.isBlank()) return false
        val ext = path.substringAfterLast('.', "").lowercase()
        return ext == "ttf" || ext == "otf"
    }
}

