package com.promyth74.armax.core.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.promyth74.armax.core.common.ArmaxLogger
import com.promyth74.armax.core.game.BlasterBuild
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class PlayerProfileRecord(
    val id: Int = 1,
    val callsign: String = "MYTH_OP",
    val totalXp: Long = 0L,
    val matchesPlayed: Int = 0,
    val wins: Int = 0,
    val kills: Int = 0,
    val bestSoloWave: Int = 0,
    val updatedAtMs: Long = System.currentTimeMillis(),
) {
    val level: Int get() = XpProgression.levelForXp(totalXp)
    val levelProgress: Float get() = XpProgression.progressInLevel(totalXp)
}

data class MatchHistoryRecord(
    val id: Long = 0L,
    val modeCode: String,
    val outcome: String,
    val score: Int,
    val kills: Int,
    val deaths: Int,
    val durationSec: Int,
    val playedAtMs: Long = System.currentTimeMillis(),
)

data class CustomAssetRecord(
    val id: Long = 0L,
    val assetType: String,
    val displayName: String,
    val localPath: String,
    val sizeBytes: Long,
    val importedAtMs: Long = System.currentTimeMillis(),
)

data class SavedLoadoutRecord(
    val id: Long = 0L,
    val name: String,
    val frameId: String,
    val build: BlasterBuild,
    val isActive: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

data class SurvivalStatsRecord(
    val medsUsed: Int = 0,
    val revivesCompleted: Int = 0,
    val recallsUsed: Int = 0,
    val cratesLooted: Int = 0,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

object XpProgression {
    const val XP_PER_LEVEL = 500L

    fun levelForXp(totalXp: Long): Int = ((totalXp.coerceAtLeast(0L) / XP_PER_LEVEL) + 1L).toInt()

    fun progressInLevel(totalXp: Long): Float =
        ((totalXp.coerceAtLeast(0L) % XP_PER_LEVEL).toFloat() / XP_PER_LEVEL.toFloat()).coerceIn(0f, 1f)
}

/**
 * Local offline SQLite database foundation for ARMAX.
 * Uses Android's built-in SQLiteOpenHelper (zero annotation-processor build dependency)
 * behind a clean repository contract so Room can be swapped in later if desired.
 */
class ArmaxLocalDatabase(context: Context) : SQLiteOpenHelper(
    context,
    DATABASE_NAME,
    null,
    DATABASE_VERSION,
) {
    private val json = Json { ignoreUnknownKeys = true }

    private fun ensureSurvivalStatsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS survival_stats (
                id INTEGER PRIMARY KEY,
                meds_used INTEGER NOT NULL DEFAULT 0,
                revives_completed INTEGER NOT NULL DEFAULT 0,
                recalls_used INTEGER NOT NULL DEFAULT 0,
                crates_looted INTEGER NOT NULL DEFAULT 0,
                updated_at_ms INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
        db.execSQL(
            "INSERT OR IGNORE INTO survival_stats (id, meds_used, revives_completed, recalls_used, crates_looted, updated_at_ms) VALUES (1, 0, 0, 0, 0, ?)",
            arrayOf(System.currentTimeMillis()),
        )
    }

    private fun ensurePrompt12Tables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS wallet_state (
                id INTEGER PRIMARY KEY,
                credits INTEGER NOT NULL DEFAULT 1200,
                shards INTEGER NOT NULL DEFAULT 250,
                updated_at_ms INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
        db.execSQL(
            "INSERT OR IGNORE INTO wallet_state (id, credits, shards, updated_at_ms) VALUES (1, 1200, 250, ?)",
            arrayOf(System.currentTimeMillis()),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS wallet_transactions (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                reason TEXT NOT NULL,
                credits_delta INTEGER NOT NULL DEFAULT 0,
                shards_delta INTEGER NOT NULL DEFAULT 0,
                created_at_ms INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS owned_unlocks (
                item_id TEXT PRIMARY KEY,
                category TEXT NOT NULL,
                unlocked_at_ms INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS claimed_rewards (
                reward_key TEXT PRIMARY KEY,
                claimed_at_ms INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS friends_squad (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                callsign TEXT NOT NULL,
                role_tag TEXT NOT NULL DEFAULT 'ASSAULT',
                status TEXT NOT NULL DEFAULT 'OFFLINE',
                in_squad INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE player_profile (
                id INTEGER PRIMARY KEY,
                callsign TEXT NOT NULL,
                total_xp INTEGER NOT NULL DEFAULT 0,
                matches_played INTEGER NOT NULL DEFAULT 0,
                wins INTEGER NOT NULL DEFAULT 0,
                kills INTEGER NOT NULL DEFAULT 0,
                best_solo_wave INTEGER NOT NULL DEFAULT 0,
                updated_at_ms INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE blaster_loadouts (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                frame_id TEXT NOT NULL,
                build_json TEXT NOT NULL,
                is_active INTEGER NOT NULL DEFAULT 0,
                updated_at_ms INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE match_history (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                mode_code TEXT NOT NULL,
                outcome TEXT NOT NULL,
                score INTEGER NOT NULL,
                kills INTEGER NOT NULL,
                deaths INTEGER NOT NULL,
                duration_sec INTEGER NOT NULL,
                played_at_ms INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE custom_assets (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                asset_type TEXT NOT NULL,
                display_name TEXT NOT NULL,
                local_path TEXT NOT NULL,
                size_bytes INTEGER NOT NULL,
                imported_at_ms INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        ensureSurvivalStatsTable(db)
        ensurePrompt12Tables(db)

        val now = System.currentTimeMillis()
        val seed = ContentValues().apply {
            put("id", 1)
            put("callsign", "MYTH_OP")
            put("total_xp", 0L)
            put("matches_played", 0)
            put("wins", 0)
            put("kills", 0)
            put("best_solo_wave", 0)
            put("updated_at_ms", now)
        }
        db.insert("player_profile", null, seed)
        ArmaxLogger.i("DB", "Created ARMAX local SQLite database v$DATABASE_VERSION")
    }

    override fun onOpen(db: SQLiteDatabase) {
        super.onOpen(db)
        if (!db.isReadOnly) {
            ensureSurvivalStatsTable(db)
            ensurePrompt12Tables(db)
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        ArmaxLogger.w("DB", "Database schema upgrade requested ($oldVersion -> $newVersion)")
        ensureSurvivalStatsTable(db)
        ensurePrompt12Tables(db)
    }

    fun getOrCreateProfile(): PlayerProfileRecord = runCatching {
        readableDatabase.rawQuery(
            "SELECT id, callsign, total_xp, matches_played, wins, kills, best_solo_wave, updated_at_ms FROM player_profile WHERE id = 1",
            null,
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                PlayerProfileRecord(
                    id = cursor.getInt(0),
                    callsign = cursor.getString(1),
                    totalXp = cursor.getLong(2),
                    matchesPlayed = cursor.getInt(3),
                    wins = cursor.getInt(4),
                    kills = cursor.getInt(5),
                    bestSoloWave = cursor.getInt(6),
                    updatedAtMs = cursor.getLong(7),
                )
            } else {
                PlayerProfileRecord()
            }
        }
    }.onFailure { err ->
        ArmaxLogger.e("DB", "Failed reading player_profile", err)
    }.getOrDefault(PlayerProfileRecord())

    fun updateCallsign(callsign: String): PlayerProfileRecord {
        val clean = callsign.trim().take(16).ifBlank { "MYTH_OP" }
        runCatching {
            val values = ContentValues().apply {
                put("callsign", clean)
                put("updated_at_ms", System.currentTimeMillis())
            }
            writableDatabase.update("player_profile", values, "id = ?", arrayOf("1"))
        }.onFailure { err ->
            ArmaxLogger.e("DB", "Failed updating callsign", err)
        }
        return getOrCreateProfile()
    }

    fun recordMatch(record: MatchHistoryRecord, xpEarned: Long = 0L) {
        runCatching {
            val db = writableDatabase
            val cv = ContentValues().apply {
                put("mode_code", record.modeCode)
                put("outcome", record.outcome)
                put("score", record.score)
                put("kills", record.kills)
                put("deaths", record.deaths)
                put("duration_sec", record.durationSec)
                put("played_at_ms", record.playedAtMs)
            }
            db.insert("match_history", null, cv)

            val profile = getOrCreateProfile()
            val update = ContentValues().apply {
                put("total_xp", profile.totalXp + xpEarned.coerceAtLeast(0L))
                put("matches_played", profile.matchesPlayed + 1)
                put("wins", profile.wins + if (record.outcome.equals("VICTORY", ignoreCase = true)) 1 else 0)
                put("kills", profile.kills + record.kills)
                put("updated_at_ms", System.currentTimeMillis())
            }
            db.update("player_profile", update, "id = ?", arrayOf("1"))
        }.onFailure { err ->
            ArmaxLogger.e("DB", "Failed recording match history", err)
        }
    }

    fun recentMatches(limit: Int = 10): List<MatchHistoryRecord> = runCatching {
        val list = mutableListOf<MatchHistoryRecord>()
        readableDatabase.rawQuery(
            "SELECT id, mode_code, outcome, score, kills, deaths, duration_sec, played_at_ms FROM match_history ORDER BY played_at_ms DESC LIMIT ?",
            arrayOf(limit.toString()),
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list += MatchHistoryRecord(
                    id = cursor.getLong(0),
                    modeCode = cursor.getString(1),
                    outcome = cursor.getString(2),
                    score = cursor.getInt(3),
                    kills = cursor.getInt(4),
                    deaths = cursor.getInt(5),
                    durationSec = cursor.getInt(6),
                    playedAtMs = cursor.getLong(7),
                )
            }
        }
        list
    }.getOrDefault(emptyList())

    fun saveLoadoutPreset(name: String, build: BlasterBuild, setActive: Boolean = true): SavedLoadoutRecord? = runCatching {
        val cleanName = name.trim().take(24).ifBlank { "Custom Build" }
        val now = System.currentTimeMillis()
        val tagged = build.copy(customName = cleanName)
        val db = writableDatabase
        if (setActive) {
            val reset = ContentValues().apply { put("is_active", 0) }
            db.update("blaster_loadouts", reset, null, null)
        }
        val cv = ContentValues().apply {
            put("name", cleanName)
            put("frame_id", tagged.frameId)
            put("build_json", json.encodeToString(tagged))
            put("is_active", if (setActive) 1 else 0)
            put("updated_at_ms", now)
        }
        val id = db.insert("blaster_loadouts", null, cv)
        if (id > 0L) SavedLoadoutRecord(id, cleanName, tagged.frameId, tagged, setActive, now) else null
    }.onFailure { err ->
        ArmaxLogger.e("DB", "Failed saving blaster loadout preset", err)
    }.getOrNull()

    fun listLoadoutPresets(): List<SavedLoadoutRecord> = runCatching {
        val list = mutableListOf<SavedLoadoutRecord>()
        readableDatabase.rawQuery(
            "SELECT id, name, frame_id, build_json, is_active, updated_at_ms FROM blaster_loadouts ORDER BY is_active DESC, updated_at_ms DESC",
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val raw = cursor.getString(3)
                val parsedBuild = runCatching { json.decodeFromString<BlasterBuild>(raw) }
                    .getOrDefault(BlasterBuild(cursor.getString(2)))
                list += SavedLoadoutRecord(
                    id = cursor.getLong(0),
                    name = cursor.getString(1),
                    frameId = cursor.getString(2),
                    build = parsedBuild,
                    isActive = cursor.getInt(4) != 0,
                    updatedAtMs = cursor.getLong(5),
                )
            }
        }
        list
    }.getOrDefault(emptyList())

    fun renameLoadoutPreset(id: Long, newName: String) {
        val clean = newName.trim().take(24).ifBlank { return }
        runCatching {
            val existing = listLoadoutPresets().firstOrNull { it.id == id } ?: return
            val updatedBuild = existing.build.copy(customName = clean)
            val cv = ContentValues().apply {
                put("name", clean)
                put("build_json", json.encodeToString(updatedBuild))
                put("updated_at_ms", System.currentTimeMillis())
            }
            writableDatabase.update("blaster_loadouts", cv, "id = ?", arrayOf(id.toString()))
        }.onFailure { err ->
            ArmaxLogger.e("DB", "Failed renaming blaster loadout $id", err)
        }
    }

    fun deleteLoadoutPreset(id: Long) {
        runCatching {
            writableDatabase.delete("blaster_loadouts", "id = ?", arrayOf(id.toString()))
        }.onFailure { err ->
            ArmaxLogger.e("DB", "Failed deleting blaster loadout $id", err)
        }
    }

    fun duplicateLoadoutPreset(id: Long): SavedLoadoutRecord? {
        val existing = listLoadoutPresets().firstOrNull { it.id == id } ?: return null
        val copyName = ("${existing.name} COPY").take(24)
        return saveLoadoutPreset(copyName, existing.build, setActive = false)
    }

    fun setActiveLoadoutPreset(id: Long) {
        runCatching {
            val db = writableDatabase
            db.update("blaster_loadouts", ContentValues().apply { put("is_active", 0) }, null, null)
            db.update(
                "blaster_loadouts",
                ContentValues().apply {
                    put("is_active", 1)
                    put("updated_at_ms", System.currentTimeMillis())
                },
                "id = ?",
                arrayOf(id.toString()),
            )
        }.onFailure { err ->
            ArmaxLogger.e("DB", "Failed activating blaster loadout $id", err)
        }
    }

    fun recordCustomAsset(assetType: String, displayName: String, localPath: String, sizeBytes: Long) {
        runCatching {
            val cv = ContentValues().apply {
                put("asset_type", assetType)
                put("display_name", displayName)
                put("local_path", localPath)
                put("size_bytes", sizeBytes)
                put("imported_at_ms", System.currentTimeMillis())
            }
            writableDatabase.insert("custom_assets", null, cv)
        }.onFailure { err ->
            ArmaxLogger.e("DB", "Failed recording custom asset", err)
        }
    }

    fun customAssetCount(): Int = runCatching {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM custom_assets", null).use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
    }.getOrDefault(0)

    fun getSurvivalStats(): SurvivalStatsRecord = runCatching {
        readableDatabase.rawQuery(
            "SELECT meds_used, revives_completed, recalls_used, crates_looted, updated_at_ms FROM survival_stats WHERE id = 1",
            null,
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                SurvivalStatsRecord(
                    medsUsed = cursor.getInt(0),
                    revivesCompleted = cursor.getInt(1),
                    recallsUsed = cursor.getInt(2),
                    cratesLooted = cursor.getInt(3),
                    updatedAtMs = cursor.getLong(4),
                )
            } else {
                SurvivalStatsRecord()
            }
        }
    }.getOrDefault(SurvivalStatsRecord())

    fun recordSurvivalStats(
        medsUsedDelta: Int = 0,
        revivesDelta: Int = 0,
        recallsDelta: Int = 0,
        cratesLootedDelta: Int = 0,
    ): SurvivalStatsRecord {
        val current = getSurvivalStats()
        val next = SurvivalStatsRecord(
            medsUsed = current.medsUsed + medsUsedDelta.coerceAtLeast(0),
            revivesCompleted = current.revivesCompleted + revivesDelta.coerceAtLeast(0),
            recallsUsed = current.recallsUsed + recallsDelta.coerceAtLeast(0),
            cratesLooted = current.cratesLooted + cratesLootedDelta.coerceAtLeast(0),
            updatedAtMs = System.currentTimeMillis(),
        )
        runCatching {
            val cv = ContentValues().apply {
                put("id", 1)
                put("meds_used", next.medsUsed)
                put("revives_completed", next.revivesCompleted)
                put("recalls_used", next.recallsUsed)
                put("crates_looted", next.cratesLooted)
                put("updated_at_ms", next.updatedAtMs)
            }
            writableDatabase.insertWithOnConflict("survival_stats", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }.onFailure { err ->
            ArmaxLogger.e("DB", "Failed recording survival_stats", err)
        }
        return next
    }

    fun getWalletBalance(): WalletBalanceRecord = runCatching {
        readableDatabase.rawQuery("SELECT credits, shards, updated_at_ms FROM wallet_state WHERE id = 1", null).use { c ->
            if (c.moveToFirst()) WalletBalanceRecord(c.getInt(0), c.getInt(1), c.getLong(2))
            else WalletBalanceRecord()
        }
    }.getOrDefault(WalletBalanceRecord())

    fun applyWalletDelta(reason: String, creditsDelta: Int, shardsDelta: Int): Boolean {
        val current = getWalletBalance()
        val next = EconomyValidator.applyDelta(current.credits, current.shards, creditsDelta, shardsDelta) ?: return false
        val now = System.currentTimeMillis()
        runCatching {
            val db = writableDatabase
            val cv = ContentValues().apply {
                put("id", 1)
                put("credits", next.first)
                put("shards", next.second)
                put("updated_at_ms", now)
            }
            db.insertWithOnConflict("wallet_state", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            val tx = ContentValues().apply {
                put("reason", reason.take(64))
                put("credits_delta", creditsDelta)
                put("shards_delta", shardsDelta)
                put("created_at_ms", now)
            }
            db.insert("wallet_transactions", null, tx)
        }.onFailure { err ->
            ArmaxLogger.e("DB", "Failed updating wallet", err)
            return false
        }
        return true
    }

    fun recentTransactions(limit: Int = 20): List<WalletTransactionRecord> = runCatching {
        val list = mutableListOf<WalletTransactionRecord>()
        readableDatabase.rawQuery(
            "SELECT id, reason, credits_delta, shards_delta, created_at_ms FROM wallet_transactions ORDER BY created_at_ms DESC LIMIT ?",
            arrayOf(limit.toString()),
        ).use { c ->
            while (c.moveToNext()) {
                list += WalletTransactionRecord(c.getLong(0), c.getString(1), c.getInt(2), c.getInt(3), c.getLong(4))
            }
        }
        list
    }.getOrDefault(emptyList())

    fun listOwnedUnlocks(): Set<String> = runCatching {
        val set = mutableSetOf<String>()
        readableDatabase.rawQuery("SELECT item_id FROM owned_unlocks", null).use { c ->
            while (c.moveToNext()) set += c.getString(0)
        }
        set
    }.getOrDefault(emptySet())

    fun purchaseUnlock(itemId: String, category: String, label: String, creditsCost: Int, shardsCost: Int = 0): Boolean {
        if (itemId in listOwnedUnlocks()) return false
        if (!applyWalletDelta("Store: $label", -creditsCost, -shardsCost)) return false
        runCatching {
            val cv = ContentValues().apply {
                put("item_id", itemId)
                put("category", category)
                put("unlocked_at_ms", System.currentTimeMillis())
            }
            writableDatabase.insertWithOnConflict("owned_unlocks", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
        }
        return true
    }

    fun listClaimedRewards(): Set<String> = runCatching {
        val set = mutableSetOf<String>()
        readableDatabase.rawQuery("SELECT reward_key FROM claimed_rewards", null).use { c ->
            while (c.moveToNext()) set += c.getString(0)
        }
        set
    }.getOrDefault(emptySet())

    fun claimRewardOnce(rewardKey: String, reason: String, credits: Int, shards: Int, xpBonus: Long = 0L): Boolean {
        if (rewardKey in listClaimedRewards()) return false
        val now = System.currentTimeMillis()
        runCatching {
            val cv = ContentValues().apply {
                put("reward_key", rewardKey)
                put("claimed_at_ms", now)
            }
            val row = writableDatabase.insertWithOnConflict("claimed_rewards", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
            if (row <= 0L) return false
            applyWalletDelta(reason, credits, shards)
            if (xpBonus > 0L) {
                val p = getOrCreateProfile()
                writableDatabase.update(
                    "player_profile",
                    ContentValues().apply {
                        put("total_xp", p.totalXp + xpBonus)
                        put("updated_at_ms", now)
                    },
                    "id = ?",
                    arrayOf("1"),
                )
            }
        }.onFailure {
            return false
        }
        return true
    }

    fun listFriends(): List<FriendRecord> = runCatching {
        val list = mutableListOf<FriendRecord>()
        readableDatabase.rawQuery("SELECT id, callsign, role_tag, status, in_squad FROM friends_squad ORDER BY in_squad DESC, id DESC", null).use { c ->
            while (c.moveToNext()) {
                list += FriendRecord(c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getInt(4) != 0)
            }
        }
        list
    }.getOrDefault(emptyList())

    fun addFriend(callsign: String, roleTag: String = "ASSAULT"): FriendRecord? {
        val clean = callsign.trim().uppercase().take(16).ifBlank { return null }
        val cv = ContentValues().apply {
            put("callsign", clean)
            put("role_tag", roleTag)
            put("status", "LAN READY")
            put("in_squad", 0)
        }
        val id = runCatching { writableDatabase.insert("friends_squad", null, cv) }.getOrDefault(-1L)
        return if (id > 0L) FriendRecord(id, clean, roleTag, "LAN READY", false) else null
    }

    fun toggleSquadMember(id: Long, inSquad: Boolean) {
        runCatching {
            writableDatabase.update(
                "friends_squad",
                ContentValues().apply { put("in_squad", if (inSquad) 1 else 0) },
                "id = ?",
                arrayOf(id.toString()),
            )
        }
    }

    fun removeFriend(id: Long) {
        runCatching { writableDatabase.delete("friends_squad", "id = ?", arrayOf(id.toString())) }
    }

    companion object {
        const val DATABASE_NAME = "armax_local.db"
        const val DATABASE_VERSION = 1
    }
}
