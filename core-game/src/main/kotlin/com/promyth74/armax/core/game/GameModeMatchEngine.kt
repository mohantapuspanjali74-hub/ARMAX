package com.promyth74.armax.core.game

import com.promyth74.armax.core.common.GameMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class MatchLifecyclePhase(val label: String) {
    WAITING_LOBBY("WAITING"),
    COUNTDOWN("STARTING"),
    DROP_PHASE("DROP IN"),
    ACTIVE("LIVE"),
    SPECTATING("SPECTATING"),
    FINISHED("COMPLETE"),
}

enum class EnemyKind(val label: String, val isBoss: Boolean = false) {
    BOT("AI BOT"),
    ZOMBIE_SHAMBLER("WALKER"),
    ZOMBIE_RUNNER("RUNNER"),
    ZOMBIE_BRUTE("BRUTE"),
    ZOMBIE_BOSS("JUGGERNAUT", isBoss = true),
    DRONE_SCOUT("SCOUT DRONE"),
    DRONE_STRAFER("STRAFER"),
    DRONE_INTERCEPTOR("INTERCEPTOR"),
    DRONE_BOSS("VALKYRIE", isBoss = true),
}

enum class EnemyAnimState {
    SPAWNING,
    WALK,
    RUN,
    HOVER,
    ATTACK,
    STAGGER,
    DEAD,
}

enum class DronePattern {
    HOVER_BOB,
    SINE_STRAFE,
    ORBIT_CIRCLE,
    DIVE_TRACK,
}

data class MatchEnemyEntity(
    val id: String,
    val name: String,
    val kind: EnemyKind,
    val team: TeamSide,
    val bearingDeg: Float,
    val elevationDeg: Float,
    val hp: Int,
    val maxHp: Int,
    val alive: Boolean = true,
    val weaponId: String = "arx_vector",
    val dronePattern: DronePattern? = null,
    val animState: EnemyAnimState = EnemyAnimState.SPAWNING,
    val spawnTimerSec: Float = 0.8f,
    val attackCooldownSec: Float = 1.5f,
    val speedDegPerSec: Float = 12f,
    val phaseOffsetRad: Float = 0f,
    val kills: Int = 0,
    val deaths: Int = 0,
    val score: Int = 0,
    val ammoInMag: Int = 30,
    val damagePerAttack: Int = 10,
)

data class MatchLootPickup(
    val id: String,
    val kind: String, // AMMO, ARMOR, MEDKIT, BANDAGE, ENERGY_CELL
    val label: String,
    val amount: Int,
    val bearingDeg: Float,
    val claimed: Boolean = false,
)

data class ScoreboardRow(
    val entityId: String,
    val name: String,
    val team: TeamSide,
    val kills: Int,
    val deaths: Int,
    val score: Int,
    val alive: Boolean,
    val isPlayer: Boolean,
    val isMvp: Boolean = false,
)

data class MatchRewardsSummary(
    val outcomeLabel: String,
    val xpEarned: Int,
    val creditsEarned: Int,
    val waveReached: Int,
    val totalKills: Int,
    val mvpName: String,
    val newHighScore: Boolean,
)

data class MatchKillFeedEntry(
    val id: Long,
    val text: String,
    val isCrit: Boolean,
    val createdAtMs: Long,
)

/**
 * Unified, genuinely playable simulation engine driving ALL 7 ARMAX game modes:
 * 1) Free For All, 2) Team Deathmatch, 3) Battle Royale (Solo/Duo/Squad),
 * 4) Solo Survival, 5) Zombie Survival, 6) Drone Combat, 7) Private Custom Match.
 */
