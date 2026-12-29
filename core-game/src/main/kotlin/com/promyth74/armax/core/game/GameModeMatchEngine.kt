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
    var playerHp: Int = rules.startingHealth.coerceIn(50, 300)
        private set
    var playerMaxHp: Int = rules.startingHealth.coerceIn(50, 300)
        private set
    var playerArmor: Int = rules.startingArmor.coerceIn(0, 150)
        private set
    var playerAlive: Boolean = true
        private set
    var playerKills: Int = 0
        private set
    var playerDeaths: Int = 0
        private set
    var playerScore: Int = 0
        private set
    var playerMedkits: Int = 2
        private set
    var playerBandages: Int = 3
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

    private val _killFeed = mutableListOf<MatchKillFeedEntry>()
    val killFeed: List<MatchKillFeedEntry> get() = _killFeed

    private var feedSeq = 1L
    private var lastZoneTickSec = 0f
    private var enemySeq = 1
    private val survivalMachine = SurvivalStateMachine(squadAliveOnKnock = false)

    val allowedWeapons: List<WeaponDefinition>
        get() = WeaponCatalog.weapons.filter { rules.weaponRestriction.isAllowed(it) }.ifEmpty { WeaponCatalog.weapons }

    fun startFromLobby(skipCountdown: Boolean = false) {
        _enemies.clear()
        _loot.clear()
        _killFeed.clear()
        rewards = null
        elapsedSec = 0f
        remainingSec = rules.durationSec.toFloat()
        waveNumber = 1
        playerHp = playerMaxHp
        playerArmor = rules.startingArmor.coerceIn(0, 150)
        playerAlive = true
        playerKills = 0
        playerDeaths = 0
        playerScore = 0
        playerRespawnRemainingSec = 0f
        redTeamScore = 0
        blueTeamScore = 0
        safeZonePhase = 0
        safeZoneRadiusNorm = 1.0f
        spectatingTargetId = null

        seedMapLoot()
        spawnWaveOrRoster(wave = 1)

        phase = when {
            skipCountdown -> if (effectiveMode == GameMode.BATTLE_ROYALE) MatchLifecyclePhase.DROP_PHASE else MatchLifecyclePhase.ACTIVE
            else -> MatchLifecyclePhase.COUNTDOWN
        }
        countdownSec = if (skipCountdown) 0f else 3.0f
        dropPhaseSec = if (effectiveMode == GameMode.BATTLE_ROYALE) 4.0f else 0f
    }

    private fun seedMapLoot() {
        val kinds = listOf(
            Triple("MEDKIT", "Medkit +75 HP", 75),
            Triple("BANDAGE", "Bandage +35 HP", 35),
            Triple("ARMOR", "Armor +40", 40),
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
                for (i in 0 until count) {
                    val w = pool[i % pool.size]
                    val team = when {
                        squadSize == 1 -> TeamSide.NONE
                        i < squadSize - 1 -> playerTeam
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

        // Player respawn handling
        if (!playerAlive && rules.respawnEnabled && effectiveMode != GameMode.BATTLE_ROYALE) {
            playerRespawnRemainingSec = (playerRespawnRemainingSec - dt).coerceAtLeast(0f)
            if (playerRespawnRemainingSec <= 0f) {
                playerAlive = true
                playerHp = playerMaxHp
                playerArmor = rules.startingArmor.coerceIn(0, 150)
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
            if (nextSpawn <= 0f && cd <= 0f && playerAlive && isEnemyToPlayer && phase == MatchLifecyclePhase.ACTIVE) {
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
        if (!playerAlive || rawDamage <= 0) return
        val next = survivalMachine.applyDamage(
            PlayerVitalState(health = playerHp, maxHealth = playerMaxHp, armor = playerArmor, lifeState = LifeState.ALIVE),
            rawDamage,
        )
        playerHp = next.health
        playerArmor = next.armor
        if (next.lifeState != LifeState.ALIVE) {
            playerAlive = false
            playerDeaths += 1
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
    }

    fun collectLoot(lootId: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!playerAlive) return false
        val idx = _loot.indexOfFirst { it.id == lootId && !it.claimed }
        if (idx < 0) return false
        val item = _loot[idx]
        _loot[idx] = item.copy(claimed = true)
        when (item.kind) {
            "MEDKIT" -> playerMedkits += 1
            "BANDAGE" -> playerBandages += 1
            "ARMOR" -> playerArmor = (playerArmor + item.amount).coerceAtMost(100)
            "AMMO" -> playerScore += 25
        }
        pushFeed("Looted ${item.label}", false, nowMs)
        return true
    }

    fun useHealItem(item: HealItem): Boolean {
        if (!playerAlive || playerHp >= playerMaxHp) return false
        when (item) {
            HealItem.MEDKIT -> {
                if (playerMedkits <= 0) return false
                playerMedkits -= 1
            }
            HealItem.BANDAGE -> {
                if (playerBandages <= 0) return false
                playerBandages -= 1
            }
            HealItem.ENERGY_DRINK -> return false
        }
        playerHp = (playerHp + item.healthRestore).coerceAtMost(playerMaxHp)
        return true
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
