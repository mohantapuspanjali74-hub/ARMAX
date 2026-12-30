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

    private fun ensurePrompt14Tables(db: SQLiteDatabase) {
        // Safe additive column migrations for pre-Prompt-14 installs
        runCatching { db.execSQL("ALTER TABLE wallet_state ADD COLUMN blaster_tokens INTEGER NOT NULL DEFAULT 45") }
        runCatching { db.execSQL("ALTER TABLE wallet_state ADD COLUMN checksum TEXT NOT NULL DEFAULT ''") }
        runCatching { db.execSQL("ALTER TABLE wallet_transactions ADD COLUMN blaster_tokens_delta INTEGER NOT NULL DEFAULT 0") }

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS economy_meta (
                id INTEGER PRIMARY KEY,
                pass_points INTEGER NOT NULL DEFAULT 0,
                login_streak_day INTEGER NOT NULL DEFAULT 0,
                last_login_epoch_day INTEGER NOT NULL DEFAULT -1,
                crates_opened INTEGER NOT NULL DEFAULT 0,
                updated_at_ms INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
        db.execSQL(
            "INSERT OR IGNORE INTO economy_meta (id, pass_points, login_streak_day, last_login_epoch_day, crates_opened, updated_at_ms) VALUES (1, 0, 0, -1, 0, ?)",
            arrayOf(System.currentTimeMillis()),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS weapon_mastery (
                weapon_id TEXT PRIMARY KEY,
                xp INTEGER NOT NULL DEFAULT 0,
                kills INTEGER NOT NULL DEFAULT 0,
                matches INTEGER NOT NULL DEFAULT 0,
                updated_at_ms INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS reward_crates (
                crate_id TEXT PRIMARY KEY,
                quantity INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
        // Grant 1 starter AR Supply Crate on fresh/upgraded DB once via INSERT OR IGNORE
        db.execSQL("INSERT OR IGNORE INTO reward_crates (crate_id, quantity) VALUES ('crate_supply', 1)")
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
        ensurePrompt14Tables(db)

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
            ensurePrompt14Tables(db)
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        ArmaxLogger.w("DB", "Database schema upgrade requested ($oldVersion -> $newVersion)")
        ensureSurvivalStatsTable(db)
        ensurePrompt12Tables(db)
        ensurePrompt14Tables(db)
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

    private fun readWalletInTx(db: SQLiteDatabase): WalletBalanceRecord =
        db.rawQuery(
            "SELECT credits, shards, blaster_tokens, checksum, updated_at_ms FROM wallet_state WHERE id = 1",
            null,
        ).use { c ->
            if (c.moveToFirst()) {
                val coins = c.getInt(0)
                val diamonds = c.getInt(1)
                val tokens = c.getInt(2)
                val checksum = c.getString(3) ?: ""
                val ok = coins >= 0 && diamonds >= 0 && tokens >= 0 &&
                    EconomyValidator.verifyWalletChecksum(coins, diamonds, tokens, checksum)
                WalletBalanceRecord(
                    credits = coins.coerceAtLeast(0),
                    shards = diamonds.coerceAtLeast(0),
                    blasterTokens = tokens.coerceAtLeast(0),
                    checksum = checksum,
                    integrityOk = ok,
                    updatedAtMs = c.getLong(4),
                )
            } else {
                WalletBalanceRecord()
            }
        }

    private fun applyWalletDeltaInTx(
        db: SQLiteDatabase,
        reason: String,
        arCoinsDelta: Int,
        diamondsDelta: Int,
        blasterTokensDelta: Int,
        now: Long = System.currentTimeMillis(),
    ): Boolean {
        val current = readWalletInTx(db)
        if (!current.integrityOk) {
            ArmaxLogger.w("DB", "Wallet integrity check failed prior to '$reason'; refusing mutation to prevent corruption/duplication.")
            return false
        }
        val next = EconomyValidator.applyDelta3(
            current.arCoins,
            current.diamonds,
            current.blasterTokens,
            arCoinsDelta,
            diamondsDelta,
            blasterTokensDelta,
        ) ?: return false
        val newChecksum = EconomyValidator.computeWalletChecksum(next.arCoins, next.diamonds, next.blasterTokens)
        val cv = ContentValues().apply {
            put("id", 1)
            put("credits", next.arCoins)
            put("shards", next.diamonds)
            put("blaster_tokens", next.blasterTokens)
            put("checksum", newChecksum)
            put("updated_at_ms", now)
        }
        db.insertWithOnConflict("wallet_state", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        val tx = ContentValues().apply {
            put("reason", reason.take(64))
            put("credits_delta", arCoinsDelta)
            put("shards_delta", diamondsDelta)
            put("blaster_tokens_delta", blasterTokensDelta)
            put("created_at_ms", now)
        }
        db.insert("wallet_transactions", null, tx)
        return true
    }

    private fun addCrateInTx(db: SQLiteDatabase, crateId: String, count: Int) {
        if (count <= 0) return
        val existing = db.rawQuery("SELECT quantity FROM reward_crates WHERE crate_id = ?", arrayOf(crateId)).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }
        val cv = ContentValues().apply {
            put("crate_id", crateId)
            put("quantity", (existing + count).coerceAtLeast(0))
        }
        db.insertWithOnConflict("reward_crates", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun addPassPointsAndXpInTx(db: SQLiteDatabase, xpDelta: Long, passPointsDelta: Int, now: Long) {
        if (xpDelta > 0L) {
            val curXp = db.rawQuery("SELECT total_xp FROM player_profile WHERE id = 1", null).use { c ->
                if (c.moveToFirst()) c.getLong(0) else 0L
            }
            db.update(
                "player_profile",
                ContentValues().apply {
                    put("total_xp", (curXp + xpDelta).coerceAtLeast(0L))
                    put("updated_at_ms", now)
                },
                "id = ?",
                arrayOf("1"),
            )
        }
        if (passPointsDelta > 0) {
            val curPp = db.rawQuery("SELECT pass_points FROM economy_meta WHERE id = 1", null).use { c ->
                if (c.moveToFirst()) c.getLong(0) else 0L
            }
            db.update(
                "economy_meta",
                ContentValues().apply {
                    put("pass_points", (curPp + passPointsDelta).coerceAtLeast(0L))
                    put("updated_at_ms", now)
                },
                "id = ?",
                arrayOf("1"),
            )
        }
    }

    fun getWalletBalance(): WalletBalanceRecord = runCatching {
        readWalletInTx(readableDatabase)
    }.getOrDefault(WalletBalanceRecord())

    fun applyWalletDelta(reason: String, creditsDelta: Int, shardsDelta: Int): Boolean =
        applyWalletDelta3(reason, creditsDelta, shardsDelta, 0)

    fun applyWalletDelta3(reason: String, arCoinsDelta: Int, diamondsDelta: Int, blasterTokensDelta: Int): Boolean {
        val db = writableDatabase
        db.beginTransaction()
        return try {
            val ok = applyWalletDeltaInTx(db, reason, arCoinsDelta, diamondsDelta, blasterTokensDelta)
            if (ok) db.setTransactionSuccessful()
            ok
        } catch (t: Throwable) {
            ArmaxLogger.e("DB", "Transactional wallet delta failed", t)
            false
        } finally {
            db.endTransaction()
        }
    }

    fun recentTransactions(limit: Int = 25): List<WalletTransactionRecord> = runCatching {
        val list = mutableListOf<WalletTransactionRecord>()
        readableDatabase.rawQuery(
            "SELECT id, reason, credits_delta, shards_delta, blaster_tokens_delta, created_at_ms FROM wallet_transactions ORDER BY created_at_ms DESC, id DESC LIMIT ?",
            arrayOf(limit.toString()),
        ).use { c ->
            while (c.moveToNext()) {
                list += WalletTransactionRecord(c.getLong(0), c.getString(1), c.getInt(2), c.getInt(3), c.getInt(4), c.getLong(5))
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

    fun purchaseUnlock(itemId: String, category: String, label: String, creditsCost: Int, shardsCost: Int = 0): Boolean =
        purchaseUnlock3(itemId, category, label, creditsCost, shardsCost, 0, null)

    fun purchaseUnlock3(
        itemId: String,
        category: String,
        label: String,
        arCoinsCost: Int,
        diamondsCost: Int = 0,
        blasterTokensCost: Int = 0,
        grantsCrate: com.promyth74.armax.core.common.RewardCrateType? = null,
    ): Boolean {
        if (!EconomyValidator.areValidCosts(arCoinsCost, diamondsCost, blasterTokensCost)) return false
        val db = writableDatabase
        db.beginTransaction()
        return try {
            val isConsumableCrate = grantsCrate != null
            if (!isConsumableCrate) {
                val alreadyOwned = db.rawQuery("SELECT 1 FROM owned_unlocks WHERE item_id = ?", arrayOf(itemId)).use { it.moveToFirst() }
                if (alreadyOwned) return false
            }
            if (!applyWalletDeltaInTx(db, "Store: $label", -arCoinsCost, -diamondsCost, -blasterTokensCost)) {
                return false
            }
            if (isConsumableCrate) {
                addCrateInTx(db, grantsCrate!!.id, 1)
            } else {
                val cv = ContentValues().apply {
                    put("item_id", itemId)
                    put("category", category)
                    put("unlocked_at_ms", System.currentTimeMillis())
                }
                val row = db.insertWithOnConflict("owned_unlocks", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
                if (row <= 0L) return false
            }
            db.setTransactionSuccessful()
            true
        } catch (t: Throwable) {
            ArmaxLogger.e("DB", "Transactional store purchase failed for $itemId", t)
            false
        } finally {
            db.endTransaction()
        }
    }

    fun listClaimedRewards(): Set<String> = runCatching {
        val set = mutableSetOf<String>()
        readableDatabase.rawQuery("SELECT reward_key FROM claimed_rewards", null).use { c ->
            while (c.moveToNext()) set += c.getString(0)
        }
        set
    }.getOrDefault(emptySet())

    fun claimRewardOnce(rewardKey: String, reason: String, credits: Int, shards: Int, xpBonus: Long = 0L): Boolean =
        claimRewardBundleOnce(
            rewardKey = rewardKey,
            reason = reason,
            bundle = com.promyth74.armax.core.common.CurrencyBundle(arCoins = credits, diamonds = shards, xp = xpBonus),
        )

    fun claimRewardBundleOnce(
        rewardKey: String,
        reason: String,
        bundle: com.promyth74.armax.core.common.CurrencyBundle,
        exclusiveUnlockId: String? = null,
    ): Boolean {
        if (rewardKey.isBlank() || !bundle.isNonNegative()) return false
        val now = System.currentTimeMillis()
        val db = writableDatabase
        db.beginTransaction()
        return try {
            val cv = ContentValues().apply {
                put("reward_key", rewardKey)
                put("claimed_at_ms", now)
            }
            val row = db.insertWithOnConflict("claimed_rewards", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
            if (row <= 0L) return false
            if (bundle.arCoins != 0 || bundle.diamonds != 0 || bundle.blasterTokens != 0) {
                if (!applyWalletDeltaInTx(db, reason, bundle.arCoins, bundle.diamonds, bundle.blasterTokens, now)) {
                    return false
                }
            }
            addPassPointsAndXpInTx(db, bundle.xp, bundle.passPoints, now)
            if (bundle.crateType != null && bundle.crateCount > 0) {
                addCrateInTx(db, bundle.crateType!!.id, bundle.crateCount)
            }
            if (!exclusiveUnlockId.isNullOrBlank()) {
                db.insertWithOnConflict(
                    "owned_unlocks",
                    null,
                    ContentValues().apply {
                        put("item_id", exclusiveUnlockId)
                        put("category", "PASS_EXCLUSIVE")
                        put("unlocked_at_ms", now)
                    },
                    SQLiteDatabase.CONFLICT_IGNORE,
                )
            }
            db.setTransactionSuccessful()
            true
        } catch (t: Throwable) {
            ArmaxLogger.e("DB", "Transactional reward claim failed for $rewardKey", t)
            false
        } finally {
            db.endTransaction()
        }
    }

    fun getEconomyMeta(): EconomyMetaRecord = runCatching {
        readableDatabase.rawQuery(
            "SELECT pass_points, login_streak_day, last_login_epoch_day, crates_opened, updated_at_ms FROM economy_meta WHERE id = 1",
            null,
        ).use { c ->
            if (c.moveToFirst()) {
                EconomyMetaRecord(c.getLong(0), c.getInt(1), c.getLong(2), c.getInt(3), c.getLong(4))
            } else EconomyMetaRecord()
        }
    }.getOrDefault(EconomyMetaRecord())

    fun claimDailyLoginReward(nowMs: Long = System.currentTimeMillis()): com.promyth74.armax.core.common.DailyLoginDay? {
        val today = EconomyValidator.currentEpochDay(nowMs)
        val db = writableDatabase
        db.beginTransaction()
        return try {
            val meta = db.rawQuery(
                "SELECT login_streak_day, last_login_epoch_day FROM economy_meta WHERE id = 1",
                null,
            ).use { c -> if (c.moveToFirst()) c.getInt(0) to c.getLong(1) else 0 to -1L }
            val (prevDay, lastEpoch) = meta
            if (lastEpoch == today) return null // Already claimed today
            val nextDay = if (lastEpoch == today - 1L) (prevDay % 7) + 1 else 1
            val dayDef = com.promyth74.armax.core.common.EconomyCatalog.dailyLoginStreak.first { it.day == nextDay }
            val key = "login_${EconomyValidator.dailyBucketKey(nowMs)}"
            val inserted = db.insertWithOnConflict(
                "claimed_rewards",
                null,
                ContentValues().apply {
                    put("reward_key", key)
                    put("claimed_at_ms", nowMs)
                },
                SQLiteDatabase.CONFLICT_IGNORE,
            )
            if (inserted <= 0L) return null
            if (!applyWalletDeltaInTx(db, "Login Day $nextDay", dayDef.reward.arCoins, dayDef.reward.diamonds, dayDef.reward.blasterTokens, nowMs)) {
                return null
            }
            addPassPointsAndXpInTx(db, dayDef.reward.xp, dayDef.reward.passPoints, nowMs)
            if (dayDef.reward.crateType != null && dayDef.reward.crateCount > 0) {
                addCrateInTx(db, dayDef.reward.crateType!!.id, dayDef.reward.crateCount)
            }
            db.update(
                "economy_meta",
                ContentValues().apply {
                    put("login_streak_day", nextDay)
                    put("last_login_epoch_day", today)
                    put("updated_at_ms", nowMs)
                },
                "id = ?",
                arrayOf("1"),
            )
            db.setTransactionSuccessful()
            dayDef
        } catch (t: Throwable) {
            ArmaxLogger.e("DB", "Daily login reward claim failed", t)
            null
        } finally {
            db.endTransaction()
        }
    }

    fun listCrateBalances(): Map<String, Int> = runCatching {
        val map = mutableMapOf<String, Int>()
        readableDatabase.rawQuery("SELECT crate_id, quantity FROM reward_crates", null).use { c ->
            while (c.moveToNext()) map[c.getString(0)] = c.getInt(1).coerceAtLeast(0)
        }
        map
    }.getOrDefault(emptyMap())

    fun openCrateTransaction(crateType: com.promyth74.armax.core.common.RewardCrateType): com.promyth74.armax.core.common.CrateDropOutcome? {
        val now = System.currentTimeMillis()
        val db = writableDatabase
        db.beginTransaction()
        return try {
            val qty = db.rawQuery("SELECT quantity FROM reward_crates WHERE crate_id = ?", arrayOf(crateType.id)).use { c ->
                if (c.moveToFirst()) c.getInt(0) else 0
            }
            if (qty <= 0) return null
            val owned = mutableSetOf<String>()
            db.rawQuery("SELECT item_id FROM owned_unlocks", null).use { c ->
                while (c.moveToNext()) owned += c.getString(0)
            }
            val openedCount = db.rawQuery("SELECT crates_opened FROM economy_meta WHERE id = 1", null).use { c ->
                if (c.moveToFirst()) c.getInt(0) else 0
            }
            val outcome = com.promyth74.armax.core.common.EconomyCatalog.deterministicCrateDrop(
                crateType = crateType,
                rollSeed = now + openedCount * 97L,
                ownedItems = owned,
            )
            db.update(
                "reward_crates",
                ContentValues().apply { put("quantity", qty - 1) },
                "crate_id = ?",
                arrayOf(crateType.id),
            )
            if (!applyWalletDeltaInTx(db, "Crate: ${crateType.label}", outcome.arCoins, outcome.diamonds, outcome.blasterTokens, now)) {
                return null
            }
            if (outcome.unlockedItemId != null) {
                db.insertWithOnConflict(
                    "owned_unlocks",
                    null,
                    ContentValues().apply {
                        put("item_id", outcome.unlockedItemId!!)
                        put("category", "CRATE_DROP")
                        put("unlocked_at_ms", now)
                    },
                    SQLiteDatabase.CONFLICT_IGNORE,
                )
            }
            db.update(
                "economy_meta",
                ContentValues().apply {
                    put("crates_opened", openedCount + 1)
                    put("updated_at_ms", now)
                },
                "id = ?",
                arrayOf("1"),
            )
            db.setTransactionSuccessful()
            outcome
        } catch (t: Throwable) {
            ArmaxLogger.e("DB", "Transactional crate open failed", t)
            null
        } finally {
            db.endTransaction()
        }
    }

    fun listWeaponMastery(): List<WeaponMasteryRecord> = runCatching {
        val list = mutableListOf<WeaponMasteryRecord>()
        readableDatabase.rawQuery(
            "SELECT weapon_id, xp, kills, matches, updated_at_ms FROM weapon_mastery ORDER BY xp DESC",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                list += WeaponMasteryRecord(c.getString(0), c.getLong(1), c.getInt(2), c.getInt(3), c.getLong(4))
            }
        }
        list
    }.getOrDefault(emptyList())

    fun recordWeaponMatchMastery(weaponId: String, killsDelta: Int, xpDelta: Long) {
        if (weaponId.isBlank()) return
        val now = System.currentTimeMillis()
        val db = writableDatabase
        db.beginTransaction()
        try {
            val cur = db.rawQuery(
                "SELECT xp, kills, matches FROM weapon_mastery WHERE weapon_id = ?",
                arrayOf(weaponId),
            ).use { c ->
                if (c.moveToFirst()) Triple(c.getLong(0), c.getInt(1), c.getInt(2)) else Triple(0L, 0, 0)
            }
            val cv = ContentValues().apply {
                put("weapon_id", weaponId)
                put("xp", (cur.first + xpDelta.coerceAtLeast(0L)).coerceAtLeast(0L))
                put("kills", (cur.second + killsDelta.coerceAtLeast(0)).coerceAtLeast(0))
                put("matches", cur.third + 1)
                put("updated_at_ms", now)
            }
            db.insertWithOnConflict("weapon_mastery", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            addPassPointsAndXpInTx(db, 0L, (20 + killsDelta * 5).coerceAtLeast(10), now)
            db.setTransactionSuccessful()
        } catch (t: Throwable) {
            ArmaxLogger.e("DB", "Failed updating weapon mastery for $weaponId", t)
        } finally {
            db.endTransaction()
        }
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

    fun exportBackupJson(): String {
        val profile = getOrCreateProfile()
        val survival = getSurvivalStats()
        val wallet = getWalletBalance()
        val meta = getEconomyMeta()
        val loadouts = listLoadoutPresets()
        val mastery = listWeaponMastery()
        val crates = listCrateBalances()
        val unlocks = listOwnedUnlocks().toList()
        val claimed = listClaimedRewards().toList()
        val payload = SaveBackupPayload(
            version = 1,
            exportedAtMs = System.currentTimeMillis(),
            callsign = profile.callsign,
            totalXp = profile.totalXp,
            matchesPlayed = profile.matchesPlayed,
            wins = profile.wins,
            kills = profile.kills,
            bestSoloWave = profile.bestSoloWave,
            arCoins = wallet.arCoins,
            diamonds = wallet.diamonds,
            blasterTokens = wallet.blasterTokens,
            passPoints = meta.passPoints,
            loginStreakDay = meta.loginStreakDay,
            lastLoginEpochDay = meta.lastLoginEpochDay,
            cratesOpened = meta.cratesOpened,
            medsUsed = survival.medsUsed,
            revivesCompleted = survival.revivesCompleted,
            recallsUsed = survival.recallsUsed,
            cratesLooted = survival.cratesLooted,
            ownedUnlocks = unlocks,
            claimedRewards = claimed,
            crateBalances = crates,
            weaponMasteryXp = mastery.associate { it.weaponId to it.xp },
            weaponMasteryKills = mastery.associate { it.weaponId to it.kills },
            savedBuildCount = loadouts.size,
        )
        val body = json.encodeToString(payload)
        val checksum = EconomyValidator.computeWalletChecksum(
            payload.arCoins + payload.totalXp.toInt(),
            payload.diamonds + payload.kills,
            payload.blasterTokens + payload.ownedUnlocks.size,
        )
        return json.encodeToString(SignedSaveBackup(body, checksum))
    }

    fun restoreBackupJson(rawJson: String): Boolean {
        if (rawJson.isBlank() || rawJson.length > 2_000_000) return false
        val signed = runCatching { json.decodeFromString<SignedSaveBackup>(rawJson) }.getOrNull() ?: return false
        val payload = runCatching { json.decodeFromString<SaveBackupPayload>(signed.payloadJson) }.getOrNull() ?: return false
        val expectedSum = EconomyValidator.computeWalletChecksum(
            payload.arCoins + payload.totalXp.toInt(),
            payload.diamonds + payload.kills,
            payload.blasterTokens + payload.ownedUnlocks.size,
        )
        if (expectedSum != signed.checksum) {
            ArmaxLogger.w("BACKUP", "Rejected backup restore: checksum mismatch (corrupted or tampered file).")
            return false
        }
        if (payload.arCoins < 0 || payload.diamonds < 0 || payload.blasterTokens < 0 || payload.totalXp < 0L) {
            return false
        }
        val now = System.currentTimeMillis()
        val db = writableDatabase
        db.beginTransaction()
        return try {
            db.update(
                "player_profile",
                ContentValues().apply {
                    put("callsign", payload.callsign.trim().take(16).ifBlank { "MYTH_OP" })
                    put("total_xp", payload.totalXp.coerceAtLeast(0L))
                    put("matches_played", payload.matchesPlayed.coerceAtLeast(0))
                    put("wins", payload.wins.coerceAtLeast(0))
                    put("kills", payload.kills.coerceAtLeast(0))
                    put("best_solo_wave", payload.bestSoloWave.coerceAtLeast(0))
                    put("updated_at_ms", now)
                },
                "id = ?",
                arrayOf("1"),
            )
            val walletSum = EconomyValidator.computeWalletChecksum(payload.arCoins, payload.diamonds, payload.blasterTokens)
            db.insertWithOnConflict(
                "wallet_state",
                null,
                ContentValues().apply {
                    put("id", 1)
                    put("credits", payload.arCoins.coerceIn(0, EconomyValidator.MAX_BALANCE))
                    put("shards", payload.diamonds.coerceIn(0, EconomyValidator.MAX_BALANCE))
                    put("blaster_tokens", payload.blasterTokens.coerceIn(0, EconomyValidator.MAX_BALANCE))
                    put("checksum", walletSum)
                    put("updated_at_ms", now)
                },
                SQLiteDatabase.CONFLICT_REPLACE,
            )
            db.insertWithOnConflict(
                "economy_meta",
                null,
                ContentValues().apply {
                    put("id", 1)
                    put("pass_points", payload.passPoints.coerceAtLeast(0L))
                    put("login_streak_day", payload.loginStreakDay.coerceIn(0, 7))
                    put("last_login_epoch_day", payload.lastLoginEpochDay)
                    put("crates_opened", payload.cratesOpened.coerceAtLeast(0))
                    put("updated_at_ms", now)
                },
                SQLiteDatabase.CONFLICT_REPLACE,
            )
            db.insertWithOnConflict(
                "survival_stats",
                null,
                ContentValues().apply {
                    put("id", 1)
                    put("meds_used", payload.medsUsed.coerceAtLeast(0))
                    put("revives_completed", payload.revivesCompleted.coerceAtLeast(0))
                    put("recalls_used", payload.recallsUsed.coerceAtLeast(0))
                    put("crates_looted", payload.cratesLooted.coerceAtLeast(0))
                    put("updated_at_ms", now)
                },
                SQLiteDatabase.CONFLICT_REPLACE,
            )
            payload.ownedUnlocks.forEach { itemId ->
                db.insertWithOnConflict(
                    "owned_unlocks",
                    null,
                    ContentValues().apply {
                        put("item_id", itemId)
                        put("category", "RESTORED")
                        put("unlocked_at_ms", now)
                    },
                    SQLiteDatabase.CONFLICT_IGNORE,
                )
            }
            payload.claimedRewards.forEach { key ->
                db.insertWithOnConflict(
                    "claimed_rewards",
                    null,
                    ContentValues().apply {
                        put("reward_key", key)
                        put("claimed_at_ms", now)
                    },
                    SQLiteDatabase.CONFLICT_IGNORE,
                )
            }
            payload.crateBalances.forEach { (crateId, qty) ->
                db.insertWithOnConflict(
                    "reward_crates",
                    null,
                    ContentValues().apply {
                        put("crate_id", crateId)
                        put("quantity", qty.coerceAtLeast(0))
                    },
                    SQLiteDatabase.CONFLICT_REPLACE,
                )
            }
            payload.weaponMasteryXp.forEach { (wid, xp) ->
                db.insertWithOnConflict(
                    "weapon_mastery",
                    null,
                    ContentValues().apply {
                        put("weapon_id", wid)
                        put("xp", xp.coerceAtLeast(0L))
                        put("kills", (payload.weaponMasteryKills[wid] ?: 0).coerceAtLeast(0))
                        put("matches", 1)
                        put("updated_at_ms", now)
                    },
                    SQLiteDatabase.CONFLICT_REPLACE,
                )
            }
            db.setTransactionSuccessful()
            ArmaxLogger.i("BACKUP", "Restored verified offline save backup (${payload.callsign}, Lv.${XpProgression.levelForXp(payload.totalXp)})")
            true
        } catch (t: Throwable) {
            ArmaxLogger.e("BACKUP", "Backup restore transaction failed", t)
            false
        } finally {
            db.endTransaction()
        }
    }

    companion object {
        const val DATABASE_NAME = "armax_local.db"
        const val DATABASE_VERSION = 1
    }
}

@kotlinx.serialization.Serializable
data class SaveBackupPayload(
    val version: Int = 1,
    val exportedAtMs: Long = 0L,
    val callsign: String = "MYTH_OP",
    val totalXp: Long = 0L,
    val matchesPlayed: Int = 0,
    val wins: Int = 0,
    val kills: Int = 0,
    val bestSoloWave: Int = 0,
    val arCoins: Int = 0,
    val diamonds: Int = 0,
    val blasterTokens: Int = 0,
    val passPoints: Long = 0L,
    val loginStreakDay: Int = 0,
    val lastLoginEpochDay: Long = -1L,
    val cratesOpened: Int = 0,
    val medsUsed: Int = 0,
    val revivesCompleted: Int = 0,
    val recallsUsed: Int = 0,
    val cratesLooted: Int = 0,
    val ownedUnlocks: List<String> = emptyList(),
    val claimedRewards: List<String> = emptyList(),
    val crateBalances: Map<String, Int> = emptyMap(),
    val weaponMasteryXp: Map<String, Long> = emptyMap(),
    val weaponMasteryKills: Map<String, Int> = emptyMap(),
    val savedBuildCount: Int = 0,
)

@kotlinx.serialization.Serializable
data class SignedSaveBackup(
    val payloadJson: String,
    val checksum: String,
)