class GameModeMatchEngine(
    val selectedMode: GameMode,
    val rules: CustomMatchRules = CustomMatchRules.defaultsFor(selectedMode),
    val map: ArenaMapDefinition = MapCatalog.byId(rules.mapId),
    val playerCallsign: String = "MYTH_OP",
    val playerWeaponId: String = "arx_vector",
    private val previousHighScore: Int = 0,
) {
    val effectiveMode: GameMode = if (selectedMode == GameMode.CUSTOM_LAN) rules.baseMode else selectedMode

    var phase: MatchLifecyclePhase = MatchLifecyclePhase.WAITING_LOBBY
        private set
    var countdownSec: Float = 0f
        private set
    var dropPhaseSec: Float = 0f
        private set
    var remainingSec: Float = rules.durationSec.toFloat()
        private set
    var elapsedSec: Float = 0f
        private set

    var waveNumber: Int = 1
        private set
    val inventory: PlayerInventoryController = PlayerInventoryController(playerWeaponId)
    val survivalRules: ModeSurvivalRules = ModeSurvivalRules.forMode(effectiveMode, rules.brFormat)

    var playerHp: Int = rules.startingHealth.coerceIn(50, 300)
        private set
    var playerMaxHp: Int = rules.startingHealth.coerceIn(50, 300)
        private set
    var playerArmor: Int = rules.startingArmor.coerceIn(0, 150)
        private set
    var playerShield: Int = 25
        private set
    var playerMaxShield: Int = 50
        private set
    var playerBoost: Int = 0
        private set
    var playerLifeState: LifeState = LifeState.ALIVE
        private set
    var playerBleedOutSec: Float = 0f
        private set
    var playerAlive: Boolean = true
        private set
    var playerKills: Int = 0
        private set
    var playerDeaths: Int = 0
        private set
    var playerScore: Int = 0
        private set
    val playerMedkits: Int get() = inventory.countOf(HealItem.MEDKIT)
    val playerBandages: Int get() = inventory.countOf(HealItem.BANDAGE)
    val playerDowned: Boolean get() = playerLifeState == LifeState.DBNO
    val totalCratesLooted: Int get() = inventory.cratesLootedCount
    val totalMedsUsed: Int get() = inventory.medsUsedCount
    var revivesCompleted: Int = 0
        private set
    var recallsUsed: Int = 0
        private set
    var activeRevive: ReviveSession? = null
        private set
    var playerRespawnRemainingSec: Float = 0f
        private set
    var playerTeam: TeamSide = TeamSide.RED
        private set

    var redTeamScore: Int = 0
        private set
    var blueTeamScore: Int = 0
        private set

    var safeZonePhase: Int = 0
        private set
    var safeZoneRadiusNorm: Float = 1.0f
        private set
    var safeZoneActive: Boolean = rules.safeZoneEnabled || effectiveMode == GameMode.BATTLE_ROYALE
        private set

    var spectatingTargetId: String? = null
        private set
    var rewards: MatchRewardsSummary? = null
        private set

    private val _enemies = mutableListOf<MatchEnemyEntity>()
    val enemies: List<MatchEnemyEntity> get() = _enemies

    private val _loot = mutableListOf<MatchLootPickup>()
    val loot: List<MatchLootPickup> get() = _loot

    private val _worldCrates = mutableListOf<WorldLootCrate>()
    val worldCrates: List<WorldLootCrate> get() = _worldCrates

    private val _recallStations = mutableListOf<RecallStation>()
    val recallStations: List<RecallStation> get() = _recallStations

    private val _killFeed = mutableListOf<MatchKillFeedEntry>()
    val killFeed: List<MatchKillFeedEntry> get() = _killFeed

    private var feedSeq = 1L
    private var lastZoneTickSec = 0f
    private var lastBoostTickSec = 0f
    private var reviveGraceSec = 0f
    private var enemySeq = 1
    private var crateSeq = 1
    private val survivalMachine = SurvivalStateMachine(
        baseBleedOutSec = survivalRules.bleedOutSec,
        reviveHoldSec = survivalRules.reviveHoldSec,
        squadAliveOnKnock = survivalRules.enableDbno,
    )

    val allowedWeapons: List<WeaponDefinition>
        get() = WeaponCatalog.weapons.filter { rules.weaponRestriction.isAllowed(it) }.ifEmpty { WeaponCatalog.weapons }

    fun currentVitals(): PlayerVitalState = PlayerVitalState(
        health = playerHp,
        maxHealth = playerMaxHp,
        armor = playerArmor,
        maxArmor = 100,
        shield = playerShield,
        maxShield = playerMaxShield,
        boost = playerBoost,
        lifeState = playerLifeState,
        bleedOutRemainingSec = playerBleedOutSec,
        recallAvailable = inventory.equipment.recallBeacons > 0 || _recallStations.any { it.isReady },
    )

    fun startFromLobby(skipCountdown: Boolean = false) {
        _enemies.clear()
        _loot.clear()
        _worldCrates.clear()
        _recallStations.clear()
        _killFeed.clear()
        inventory.reset(playerWeaponId)
        rewards = null
        elapsedSec = 0f
        lastZoneTickSec = 0f
        lastBoostTickSec = 0f
        reviveGraceSec = 0f
        crateSeq = 1
        remainingSec = rules.durationSec.toFloat()
        waveNumber = 1
        playerHp = playerMaxHp
        playerArmor = rules.startingArmor.coerceIn(0, 150)
        playerShield = 25
        playerBoost = 0
        playerLifeState = LifeState.ALIVE
        playerBleedOutSec = 0f
        playerAlive = true
        playerKills = 0
        playerDeaths = 0
        playerScore = 0
        revivesCompleted = 0
        recallsUsed = 0
        activeRevive = null
        playerRespawnRemainingSec = 0f
        redTeamScore = 0
        blueTeamScore = 0
        safeZonePhase = 0
        safeZoneRadiusNorm = 1.0f
        spectatingTargetId = null

        seedMapLoot()
        seedWorldCratesAndRecallStations()
        spawnWaveOrRoster(wave = 1)

        phase = when {
            skipCountdown -> if (effectiveMode == GameMode.BATTLE_ROYALE) MatchLifecyclePhase.DROP_PHASE else MatchLifecyclePhase.ACTIVE
            else -> MatchLifecyclePhase.COUNTDOWN
        }
        countdownSec = if (skipCountdown) 0f else 3.0f
        dropPhaseSec = if (effectiveMode == GameMode.BATTLE_ROYALE) 4.0f else 0f
    }

    private fun seedWorldCratesAndRecallStations() {
        val crateCount = if (effectiveMode == GameMode.BATTLE_ROYALE) 6 else 3
        for (i in 0 until crateCount) {
            val bearing = -65f + i * (130f / (crateCount - 1).coerceAtLeast(1))
            val seed = if (i == crateCount - 1) 9 else (i * 2 + 1)
            _worldCrates.add(PlayerInventoryController.generateBattleRoyaleCrate("crate_${crateSeq++}", bearing, seed))
        }
        if (survivalRules.enableRecallStations) {
            _recallStations.add(RecallStation("rc_alpha", "Alpha Recall Tower", cooldownRemainingSec = 0f, chargesRemaining = 2))
            _recallStations.add(RecallStation("rc_bravo", "Bravo Recall Beacon", cooldownRemainingSec = 0f, chargesRemaining = 1))
        }
    }

    private fun seedMapLoot() {
        val kinds = listOf(
            Triple("MEDKIT", "Medical Kit +100 HP", 100),
            Triple("FIRST_AID", "First-Aid Kit +75 HP", 75),
            Triple("BANDAGE", "Bandage +15 HP", 15),
            Triple("SHIELD", "Shield Cell +35 SHD", 35),
            Triple("ARMOR", "Armor +40", 40),
            Triple("ENERGY", "Energy Drink +40 BST", 40),
            Triple("AMMO", "Ammo Pack", 1),
        )
        map.lootPoints.take(if (effectiveMode == GameMode.BATTLE_ROYALE) 10 else 4).forEachIndexed { idx, _ ->
            val (k, lbl, amt) = kinds[idx % kinds.size]
            _loot.add(
                MatchLootPickup(
                    id = "loot_${idx + 1}",
                    kind = k,
                    label = lbl,
                    amount = amt,
                    bearingDeg = -70f + idx * (140f / 6f),
                ),
            )
        }
    }

    private fun spawnWaveOrRoster(wave: Int) {
        val diff = rules.botDifficulty
        val pool = allowedWeapons
        when (effectiveMode) {
            GameMode.FREE_FOR_ALL -> {
                val count = rules.botCount.coerceIn(1, (rules.maxPlayers - 1).coerceAtLeast(1))
                for (i in 0 until count) {
                    val w = pool[i % pool.size]
                    _enemies.add(
                        MatchEnemyEntity(
                            id = "bot_${enemySeq++}",
                            name = "OP-${i + 1}",
                            kind = EnemyKind.BOT,
                            team = TeamSide.NONE,
                            bearingDeg = -60f + i * (120f / count.coerceAtLeast(1)),
                            elevationDeg = 0f,
                            hp = (100 * diff.hpScale).roundToInt(),
                            maxHp = (100 * diff.hpScale).roundToInt(),
                            weaponId = w.id,
                            ammoInMag = w.baseStats.magCapacity,
                            speedDegPerSec = diff.moveSpeedDegPerSec,
                            phaseOffsetRad = i * 1.1f,
                            damagePerAttack = (w.baseStats.damage * diff.damageScale * 0.45f).roundToInt().coerceAtLeast(4),
                        ),
                    )
                }
            }

            GameMode.TEAM_DEATHMATCH -> {
                val totalBots = rules.botCount.coerceIn(1, (rules.maxPlayers - 1).coerceAtLeast(1))
                for (i in 0 until totalBots) {
                    // Balance teams counting player on RED
                    val redCount = 1 + _enemies.count { it.team == TeamSide.RED }
                    val blueCount = _enemies.count { it.team == TeamSide.BLUE }
                    val team = if (blueCount < redCount) TeamSide.BLUE else TeamSide.RED
                    val w = pool[i % pool.size]
                    _enemies.add(
                        MatchEnemyEntity(
                            id = "tdm_${enemySeq++}",
                            name = "${team.label}-${i + 1}",
                            kind = EnemyKind.BOT,
                            team = team,
                            bearingDeg = if (team == TeamSide.BLUE) -50f + i * 28f else 55f - i * 18f,
                            elevationDeg = 0f,
                            hp = (100 * diff.hpScale).roundToInt(),
                            maxHp = (100 * diff.hpScale).roundToInt(),
                            weaponId = w.id,
                            ammoInMag = w.baseStats.magCapacity,
                            speedDegPerSec = diff.moveSpeedDegPerSec,
                            phaseOffsetRad = i * 0.9f,
                            damagePerAttack = (w.baseStats.damage * diff.damageScale * 0.40f).roundToInt().coerceAtLeast(4),
                        ),
                    )
                }
            }

            GameMode.BATTLE_ROYALE -> {
                val count = rules.botCount.coerceIn(2, (rules.maxPlayers - 1).coerceAtLeast(2))
                val squadSize = rules.brFormat.teamSize
                val maxAllies = (squadSize - 1).coerceAtMost((count - 1).coerceAtLeast(0))
                for (i in 0 until count) {
                    val w = pool[i % pool.size]
                    val team = when {
                        squadSize == 1 -> TeamSide.NONE
                        i < maxAllies -> playerTeam
                        else -> TeamSide.BLUE
                    }
                    _enemies.add(
                        MatchEnemyEntity(
                            id = "br_${enemySeq++}",
                            name = if (team == playerTeam && squadSize > 1) "ALLY-${i + 1}" else "RIVAL-${i + 1}",
                            kind = EnemyKind.BOT,
                            team = team,
                            bearingDeg = -140f + i * (280f / count.coerceAtLeast(1)),
                            elevationDeg = 0f,
                            hp = (100 * diff.hpScale).roundToInt(),
                            maxHp = (100 * diff.hpScale).roundToInt(),
                            weaponId = w.id,
                            ammoInMag = w.baseStats.magCapacity,
                            speedDegPerSec = diff.moveSpeedDegPerSec,
                            phaseOffsetRad = i * 1.4f,
                            damagePerAttack = (w.baseStats.damage * diff.damageScale * 0.42f).roundToInt().coerceAtLeast(4),
                        ),
                    )
                }
            }

            GameMode.ZOMBIE_SURVIVAL -> {
                val count = (2 + wave * 2).coerceAtMost(10)
                for (i in 0 until count) {
                    val isBoss = wave >= 3 && i == count - 1
                    val kind = when {
                        isBoss -> EnemyKind.ZOMBIE_BOSS
                        i % 4 == 3 -> EnemyKind.ZOMBIE_BRUTE
                        i % 2 == 1 -> EnemyKind.ZOMBIE_RUNNER
                        else -> EnemyKind.ZOMBIE_SHAMBLER
                    }
                    val baseHp = when (kind) {
                        EnemyKind.ZOMBIE_BOSS -> 260 + wave * 60
                        EnemyKind.ZOMBIE_BRUTE -> 130 + wave * 22
                        EnemyKind.ZOMBIE_RUNNER -> 55 + wave * 10
                        else -> 75 + wave * 12
                    }
                    val spd = when (kind) {
                        EnemyKind.ZOMBIE_RUNNER -> 22f
                        EnemyKind.ZOMBIE_BOSS -> 11f
                        EnemyKind.ZOMBIE_BRUTE -> 9f
                        else -> 12f
                    }
                    _enemies.add(
                        MatchEnemyEntity(
                            id = "zmb_${enemySeq++}",
                            name = if (isBoss) "JUGGERNAUT W$wave" else "${kind.label}-${i + 1}",
                            kind = kind,
                            team = TeamSide.BLUE,
                            bearingDeg = -65f + i * (130f / count.coerceAtLeast(1)),
                            elevationDeg = -4f,
                            hp = (baseHp * diff.hpScale).roundToInt(),
                            maxHp = (baseHp * diff.hpScale).roundToInt(),
                            animState = EnemyAnimState.SPAWNING,
                            spawnTimerSec = 0.7f + (i % 3) * 0.25f,
                            speedDegPerSec = spd,
                            phaseOffsetRad = i * 0.8f,
                            damagePerAttack = when (kind) {
                                EnemyKind.ZOMBIE_BOSS -> 22
                                EnemyKind.ZOMBIE_BRUTE -> 15
                                else -> 8
                            },
                        ),
                    )
                }
            }

            GameMode.DRONE_COMBAT -> {
                val count = (2 + wave).coerceAtMost(8)
                val patterns = DronePattern.entries
                for (i in 0 until count) {
                    val isBoss = wave >= 3 && i == count - 1
                    val kind = when {
                        isBoss -> EnemyKind.DRONE_BOSS
                        i % 3 == 2 -> EnemyKind.DRONE_INTERCEPTOR
                        i % 2 == 1 -> EnemyKind.DRONE_STRAFER
                        else -> EnemyKind.DRONE_SCOUT
                    }
                    val hp = if (isBoss) 240 + wave * 50 else 60 + wave * 14
                    _enemies.add(
                        MatchEnemyEntity(
                            id = "drn_${enemySeq++}",
                            name = if (isBoss) "VALKYRIE W$wave" else "${kind.label}-${i + 1}",
                            kind = kind,
                            team = TeamSide.BLUE,
                            bearingDeg = -55f + i * (110f / count.coerceAtLeast(1)),
                            elevationDeg = 6f + (i % 3) * 5f,
                            hp = (hp * diff.hpScale).roundToInt(),
                            maxHp = (hp * diff.hpScale).roundToInt(),
                            dronePattern = patterns[i % patterns.size],
                            animState = EnemyAnimState.HOVER,
                            spawnTimerSec = 0.5f,
                            speedDegPerSec = if (isBoss) 16f else 22f + wave * 2f,
                            phaseOffsetRad = i * 1.3f,
                            damagePerAttack = if (isBoss) 18 else 7,
                        ),
                    )
                }
            }

            GameMode.SOLO_OPS -> {
                // Combined waves: combat drones + AI bots + boss encounter on wave 3+
                val droneCount = 2 + (wave / 2)
                val botCount = 1 + wave
                for (i in 0 until droneCount) {
                    _enemies.add(
                        MatchEnemyEntity(
                            id = "solo_d_${enemySeq++}",
                            name = "DRONE-${i + 1}",
                            kind = if (wave >= 3 && i == 0) EnemyKind.DRONE_BOSS else EnemyKind.DRONE_STRAFER,
                            team = TeamSide.BLUE,
                            bearingDeg = -45f + i * 35f,
                            elevationDeg = 8f,
                            hp = (if (wave >= 3 && i == 0) 200 else 65 + wave * 12),
                            maxHp = (if (wave >= 3 && i == 0) 200 else 65 + wave * 12),
                            dronePattern = DronePattern.SINE_STRAFE,
                            animState = EnemyAnimState.HOVER,
                            phaseOffsetRad = i * 1.2f,
                            damagePerAttack = if (wave >= 3 && i == 0) 16 else 7,
                        ),
                    )
                }
                for (i in 0 until botCount.coerceAtMost(4)) {
                    val w = pool[i % pool.size]
                    _enemies.add(
                        MatchEnemyEntity(
                            id = "solo_b_${enemySeq++}",
                            name = "RAIDER-${i + 1}",
                            kind = EnemyKind.BOT,
                            team = TeamSide.BLUE,
                            bearingDeg = -30f + i * 26f,
                            elevationDeg = 0f,
                            hp = ((80 + wave * 12) * diff.hpScale).roundToInt(),
                            maxHp = ((80 + wave * 12) * diff.hpScale).roundToInt(),
                            weaponId = w.id,
                            ammoInMag = w.baseStats.magCapacity,
                            speedDegPerSec = diff.moveSpeedDegPerSec,
                            phaseOffsetRad = i * 0.7f,
                            damagePerAttack = (w.baseStats.damage * diff.damageScale * 0.35f).roundToInt().coerceAtLeast(4),
                        ),
                    )
                }
            }

            GameMode.CUSTOM_LAN -> Unit
        }
    }

    fun step(dtSec: Float, nowMs: Long = System.currentTimeMillis()) {
        if (phase == MatchLifecyclePhase.WAITING_LOBBY || phase == MatchLifecyclePhase.FINISHED) return
        val dt = dtSec.coerceIn(0f, 0.25f)

        if (phase == MatchLifecyclePhase.COUNTDOWN) {
            countdownSec = (countdownSec - dt).coerceAtLeast(0f)
            if (countdownSec <= 0f) {
                phase = if (effectiveMode == GameMode.BATTLE_ROYALE) MatchLifecyclePhase.DROP_PHASE else MatchLifecyclePhase.ACTIVE
            }
            return
        }

        if (phase == MatchLifecyclePhase.DROP_PHASE) {
            dropPhaseSec = (dropPhaseSec - dt).coerceAtLeast(0f)
            if (dropPhaseSec <= 0f) {
                phase = MatchLifecyclePhase.ACTIVE
                pushFeed("DROP COMPLETE — LOOT & SURVIVE!", false, nowMs)
            }
            return
        }

        elapsedSec += dt
        remainingSec = (rules.durationSec - elapsedSec).coerceAtLeast(0f)
        if (reviveGraceSec > 0f) {
            reviveGraceSec = (reviveGraceSec - dt).coerceAtLeast(0f)
        }

        // Tick recall station cooldowns
        for (i in _recallStations.indices) {
            val st = _recallStations[i]
            if (st.cooldownRemainingSec > 0f) {
                _recallStations[i] = st.copy(cooldownRemainingSec = (st.cooldownRemainingSec - dt).coerceAtLeast(0f))
            }
        }

        // Tick timed medical channel (consumes item ONLY on completion)
        if (playerAlive && inventory.activeChannel != null) {
            val completedLabel = inventory.activeChannel?.healItem?.label
            val (nextVitals, completed) = inventory.tickChannel(dt, currentVitals())
            if (completed) {
                playerHp = nextVitals.health
                playerArmor = nextVitals.armor
                playerShield = nextVitals.shield
                playerBoost = nextVitals.boost
                pushFeed("Used ${completedLabel ?: "item"}", false, nowMs)
            }
        }

        // Passive boost regeneration when Boost bar > 0
        if (playerAlive && playerBoost > 0 && elapsedSec - lastBoostTickSec >= 2.0f) {
            lastBoostTickSec = elapsedSec
            playerHp = (playerHp + 2).coerceAtMost(playerMaxHp)
            playerBoost = (playerBoost - 4).coerceAtLeast(0)
        }

        // DBNO bleed-out countdown
        if (playerLifeState == LifeState.DBNO) {
            val next = survivalMachine.tickBleedOut(currentVitals(), dt)
            playerBleedOutSec = next.bleedOutRemainingSec
            if (next.lifeState == LifeState.ELIMINATED) {
                activeRevive = null
                handlePlayerEliminated(nowMs)
            }
        }

        // Active revive session progress (teammate revive or assisted self-revive)
        activeRevive?.let { rev ->
            val updated = rev.copy(elapsedSec = rev.elapsedSec + dt)
            if (updated.isComplete) {
                activeRevive = null
                revivesCompleted += 1
                if (rev.targetId == "player" && playerLifeState == LifeState.DBNO) {
                    playerLifeState = LifeState.ALIVE
                    playerAlive = true
                    playerHp = 25
                    playerBleedOutSec = 0f
                    reviveGraceSec = 2.0f
                    pushFeed("$playerCallsign revived!", true, nowMs)
                } else {
                    pushFeed("Teammate ${rev.targetId} revived!", true, nowMs)
                }
            } else {
                activeRevive = updated
            }
        }

        // Player respawn handling
        if (!playerAlive && playerLifeState == LifeState.ELIMINATED && rules.respawnEnabled && effectiveMode != GameMode.BATTLE_ROYALE) {
            playerRespawnRemainingSec = (playerRespawnRemainingSec - dt).coerceAtLeast(0f)
            if (playerRespawnRemainingSec <= 0f) {
                playerAlive = true
                playerLifeState = LifeState.ALIVE
                playerBleedOutSec = 0f
                playerHp = playerMaxHp
                playerArmor = rules.startingArmor.coerceIn(0, 150)
                playerShield = 25
                playerBoost = 0
                reviveGraceSec = 2.0f
                pushFeed("$playerCallsign respawned", false, nowMs)
            }
        }

        // 5-phase Battle Royale Safe Zone shrink & outside damage
        if (safeZoneActive) {
            val frac = (elapsedSec / rules.durationSec.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
            safeZonePhase = (frac * 5f).toInt().coerceIn(0, 4)
            safeZoneRadiusNorm = (1.0f - frac * 0.85f).coerceIn(0.15f, 1.0f)
            if (safeZonePhase >= 1 && playerAlive && elapsedSec - lastZoneTickSec >= 2.0f) {
                lastZoneTickSec = elapsedSec
                // Gentle edge pressure only on high phases (keeps training readable)
                if (safeZonePhase >= 3) applyDamageToPlayer(safeZonePhase * 2, nowMs)
            }
        }

        // Update AI bots, zombies & drones
        for (i in _enemies.indices) {
            val e = _enemies[i]
            if (!e.alive) continue

            val nextSpawn = (e.spawnTimerSec - dt).coerceAtLeast(0f)
            val nextBearing: Float
            val nextElev: Float
            val nextAnim: EnemyAnimState

            when {
                nextSpawn > 0f -> {
                    nextBearing = e.bearingDeg
                    nextElev = e.elevationDeg
                    nextAnim = EnemyAnimState.SPAWNING
                }
                e.dronePattern != null -> {
                    val t = elapsedSec + e.phaseOffsetRad
                    when (e.dronePattern) {
                        DronePattern.HOVER_BOB -> {
                            nextBearing = e.bearingDeg + sin(t * 0.8f) * e.speedDegPerSec * dt * 0.35f
                            nextElev = 8f + sin(t * 2.1f) * 5f
                        }
                        DronePattern.SINE_STRAFE -> {
                            nextBearing = e.bearingDeg + sin(t * 1.4f) * e.speedDegPerSec * dt
                            nextElev = 6f + cos(t * 1.8f) * 3f
                        }
                        DronePattern.ORBIT_CIRCLE -> {
                            nextBearing = ((e.bearingDeg + e.speedDegPerSec * dt + 180f) % 360f) - 180f
                            nextElev = 10f + sin(t * 1.2f) * 4f
                        }
                        DronePattern.DIVE_TRACK -> {
                            val pull = (-e.bearingDeg).coerceIn(-e.speedDegPerSec, e.speedDegPerSec)
                            nextBearing = e.bearingDeg + pull * dt * 0.8f
                            nextElev = (2f + sin(t * 2.6f) * 7f)
                        }
                    }
                    nextAnim = EnemyAnimState.HOVER
                }
                e.kind == EnemyKind.ZOMBIE_RUNNER -> {
                    val pull = (-e.bearingDeg).coerceIn(-e.speedDegPerSec, e.speedDegPerSec)
                    nextBearing = e.bearingDeg + pull * dt * 0.65f
                    nextElev = -3f + sin(elapsedSec * 9f + e.phaseOffsetRad) * 1.5f
                    nextAnim = EnemyAnimState.RUN
                }
                e.kind == EnemyKind.ZOMBIE_SHAMBLER || e.kind == EnemyKind.ZOMBIE_BRUTE || e.kind == EnemyKind.ZOMBIE_BOSS -> {
                    val pull = (-e.bearingDeg).coerceIn(-e.speedDegPerSec, e.speedDegPerSec)
                    nextBearing = e.bearingDeg + pull * dt * 0.4f
                    nextElev = -3f + sin(elapsedSec * 4f + e.phaseOffsetRad) * 0.8f
                    nextAnim = EnemyAnimState.WALK
                }
                else -> {
                    // AI Bot tactical strafe
                    nextBearing = e.bearingDeg + sin(elapsedSec * 1.1f + e.phaseOffsetRad) * e.speedDegPerSec * dt
                    nextElev = 0f
                    nextAnim = EnemyAnimState.WALK
                }
            }

            var cd = (e.attackCooldownSec - dt)
            var finalAnim = nextAnim
            val isEnemyToPlayer = !effectiveMode.supportsTeams || e.team != playerTeam
            if (nextSpawn <= 0f && cd <= 0f && playerAlive && reviveGraceSec <= 0f && isEnemyToPlayer && phase == MatchLifecyclePhase.ACTIVE) {
                cd = (rules.botDifficulty.reactionSec + 0.8f)
                finalAnim = EnemyAnimState.ATTACK
                val roll = ((elapsedSec * 100f + e.phaseOffsetRad * 31f) % 100f) / 100f
                if (roll < rules.botDifficulty.accuracy * 0.4f) {
                    applyDamageToPlayer(e.damagePerAttack, nowMs)
                }
            }

            _enemies[i] = e.copy(
                bearingDeg = nextBearing.coerceIn(-179f, 179f),
                elevationDeg = nextElev,
                spawnTimerSec = nextSpawn,
                attackCooldownSec = cd,
                animState = finalAnim,
            )
        }

        // Check wave clear / victory / timeout
        checkProgressionAndVictory(nowMs)
    }

    /**
     * Applies player shot damage against a tracked bot, zombie, or drone.
     * Enforces weapon restrictions and friendly-fire rules.
     */
    fun applyPlayerShot(
        enemyId: String,
        weapon: WeaponDefinition,
        isHeadshot: Boolean,
        nowMs: Long = System.currentTimeMillis(),
    ): MatchKillFeedEntry? {
        if (phase != MatchLifecyclePhase.ACTIVE || !playerAlive) return null
        if (!rules.weaponRestriction.isAllowed(weapon)) return null
        val idx = _enemies.indexOfFirst { it.id == enemyId && it.alive }
        if (idx < 0) return null
        val e = _enemies[idx]

        // Friendly fire check for team modes
        if (effectiveMode.supportsTeams && e.team == playerTeam && !rules.friendlyFireEnabled) {
            return pushFeed("Friendly fire blocked (${e.name})", false, nowMs)
        }

        val rawDmg = if (isHeadshot) (weapon.baseStats.damage * weapon.baseStats.headshotMultiplier).roundToInt() else weapon.baseStats.damage
        val nextHp = (e.hp - rawDmg).coerceAtLeast(0)
        val killed = nextHp <= 0

        _enemies[idx] = e.copy(
            hp = nextHp,
            alive = !killed,
            animState = if (killed) EnemyAnimState.DEAD else EnemyAnimState.STAGGER,
            deaths = if (killed) e.deaths + 1 else e.deaths,
        )

        return if (killed) {
            playerKills += 1
            val pts = when {
                e.kind.isBoss -> 500
                isHeadshot -> 150
                else -> 100
            }
            playerScore += pts
            if (effectiveMode == GameMode.TEAM_DEATHMATCH) {
                redTeamScore += 1
            }
            // Spawn a lootable Death Crate containing dropped supplies
            val deathCrateId = "death_${crateSeq++}"
            val dropItems = mutableListOf(
                InventoryItem("${deathCrateId}_shd", "Shield Cell", InventoryCategory.SHIELD, ItemRarity.RARE, 1, 3, 6, healItem = HealItem.SHIELD_CELL),
                InventoryItem("${deathCrateId}_ammo", "Ammo Pack", InventoryCategory.AMMO, ItemRarity.COMMON, 1, 0, 10),
            )
            if (e.kind.isBoss) {
                dropItems.add(InventoryItem("${deathCrateId}_med", "Medical Kit", InventoryCategory.MEDICAL, ItemRarity.EPIC, 1, 8, 3, healItem = HealItem.MEDKIT))
                dropItems.add(InventoryItem("${deathCrateId}_bcn", "Recall Beacon", InventoryCategory.RECALL_BEACON, ItemRarity.LEGENDARY, 1, 0, 2))
            } else {
                dropItems.add(InventoryItem("${deathCrateId}_bnd", "Bandages", InventoryCategory.MEDICAL, ItemRarity.COMMON, 1, 2, 10, healItem = HealItem.BANDAGE))
            }
            _worldCrates.add(
                WorldLootCrate(
                    crateId = deathCrateId,
                    kind = CrateKind.DEATH_CRATE,
                    label = "${e.name}'s Crate",
                    bearingDeg = e.bearingDeg,
                    items = dropItems,
                ),
            )
            val msg = if (e.kind.isBoss) "BOSS ELIMINATED: ${e.name} (+500)" else "$playerCallsign eliminated ${e.name} ${if (isHeadshot) "[HS]" else ""}"
            val entry = pushFeed(msg, isHeadshot || e.kind.isBoss, nowMs)

            // Instant bot respawn for FFA / TDM
            if (effectiveMode == GameMode.FREE_FOR_ALL || effectiveMode == GameMode.TEAM_DEATHMATCH) {
                _enemies[idx] = _enemies[idx].copy(
                    hp = e.maxHp,
                    alive = true,
                    animState = EnemyAnimState.SPAWNING,
                    spawnTimerSec = 1.2f,
                    bearingDeg = -60f + ((idx * 37 + playerKills * 29) % 120),
                )
            }
            checkProgressionAndVictory(nowMs)
            entry
        } else {
            null
        }
    }

    fun applyDamageToPlayer(rawDamage: Int, nowMs: Long = System.currentTimeMillis()) {
        if (phase == MatchLifecyclePhase.FINISHED || playerLifeState == LifeState.ELIMINATED || rawDamage <= 0) return
        // Damage interrupts active medical channeling and revives!
        if (inventory.interruptChannel()) {
            pushFeed("Heal interrupted by damage!", false, nowMs)
        }
        if (activeRevive != null) {
            activeRevive = null
            pushFeed("Revive interrupted by damage!", false, nowMs)
        }

        val next = survivalMachine.applyDamage(currentVitals(), rawDamage)
        playerHp = next.health
        playerArmor = next.armor
        playerShield = next.shield
        playerBleedOutSec = next.bleedOutRemainingSec
        if (next.lifeState == LifeState.DBNO && playerLifeState != LifeState.DBNO) {
            playerLifeState = LifeState.DBNO
            playerAlive = false
            pushFeed("$playerCallsign KNOCKED (DBNO)!", true, nowMs)
        } else if (next.lifeState == LifeState.ELIMINATED) {
            handlePlayerEliminated(nowMs)
        }
    }

    private fun handlePlayerEliminated(nowMs: Long) {
        if (playerLifeState == LifeState.ELIMINATED && !playerAlive) return
        playerLifeState = LifeState.ELIMINATED
        playerAlive = false
        playerBleedOutSec = 0f
        playerDeaths += 1
        _worldCrates.add(inventory.buildDeathCrate(playerCallsign, 0f))
        if (effectiveMode == GameMode.TEAM_DEATHMATCH) blueTeamScore += 1
        pushFeed("$playerCallsign was eliminated", false, nowMs)
        if (effectiveMode == GameMode.BATTLE_ROYALE) {
            val aliveEnemy = _enemies.firstOrNull { it.alive }
            if (aliveEnemy != null) {
                phase = MatchLifecyclePhase.SPECTATING
                spectatingTargetId = aliveEnemy.id
            } else {
                finishMatch("DEFEATED", nowMs)
            }
        } else if (rules.respawnEnabled) {
            playerRespawnRemainingSec = rules.respawnDelaySec.toFloat()
        } else {
            finishMatch("SURVIVAL ENDED", nowMs)
        }
    }

    fun collectLoot(lootId: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!playerAlive) return false
        val idx = _loot.indexOfFirst { it.id == lootId && !it.claimed }
        if (idx < 0) return false
        val item = _loot[idx]
        val pickupRes = when (item.kind) {
            "MEDKIT" -> inventory.tryPickup(InventoryItem("med_medkit", "Medical Kit", InventoryCategory.MEDICAL, ItemRarity.RARE, 1, 8, 3, healItem = HealItem.MEDKIT))
            "FIRST_AID" -> inventory.tryPickup(InventoryItem("med_firstaid", "First-Aid Kit", InventoryCategory.MEDICAL, ItemRarity.UNCOMMON, 1, 5, 4, healItem = HealItem.FIRST_AID))
            "BANDAGE" -> inventory.tryPickup(InventoryItem("med_bandage", "Bandages", InventoryCategory.MEDICAL, ItemRarity.COMMON, 1, 2, 10, healItem = HealItem.BANDAGE))
            "ENERGY" -> inventory.tryPickup(InventoryItem("med_energy", "Energy Drink", InventoryCategory.MEDICAL, ItemRarity.UNCOMMON, 1, 3, 5, healItem = HealItem.ENERGY_DRINK))
            "SHIELD" -> inventory.tryPickup(InventoryItem("med_shield", "Shield Cell", InventoryCategory.SHIELD, ItemRarity.RARE, 1, 3, 6, healItem = HealItem.SHIELD_CELL))
            "ARMOR" -> {
                playerArmor = (playerArmor + item.amount).coerceAtMost(100)
                InventoryResult.Ok("+${item.amount} Armor")
            }
            "AMMO" -> {
                playerScore += 25
                inventory.tryPickup(InventoryItem("loot_ammo_${item.id}", "Ammo Pack", InventoryCategory.AMMO, ItemRarity.COMMON, 1, 0, 10))
            }
            else -> InventoryResult.Failed("Unknown loot")
        }
        return if (pickupRes is InventoryResult.Ok) {
            _loot[idx] = item.copy(claimed = true)
            inventory.recordCrateLooted()
            pushFeed("Looted ${item.label}", false, nowMs)
            true
        } else {
            val reason = (pickupRes as? InventoryResult.Failed)?.reason ?: "Cannot loot"
            pushFeed(reason, false, nowMs)
            false
        }
    }

    fun lootCrateItem(crateId: String, itemId: String, nowMs: Long = System.currentTimeMillis()): InventoryResult {
        if (!playerAlive) return InventoryResult.Failed("Eliminated")
        val crateIdx = _worldCrates.indexOfFirst { it.crateId == crateId }
        if (crateIdx < 0) return InventoryResult.Failed("Crate missing")
        val crate = _worldCrates[crateIdx]
        val item = crate.items.firstOrNull { it.id == itemId } ?: return InventoryResult.Failed("Item already taken")
        val res = inventory.tryPickup(item)
        if (res is InventoryResult.Ok) {
            val remaining = crate.items.filterNot { it.id == itemId }
            _worldCrates[crateIdx] = crate.copy(items = remaining)
            inventory.recordCrateLooted()
            pushFeed("Crate: ${res.message}", item.rarity.ordinal >= 3, nowMs)
        }
        return res
    }

    fun dropInventoryItem(itemId: String, qty: Int = 1, nowMs: Long = System.currentTimeMillis()): Boolean {
        val droppedCrate = inventory.dropItem(itemId, qty, bearingDeg = 0f) ?: return false
        _worldCrates.add(droppedCrate)
        pushFeed("Dropped ${droppedCrate.label}", false, nowMs)
        return true
    }

    fun discardInventoryItem(itemId: String, qty: Int = 1): Boolean = inventory.discardItem(itemId, qty)

    fun swapWeaponSlots() {
        inventory.swapWeapons()
    }

    fun startMedical(item: HealItem, nowMs: Long = System.currentTimeMillis()): InventoryResult {
        val res = inventory.startMedicalChannel(item, currentVitals())
        if (res is InventoryResult.Ok) {
            pushFeed(res.message, false, nowMs)
        }
        return res
    }

    fun cancelMedical(): Boolean = inventory.interruptChannel()

    fun useHealItem(item: HealItem): Boolean = startMedical(item) is InventoryResult.Ok

    fun startReviveTeammate(targetId: String = "player", nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!survivalRules.enableTeammateRevive) return false
        if (activeRevive != null) return false
        val canStart = if (targetId == "player") {
            playerLifeState == LifeState.DBNO
        } else {
            playerAlive
        }
        if (!canStart) return false
        activeRevive = ReviveSession(reviverId = "squad", targetId = targetId, holdSec = survivalRules.reviveHoldSec)
        pushFeed("Reviving $targetId (${survivalRules.reviveHoldSec.toInt()}s)...", true, nowMs)
        return true
    }

    fun interruptRevive(): Boolean {
        val had = activeRevive != null
        activeRevive = null
        return had
    }

    fun triggerRecallStation(stationId: String, nowMs: Long = System.currentTimeMillis()): InventoryResult {
        if (!survivalRules.enableRecallStations) return InventoryResult.Failed("Recall disabled in mode")
        val idx = _recallStations.indexOfFirst { it.stationId == stationId }
        if (idx < 0) return InventoryResult.Failed("Station not found")
        val st = _recallStations[idx]
        if (!st.isReady) return InventoryResult.Failed("Station cooling down or depleted")
        _recallStations[idx] = st.copy(chargesRemaining = st.chargesRemaining - 1, cooldownRemainingSec = 20f)
        recallsUsed += 1
        if (playerLifeState != LifeState.ALIVE) {
            playerLifeState = LifeState.ALIVE
            playerAlive = true
            playerHp = playerMaxHp
            playerArmor = 0
            playerShield = 0
            playerBoost = 0
            playerBleedOutSec = 0f
            phase = MatchLifecyclePhase.ACTIVE
            spectatingTargetId = null
        }
        pushFeed("RECALL STATION ACTIVE (${st.label})!", true, nowMs)
        return InventoryResult.Ok("Redeployed via ${st.label}")
    }

    fun useRecallBeacon(nowMs: Long = System.currentTimeMillis()): InventoryResult {
        if (!survivalRules.enableRecallBeacon) return InventoryResult.Failed("Recall beacon disabled in mode")
        if (playerLifeState == LifeState.ALIVE) return InventoryResult.Failed("Already active")
        if (!inventory.consumeRecallBeacon()) return InventoryResult.Failed("No Recall Beacon equipped")
        recallsUsed += 1
        playerLifeState = LifeState.ALIVE
        playerAlive = true
        playerHp = playerMaxHp
        playerArmor = 0
        playerShield = 25
        playerBoost = 0
        playerBleedOutSec = 0f
        activeRevive = null
        phase = MatchLifecyclePhase.ACTIVE
        spectatingTargetId = null
        pushFeed("RECALL BEACON USED — BACK IN ACTION!", true, nowMs)
        return InventoryResult.Ok("Redeployed via Recall Beacon")
    }

    fun cycleSpectateTarget() {
        if (phase != MatchLifecyclePhase.SPECTATING) return
        val alive = _enemies.filter { it.alive }
        if (alive.isEmpty()) return
        val curIdx = alive.indexOfFirst { it.id == spectatingTargetId }
        spectatingTargetId = alive[(curIdx + 1) % alive.size].id
    }

    private fun checkProgressionAndVictory(nowMs: Long) {
        if (phase != MatchLifecyclePhase.ACTIVE) return
        val aliveHostiles = _enemies.count { it.alive && (!effectiveMode.supportsTeams || it.team != playerTeam) }

        when (effectiveMode) {
            GameMode.SOLO_OPS, GameMode.ZOMBIE_SURVIVAL, GameMode.DRONE_COMBAT -> {
                if (aliveHostiles == 0) {
                    if (waveNumber >= rules.scoreLimit.coerceIn(1, 10)) {
                        finishMatch("VICTORY — ALL ${waveNumber} WAVES CLEARED", nowMs)
                    } else {
                        waveNumber += 1
                        spawnWaveOrRoster(waveNumber)
                        pushFeed("WAVE $waveNumber INCOMING!", true, nowMs)
                    }
                } else if (remainingSec <= 0f) {
                    finishMatch("TIME UP — WAVE $waveNumber", nowMs)
                }
            }
            GameMode.BATTLE_ROYALE -> {
                if (playerAlive && aliveHostiles == 0) {
                    finishMatch("#1 VICTORY ROYALE!", nowMs)
                } else if (remainingSec <= 0f) {
                    finishMatch(if (playerAlive) "SURVIVED TO FINAL ZONE" else "ELIMINATED", nowMs)
                }
            }
            GameMode.TEAM_DEATHMATCH -> {
                when {
                    redTeamScore >= rules.scoreLimit -> finishMatch("RED TEAM VICTORY", nowMs)
                    blueTeamScore >= rules.scoreLimit -> finishMatch("BLUE TEAM VICTORY", nowMs)
                    remainingSec <= 0f -> finishMatch(
                        when {
                            redTeamScore > blueTeamScore -> "RED TEAM VICTORY"
                            blueTeamScore > redTeamScore -> "BLUE TEAM VICTORY"
                            else -> "DRAW MATCH"
                        },
                        nowMs,
                    )
                }
            }
            GameMode.FREE_FOR_ALL -> {
                when {
                    playerKills >= rules.scoreLimit -> finishMatch("$playerCallsign WINS!", nowMs)
                    remainingSec <= 0f -> finishMatch("$playerCallsign • $playerKills KILLS", nowMs)
                }
            }
            GameMode.CUSTOM_LAN -> Unit
        }
    }

    private fun finishMatch(outcome: String, nowMs: Long) {
        if (phase == MatchLifecyclePhase.FINISHED) return
        phase = MatchLifecyclePhase.FINISHED
        val board = buildScoreboard()
        val mvp = board.firstOrNull { it.isMvp }?.name ?: playerCallsign
        val xp = (playerScore / 2 + playerKills * 25 + waveNumber * 40).coerceAtLeast(20)
        val credits = (playerScore / 4 + waveNumber * 15).coerceAtLeast(10)
        rewards = MatchRewardsSummary(
            outcomeLabel = outcome,
            xpEarned = xp,
            creditsEarned = credits,
            waveReached = waveNumber,
            totalKills = playerKills,
            mvpName = mvp,
            newHighScore = playerScore > previousHighScore,
        )
        pushFeed(outcome, true, nowMs)
    }

    fun buildScoreboard(): List<ScoreboardRow> {
        val raw = mutableListOf(
            ScoreboardRow("player", playerCallsign, playerTeam, playerKills, playerDeaths, playerScore, playerAlive, isPlayer = true),
        )
        _enemies.forEach { e ->
            raw.add(ScoreboardRow(e.id, e.name, e.team, e.kills, e.deaths, e.score, e.alive, isPlayer = false))
        }
        val sorted = raw.sortedWith(compareByDescending<ScoreboardRow> { it.score }.thenByDescending { it.kills })
        return sorted.mapIndexed { idx, row -> row.copy(isMvp = idx == 0) }
    }

    private fun pushFeed(text: String, isCrit: Boolean, nowMs: Long): MatchKillFeedEntry {
        val entry = MatchKillFeedEntry(feedSeq++, text, isCrit, nowMs)
        _killFeed.add(entry)
        if (_killFeed.size > 6) _killFeed.removeAt(0)
        return entry
    }
}
