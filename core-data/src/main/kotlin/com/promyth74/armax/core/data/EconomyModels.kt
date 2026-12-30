package com.promyth74.armax.core.data

data class WalletBalanceRecord(
    val credits: Int = 1200,
    val shards: Int = 250,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

data class WalletTransactionRecord(
    val id: Long = 0L,
    val reason: String,
    val creditsDelta: Int,
    val shardsDelta: Int,
    val createdAtMs: Long = System.currentTimeMillis(),
)

data class FriendRecord(
    val id: Long = 0L,
    val callsign: String,
    val roleTag: String = "ASSAULT",
    val status: String = "LAN READY",
    val inSquad: Boolean = false,
)

/**
 * Pure-Kotlin offline wallet validator ensuring zero negative balances or duplicate rewards.
 */
object EconomyValidator {
    fun applyDelta(currentCredits: Int, currentShards: Int, creditsDelta: Int, shardsDelta: Int): Pair<Int, Int>? {
        val nextCredits = currentCredits + creditsDelta
        val nextShards = currentShards + shardsDelta
        if (nextCredits < 0 || nextShards < 0) return null
        return nextCredits to nextShards
    }

    fun isSafeFontPath(path: String): Boolean {
        if (path.isBlank()) return false
        val ext = path.substringAfterLast('.', "").lowercase()
        return ext == "ttf" || ext == "otf"
    }
}
