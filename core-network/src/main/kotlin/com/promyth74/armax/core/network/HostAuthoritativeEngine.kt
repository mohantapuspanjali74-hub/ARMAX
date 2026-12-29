package com.promyth74.armax.core.network

import com.promyth74.armax.core.common.ArmaxIdentity
import com.promyth74.armax.core.common.GameMode
import com.promyth74.armax.core.game.CombatHitZone
import com.promyth74.armax.core.game.TeamSide
import com.promyth74.armax.core.game.WeaponCatalog
import kotlin.math.roundToInt

/**
 * Pure, thread-safe host-authoritative game simulation engine.
 * Clients NEVER declare damage, kills, loot ownership, or victory — the host validates every action.
 */
class HostAuthoritativeEngine(
    val sessionId: String,
    val roomCode: String,
    val hostIp: String,
    val tcpPort: Int,
    val udpPort: Int,
    val sessionToken: String,
    initialConfig: LanMatchConfig,
    hostCallsign: String,
    hostWeaponId: String = "arx_vector",
) {
    private data class PlayerInternal(
        var summary: LanPlayerSummary,
        val reconnectToken: String,
        var lastHeartbeatMs: Long,
        var lastFireMs: Long = 0L,
        var respawnAtMs: Long = 0L,
        var lastClientSeq: Int = 0,
    )

    private var config: LanMatchConfig = initialConfig.copy(maxPlayers = initialConfig.maxPlayers.coerceIn(2, 8))
    private var phase: MatchPhase = MatchPhase.LOBBY
    private var nextPlayerId: Int = 2
    private var nextChatId: Long = 1L
    private var serverTick: Long = 0L
    private var matchStartedAtMs: Long = 0L
    private var remainingSec: Int = config.durationSec
    private var redScore: Int = 0
    private var blueScore: Int = 0
    private var winnerLabel: String? = null
    private var lastZoneDamageMs: Long = 0L
    private var zone = LanZoneState()
    private val players = linkedMapOf<Int, PlayerInternal>()
    private val loot = mutableListOf<LanLootItem>()
    private val claimedLootIds = mutableSetOf<Int>()
    private var nextLootId: Int = 100
    private var recallStationCharges: Int = 2
    private var rewardsIssued: Boolean = false

    init {
        val hostSummary = LanPlayerSummary(
            playerId = 1,
            callsign = LanValidators.sanitizeCallsign(hostCallsign),
            team = TeamSide.RED,
            ready = true,
            isHost = true,
            connected = true,
            weaponId = WeaponCatalog.weaponById(hostWeaponId).id,
            ammoInMag = WeaponCatalog.weaponById(hostWeaponId).baseStats.magCapacity,
            shield = 25,
        )
        players[1] = PlayerInternal(hostSummary, reconnectToken = "host-$roomCode", lastHeartbeatMs = System.currentTimeMillis())
        seedLoot()
    }

    private fun seedLoot() {
        loot.clear()
        claimedLootIds.clear()
        nextLootId = 100
        loot.addAll(
            listOf(
                LanLootItem(1, "MEDKIT", "Medical Kit (+100 HP)", 100),
                LanLootItem(2, "BANDAGE", "Bandage (+15 HP)", 15),
                LanLootItem(3, "ARMOR", "Armor Plate (+50)", 50),
                LanLootItem(4, "AMMO", "Ammo Crate (Full Mag)", 1),
                LanLootItem(5, "FIRST_AID", "First-Aid Kit (+75 HP)", 75),
                LanLootItem(6, "SHIELD", "Shield Cell (+35 SHD)", 35),
                LanLootItem(7, "ENERGY", "Energy Drink (+40 BST)", 40),
                LanLootItem(8, "ARMOR_KIT", "Armor Repair Kit (+50)", 50),
            ),
        )
    }

    @Synchronized
    fun joinOrReconnect(req: LanTcpMessage.JoinRequest, nowMs: Long = System.currentTimeMillis()): LanTcpMessage {
        if (req.protocolVersion != ArmaxIdentity.PROTOCOL_VERSION) {
            return LanTcpMessage.JoinRejected("Protocol mismatch (server v${ArmaxIdentity.PROTOCOL_VERSION}, client v${req.protocolVersion})")
        }
        if (sessionToken.isNotEmpty() && req.sessionToken != sessionToken) {
            return LanTcpMessage.JoinRejected("Invalid session token")
        }

        // 1) Reconnect existing player by reconnectToken (preserves kills, deaths, team & score!)
        if (!req.reconnectToken.isNullOrBlank()) {
            val existing = players.values.firstOrNull { it.reconnectToken == req.reconnectToken }
            if (existing != null) {
                existing.summary = existing.summary.copy(
                    connected = true,
                    callsign = LanValidators.sanitizeCallsign(req.callsign),
                )
                existing.lastHeartbeatMs = nowMs
                return LanTcpMessage.JoinAccepted(existing.summary.playerId, existing.reconnectToken, udpPort, snapshotLocked())
            }
        }

        if (config.isLocked) {
            return LanTcpMessage.JoinRejected("Lobby is locked by host")
        }
        val activeCount = players.values.count { it.summary.connected }
        if (activeCount >= config.maxPlayers) {
            return LanTcpMessage.JoinRejected("Room full ($activeCount/${config.maxPlayers})")
        }

        val pid = nextPlayerId++
        val weapon = WeaponCatalog.weaponById(req.weaponId)
        val redCount = players.values.count { it.summary.team == TeamSide.RED }
        val blueCount = players.values.count { it.summary.team == TeamSide.BLUE }
        val autoTeam = if (redCount <= blueCount) TeamSide.RED else TeamSide.BLUE
        val recToken = "rc-$sessionId-$pid-${(nowMs % 99991)}"
        val summary = LanPlayerSummary(
            playerId = pid,
            callsign = LanValidators.sanitizeCallsign(req.callsign),
            team = autoTeam,
            ready = false,
            isHost = false,
            connected = true,
            weaponId = weapon.id,
            ammoInMag = weapon.baseStats.magCapacity,
            shield = 25,
        )
        players[pid] = PlayerInternal(summary, recToken, lastHeartbeatMs = nowMs)
        return LanTcpMessage.JoinAccepted(pid, recToken, udpPort, snapshotLocked())
    }

    @Synchronized
    fun setReady(playerId: Int, ready: Boolean) {
        players[playerId]?.let { it.summary = it.summary.copy(ready = ready) }
    }

    @Synchronized
    fun setTeam(playerId: Int, team: TeamSide) {
        players[playerId]?.let { it.summary = it.summary.copy(team = team) }
    }

    @Synchronized
    fun setWeapon(playerId: Int, weaponId: String) {
        val weapon = WeaponCatalog.weaponById(weaponId)
        players[playerId]?.let {
            it.summary = it.summary.copy(weaponId = weapon.id, ammoInMag = weapon.baseStats.magCapacity)
        }
    }

    @Synchronized
    fun updateConfig(requesterId: Int, newConfig: LanMatchConfig): Boolean {
        if (players[requesterId]?.summary?.isHost != true) return false
        config = newConfig.copy(
            maxPlayers = newConfig.maxPlayers.coerceIn(2, 8),
            scoreLimit = newConfig.scoreLimit.coerceIn(5, 100),
            durationSec = newConfig.durationSec.coerceIn(60, 1800),
            respawnDelaySec = newConfig.respawnDelaySec.coerceIn(1, 15),
        )
        if (phase == MatchPhase.LOBBY) remainingSec = config.durationSec
        return true
    }

    @Synchronized
    fun kickPlayer(requesterId: Int, targetId: Int): LanTcpMessage.MatchEvent? {
        if (players[requesterId]?.summary?.isHost != true || targetId == requesterId) return null
        val removed = players.remove(targetId) ?: return null
        return LanTcpMessage.MatchEvent("KICK", requesterId, targetId, message = "${removed.summary.callsign} removed by host")
    }

    @Synchronized
    fun startMatch(requesterId: Int, nowMs: Long = System.currentTimeMillis()): LanTcpMessage.MatchEvent? {
        if (players[requesterId]?.summary?.isHost != true) return null
        phase = MatchPhase.ACTIVE
        matchStartedAtMs = nowMs
        remainingSec = config.durationSec
        redScore = 0
        blueScore = 0
        winnerLabel = null
        lastZoneDamageMs = nowMs
        zone = LanZoneState(phaseIndex = 0, radiusNorm = 1.0f, damagePerTick = 0, shrinking = config.safeZoneEnabled || config.mode == GameMode.BATTLE_ROYALE)
        recallStationCharges = 2
        rewardsIssued = false
        seedLoot()
        players.values.forEach { p ->
            val w = WeaponCatalog.weaponById(p.summary.weaponId)
            p.summary = p.summary.copy(
                health = 100, armor = 50, shield = 25, boost = 0, alive = true, downed = false,
                kills = 0, deaths = 0, score = 0,
                ammoInMag = w.baseStats.magCapacity,
                medkits = 2, bandages = 3, firstAidKits = 1, energyDrinks = 1, shieldCells = 2, armorKits = 1,
                recallAvailable = true,
            )
            p.respawnAtMs = 0L
        }
        return LanTcpMessage.MatchEvent("INFO", requesterId, message = "Match started: ${config.mode.title}")
    }

    @Synchronized
    fun recordHeartbeat(playerId: Int, pingMs: Int = 0, nowMs: Long = System.currentTimeMillis()) {
        players[playerId]?.let {
            it.lastHeartbeatMs = nowMs
            it.summary = it.summary.copy(connected = true, pingMs = pingMs.coerceIn(0, 9999))
        }
    }

    @Synchronized
    fun markDisconnected(playerId: Int) {
        players[playerId]?.let { it.summary = it.summary.copy(connected = false) }
    }

    @Synchronized
    fun sweepTimeouts(nowMs: Long, timeoutMs: Long = 6_000L): List<Int> {
        val timedOut = mutableListOf<Int>()
        players.values.forEach { p ->
            if (!p.summary.isHost && p.summary.connected && nowMs - p.lastHeartbeatMs > timeoutMs) {
                p.summary = p.summary.copy(connected = false)
                timedOut.add(p.summary.playerId)
            }
        }
        return timedOut
    }

    @Synchronized
    fun applyUdpInput(input: PlayerUdpInput, nowMs: Long = System.currentTimeMillis()) {
        val p = players[input.playerId] ?: return
        p.lastHeartbeatMs = nowMs
        if (LanPacketCodec.isNewerSequence(input.clientSeq, p.lastClientSeq)) {
            p.lastClientSeq = input.clientSeq
            p.summary = p.summary.copy(
                yawDeg = input.yawDeg,
                pitchDeg = input.pitchDeg,
                xNorm = input.xNorm.coerceIn(0f, 1f),
                yNorm = input.yNorm.coerceIn(0f, 1f),
                connected = true,
            )
        }
    }

    /**
     * Authoritative hit resolution:
     * NEVER trusts client-supplied damage or kill flags. Calculates exact damage from weapon catalog + zone + team rules.
     */
    @Synchronized
    fun handleHitReport(shooterId: Int, report: LanTcpMessage.HitReport, nowMs: Long = System.currentTimeMillis()): List<LanTcpMessage.MatchEvent> {
        if (phase != MatchPhase.ACTIVE) return emptyList()
        if (report.hitZone == CombatHitZone.MISS) return emptyList()
        val shooter = players[shooterId] ?: return emptyList()
        val target = players[report.targetPlayerId] ?: return emptyList()
        if (shooterId == report.targetPlayerId) return emptyList()
        if (!shooter.summary.alive || !target.summary.alive) return emptyList()

        // Enforce team / friendly fire policy
        val sameTeam = config.mode.supportsTeams && shooter.summary.team != TeamSide.NONE && shooter.summary.team == target.summary.team
        if (sameTeam && !config.friendlyFireEnabled) {
            return listOf(LanTcpMessage.MatchEvent("INFO", shooterId, target.summary.playerId, message = "Friendly fire blocked"))
        }

        // Enforce server-side weapon fire-rate window (prevents rapid-fire packet spam)
        val weapon = WeaponCatalog.weaponById(shooter.summary.weaponId)
        val minCooldownMs = (60_000L / weapon.baseStats.fireRateRpm.coerceAtLeast(30) * 0.75).toLong().coerceAtLeast(35L)
        if (nowMs - shooter.lastFireMs < minCooldownMs) return emptyList()
        shooter.lastFireMs = nowMs

        val baseDmg = weapon.baseStats.damage
        val mult = when (report.hitZone) {
            CombatHitZone.HEAD -> weapon.baseStats.headshotMultiplier
            CombatHitZone.TORSO -> 1.0f
            CombatHitZone.LIMB -> 0.72f
            CombatHitZone.MISS -> 0f
        }
        val isCrit = report.hitZone == CombatHitZone.HEAD
        val finalDmg = (baseDmg * mult).roundToInt().coerceAtLeast(1)

        val curShield = target.summary.shield
        val shieldAbsorb = finalDmg.coerceAtMost(curShield)
        val afterShield = finalDmg - shieldAbsorb
        val curArmor = target.summary.armor
        val armorAbsorb = (afterShield * 0.50f).roundToInt().coerceAtMost(curArmor)
        val hpLoss = afterShield - armorAbsorb
        val nextShield = (curShield - shieldAbsorb).coerceAtLeast(0)
        val nextArmor = (curArmor - armorAbsorb).coerceAtLeast(0)
        val nextHp = (target.summary.health - hpLoss).coerceAtLeast(0)
        val depleted = nextHp <= 0
        val enterDbno = depleted && config.mode == GameMode.BATTLE_ROYALE && !target.summary.downed &&
            players.values.any { it.summary.playerId != target.summary.playerId && it.summary.team == target.summary.team && it.summary.alive && !it.summary.downed }
        val killed = depleted && !enterDbno

        target.summary = target.summary.copy(
            shield = nextShield,
            armor = nextArmor,
            health = if (enterDbno) 0 else nextHp,
            alive = if (enterDbno) true else !killed,
            downed = enterDbno,
            deaths = if (killed) target.summary.deaths + 1 else target.summary.deaths,
        )
        val events = mutableListOf<LanTcpMessage.MatchEvent>()
        events.add(
            LanTcpMessage.MatchEvent(
                eventType = if (enterDbno) "DBNO" else "DAMAGE",
                actorId = shooterId,
                targetId = target.summary.playerId,
                amount = finalDmg,
                isCrit = isCrit,
                message = if (enterDbno) {
                    "${shooter.summary.callsign} knocked ${target.summary.callsign}!"
                } else {
                    "${shooter.summary.callsign} hit ${target.summary.callsign} (${report.hitZone.label} -$finalDmg)"
                },
            ),
        )

        if (killed) {
            // Spawn a host-authoritative Death Crate with the target's loot
            val crateId = nextLootId++
            loot.add(
                LanLootItem(
                    lootId = crateId,
                    kind = "DEATH_CRATE",
                    label = "${target.summary.callsign}'s Crate",
                    amount = 1,
                ),
            )
            target.respawnAtMs = if (config.mode == GameMode.BATTLE_ROYALE) 0L else nowMs + config.respawnDelaySec * 1000L
            shooter.summary = shooter.summary.copy(
                kills = shooter.summary.kills + 1,
                score = shooter.summary.score + if (isCrit) 150 else 100,
            )
            if (shooter.summary.team == TeamSide.RED) redScore += 1
            else if (shooter.summary.team == TeamSide.BLUE) blueScore += 1

            events.add(
                LanTcpMessage.MatchEvent(
                    eventType = "KILL",
                    actorId = shooterId,
                    targetId = target.summary.playerId,
                    amount = 1,
                    isCrit = isCrit,
                    message = "${shooter.summary.callsign} eliminated ${target.summary.callsign}!",
                ),
            )
            checkVictoryLocked()?.let { events.add(it) }
        }
        return events
    }

    @Synchronized
    fun handleAction(playerId: Int, req: LanTcpMessage.ActionRequest, nowMs: Long = System.currentTimeMillis()): LanTcpMessage.MatchEvent? {
        val p = players[playerId] ?: return null
        val weapon = WeaponCatalog.weaponById(p.summary.weaponId)
        return when (req.action) {
            LanActionType.FIRE -> {
                if (!p.summary.alive || p.summary.downed) return null
                if (p.summary.ammoInMag > 0) p.summary = p.summary.copy(ammoInMag = p.summary.ammoInMag - 1)
                null
            }
            LanActionType.RELOAD -> {
                if (!p.summary.alive || p.summary.downed) return null
                p.summary = p.summary.copy(ammoInMag = weapon.baseStats.magCapacity)
                null
            }
            LanActionType.HEAL_MEDKIT -> {
                if (!p.summary.alive || p.summary.downed || p.summary.medkits <= 0 || p.summary.health >= 100) return null
                p.summary = p.summary.copy(
                    medkits = p.summary.medkits - 1,
                    health = 100,
                )
                LanTcpMessage.MatchEvent("HEAL", playerId, playerId, 100, message = "${p.summary.callsign} used Medical Kit")
            }
            LanActionType.HEAL_FIRST_AID -> {
                if (!p.summary.alive || p.summary.downed || p.summary.firstAidKits <= 0 || p.summary.health >= 75) return null
                val nextHp = (p.summary.health + 75).coerceAtMost(75)
                p.summary = p.summary.copy(firstAidKits = p.summary.firstAidKits - 1, health = nextHp)
                LanTcpMessage.MatchEvent("HEAL", playerId, playerId, 75, message = "${p.summary.callsign} used First-Aid Kit")
            }
            LanActionType.HEAL_BANDAGE -> {
                if (!p.summary.alive || p.summary.downed || p.summary.bandages <= 0 || p.summary.health >= 75) return null
                val nextHp = (p.summary.health + 15).coerceAtMost(75)
                p.summary = p.summary.copy(bandages = p.summary.bandages - 1, health = nextHp)
                LanTcpMessage.MatchEvent("HEAL", playerId, playerId, 15, message = "${p.summary.callsign} used Bandage")
            }
            LanActionType.HEAL_ENERGY -> {
                if (!p.summary.alive || p.summary.downed || p.summary.energyDrinks <= 0 || p.summary.boost >= 100) return null
                p.summary = p.summary.copy(
                    energyDrinks = p.summary.energyDrinks - 1,
                    boost = (p.summary.boost + 40).coerceAtMost(100),
                )
                LanTcpMessage.MatchEvent("HEAL", playerId, playerId, 40, message = "${p.summary.callsign} used Energy Drink")
            }
            LanActionType.HEAL_SHIELD_CELL -> {
                if (!p.summary.alive || p.summary.downed || p.summary.shieldCells <= 0 || p.summary.shield >= 50) return null
                p.summary = p.summary.copy(
                    shieldCells = p.summary.shieldCells - 1,
                    shield = (p.summary.shield + 35).coerceAtMost(50),
                )
                LanTcpMessage.MatchEvent("HEAL", playerId, playerId, 35, message = "${p.summary.callsign} used Shield Cell")
            }
            LanActionType.HEAL_ARMOR_REPAIR -> {
                if (!p.summary.alive || p.summary.downed || p.summary.armorKits <= 0 || p.summary.armor >= 100) return null
                p.summary = p.summary.copy(
                    armorKits = p.summary.armorKits - 1,
                    armor = (p.summary.armor + 50).coerceAtMost(100),
                )
                LanTcpMessage.MatchEvent("HEAL", playerId, playerId, 50, message = "${p.summary.callsign} used Armor Repair Kit")
            }
            LanActionType.LOOT_PICKUP -> {
                if (!p.summary.alive || p.summary.downed) return null
                val targetId = req.targetId ?: return null
                val idx = loot.indexOfFirst { it.lootId == targetId && it.claimedByPlayerId == null && it.kind != "DEATH_CRATE" }
                if (idx < 0 || !claimedLootIds.add(targetId)) return null
                val item = loot[idx]
                loot[idx] = item.copy(claimedByPlayerId = playerId)
                when (item.kind) {
                    "MEDKIT" -> p.summary = p.summary.copy(medkits = p.summary.medkits + 1)
                    "FIRST_AID" -> p.summary = p.summary.copy(firstAidKits = p.summary.firstAidKits + 1)
                    "BANDAGE" -> p.summary = p.summary.copy(bandages = p.summary.bandages + 1)
                    "ENERGY" -> p.summary = p.summary.copy(energyDrinks = p.summary.energyDrinks + 1)
                    "SHIELD" -> p.summary = p.summary.copy(shieldCells = p.summary.shieldCells + 1)
                    "ARMOR_KIT" -> p.summary = p.summary.copy(armorKits = p.summary.armorKits + 1)
                    "ARMOR" -> p.summary = p.summary.copy(armor = (p.summary.armor + item.amount).coerceAtMost(100))
                    "AMMO" -> p.summary = p.summary.copy(ammoInMag = weapon.baseStats.magCapacity)
                }
                LanTcpMessage.MatchEvent("LOOT", playerId, item.lootId, item.amount, message = "${p.summary.callsign} looted ${item.label}")
            }
            LanActionType.LOOT_DEATH_CRATE -> {
                if (!p.summary.alive || p.summary.downed) return null
                val targetId = req.targetId ?: return null
                val idx = loot.indexOfFirst { it.lootId == targetId && it.claimedByPlayerId == null && it.kind == "DEATH_CRATE" }
                if (idx < 0 || !claimedLootIds.add(targetId)) return null
                val item = loot[idx]
                loot[idx] = item.copy(claimedByPlayerId = playerId)
                p.summary = p.summary.copy(
                    medkits = p.summary.medkits + 1,
                    shieldCells = p.summary.shieldCells + 1,
                    ammoInMag = weapon.baseStats.magCapacity,
                )
                LanTcpMessage.MatchEvent("LOOT", playerId, item.lootId, 1, message = "${p.summary.callsign} looted ${item.label}")
            }
            LanActionType.REQUEST_REVIVE -> {
                if (!p.summary.downed) return null
                LanTcpMessage.MatchEvent("INFO", playerId, message = "${p.summary.callsign} requested a revive!")
            }
            LanActionType.REVIVE_TEAMMATE -> {
                if (!p.summary.alive || p.summary.downed) return null
                val target = req.targetId?.let { players[it] } ?: return null
                if (target.summary.playerId == playerId || !target.summary.downed) return null
                if (config.mode.supportsTeams && target.summary.team != p.summary.team) return null
                target.summary = target.summary.copy(alive = true, downed = false, health = 25)
                LanTcpMessage.MatchEvent("REVIVE", playerId, target.summary.playerId, 25, message = "${p.summary.callsign} revived ${target.summary.callsign}!")
            }
            LanActionType.TRIGGER_RECALL_STATION -> {
                if (!p.summary.alive || p.summary.downed || recallStationCharges <= 0) return null
                val target = req.targetId?.let { players[it] } ?: return null
                if (target.summary.alive || target.summary.downed || !target.summary.recallAvailable) return null
                if (config.mode.supportsTeams && target.summary.team != p.summary.team) return null
                recallStationCharges -= 1
                val tw = WeaponCatalog.weaponById(target.summary.weaponId)
                target.summary = target.summary.copy(
                    alive = true,
                    downed = false,
                    health = 100,
                    armor = 0,
                    shield = 0,
                    boost = 0,
                    ammoInMag = tw.baseStats.magCapacity,
                    recallAvailable = false,
                )
                LanTcpMessage.MatchEvent("RECALL", playerId, target.summary.playerId, 1, message = "${p.summary.callsign} recalled ${target.summary.callsign}!")
            }
            LanActionType.RESPAWN -> {
                if (config.mode == GameMode.BATTLE_ROYALE || p.summary.alive) return null
                if (nowMs >= p.respawnAtMs) {
                    p.summary = p.summary.copy(alive = true, downed = false, health = 100, armor = 50, shield = 25, boost = 0, ammoInMag = weapon.baseStats.magCapacity)
                    LanTcpMessage.MatchEvent("RESPAWN", playerId, playerId, message = "${p.summary.callsign} respawned")
                } else null
            }
        }
    }

    /** Prevents duplicate end-of-match reward payout across repeated requests. */
    @Synchronized
    fun claimMatchRewardsOnce(): Boolean {
        if (phase != MatchPhase.FINISHED || rewardsIssued) return false
        rewardsIssued = true
        return true
    }

    @Synchronized
    fun createChatMessage(
        senderId: Int,
        scope: ChatScope,
        text: String,
        callout: QuickCalloutType? = null,
        pingX: Float? = null,
        pingY: Float? = null,
        nowMs: Long = System.currentTimeMillis(),
    ): LanChatMessage? {
        val sender = players[senderId]?.summary ?: return null
        val cleanText = (callout?.message ?: LanValidators.sanitizeChatText(text)).ifBlank { return null }
        return LanChatMessage(
            id = nextChatId++,
            senderId = senderId,
            senderName = sender.callsign,
            senderTeam = sender.team,
            scope = scope,
            text = cleanText,
            callout = callout,
            pingX = pingX,
            pingY = pingY,
            timestampMs = nowMs,
        )
    }

    @Synchronized
    fun tick(nowMs: Long = System.currentTimeMillis()): List<LanTcpMessage.MatchEvent> {
        serverTick += 1L
        if (phase != MatchPhase.ACTIVE) return emptyList()

        val events = mutableListOf<LanTcpMessage.MatchEvent>()
        val elapsedSec = ((nowMs - matchStartedAtMs) / 1000L).toInt().coerceAtLeast(0)
        remainingSec = (config.durationSec - elapsedSec).coerceAtLeast(0)

        // Auto-respawn ready players outside BR
        if (config.mode != GameMode.BATTLE_ROYALE) {
            players.values.forEach { p ->
                if (!p.summary.alive && p.respawnAtMs > 0L && nowMs >= p.respawnAtMs) {
                    val w = WeaponCatalog.weaponById(p.summary.weaponId)
                    p.summary = p.summary.copy(alive = true, downed = false, health = 100, armor = 50, ammoInMag = w.baseStats.magCapacity)
                    p.respawnAtMs = 0L
                    events.add(LanTcpMessage.MatchEvent("RESPAWN", p.summary.playerId, p.summary.playerId, message = "${p.summary.callsign} respawned"))
                }
            }
        }

        // 5-phase Battle Royale Safe Zone shrink
        if (config.safeZoneEnabled || config.mode == GameMode.BATTLE_ROYALE) {
            val frac = (elapsedSec.toFloat() / config.durationSec.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
            val phaseIdx = (frac * 5f).toInt().coerceIn(0, 4)
            val radius = (1.0f - frac * 0.85f).coerceIn(0.15f, 1.0f)
            val dmgTick = if (phaseIdx == 0) 0 else phaseIdx * 3
            zone = LanZoneState(phaseIndex = phaseIdx, radiusNorm = radius, damagePerTick = dmgTick, shrinking = true)
            if (dmgTick > 0 && nowMs - lastZoneDamageMs >= 2000L) {
                lastZoneDamageMs = nowMs
                players.values.forEach { p ->
                    if (p.summary.alive) {
                        val dx = p.summary.xNorm - 0.5f
                        val dy = p.summary.yNorm - 0.5f
                        if (dx * dx + dy * dy > radius * radius * 0.25f) {
                            val hp = (p.summary.health - dmgTick).coerceAtLeast(0)
                            p.summary = p.summary.copy(health = hp, alive = hp > 0)
                            events.add(LanTcpMessage.MatchEvent("ZONE", 0, p.summary.playerId, dmgTick, message = "${p.summary.callsign} took -$dmgTick zone dmg"))
                        }
                    }
                }
            }
        }

        checkVictoryLocked()?.let { events.add(it) }
        return events
    }

    private fun checkVictoryLocked(): LanTcpMessage.MatchEvent? {
        if (phase != MatchPhase.ACTIVE) return null
        val winner = when {
            config.mode.supportsTeams && redScore >= config.scoreLimit -> "TEAM RED WINS"
            config.mode.supportsTeams && blueScore >= config.scoreLimit -> "TEAM BLUE WINS"
            !config.mode.supportsTeams && players.values.any { it.summary.kills >= config.scoreLimit } -> {
                val top = players.values.maxByOrNull { it.summary.kills }?.summary?.callsign ?: "CHAMPION"
                "$top WINS"
            }
            remainingSec <= 0 -> when {
                config.mode.supportsTeams && redScore > blueScore -> "TEAM RED WINS"
                config.mode.supportsTeams && blueScore > redScore -> "TEAM BLUE WINS"
                config.mode.supportsTeams -> "DRAW MATCH"
                else -> {
                    val top = players.values.maxByOrNull { it.summary.score }?.summary?.callsign ?: "CHAMPION"
                    "$top WINS"
                }
            }
            else -> null
        } ?: return null

        phase = MatchPhase.FINISHED
        winnerLabel = winner
        return LanTcpMessage.MatchEvent("VICTORY", message = winner)
    }

    @Synchronized
    fun buildUdpSnapshot(): LanUdpSnapshotPacket = LanUdpSnapshotPacket(
        serverTick = serverTick,
        remainingSec = remainingSec,
        redScore = redScore,
        blueScore = blueScore,
        peers = players.values.map { p ->
            RemotePeerFrame(
                playerId = p.summary.playerId,
                yawDeg = p.summary.yawDeg,
                pitchDeg = p.summary.pitchDeg,
                xNorm = p.summary.xNorm,
                yNorm = p.summary.yNorm,
                health = p.summary.health,
                alive = p.summary.alive,
            )
        },
    )

    @Synchronized
    fun snapshot(): LanLobbySnapshot = snapshotLocked()

    @Synchronized
    fun playerSummary(playerId: Int): LanPlayerSummary? = players[playerId]?.summary

    @Synchronized
    fun electHostSuccessor(): LanPlayerSummary? =
        HostMigrationSelector.selectSuccessor(players.values.map { it.summary }, departingHostId = 1)

    @Synchronized
    fun restoreFromMigration(snapshot: LanLobbySnapshot, newHostId: Int) {
        phase = snapshot.phase
        config = snapshot.config
        redScore = snapshot.redScore
        blueScore = snapshot.blueScore
        remainingSec = snapshot.remainingSec
        winnerLabel = snapshot.winnerLabel
        serverTick = snapshot.serverTick
        zone = snapshot.zone
        loot.clear()
        loot.addAll(snapshot.loot)
        players.clear()
        val now = System.currentTimeMillis()
        snapshot.players.forEach { p ->
            players[p.playerId] = PlayerInternal(
                summary = p.copy(isHost = p.playerId == newHostId),
                reconnectToken = "mig-${snapshot.sessionId}-${p.playerId}",
                lastHeartbeatMs = now,
            )
        }
        nextPlayerId = (players.keys.maxOrNull() ?: 1) + 1
    }

    private fun snapshotLocked(): LanLobbySnapshot = LanLobbySnapshot(
        sessionId = sessionId,
        roomCode = roomCode,
        hostIp = hostIp,
        tcpPort = tcpPort,
        udpPort = udpPort,
        phase = phase,
        config = config,
        players = players.values.map { it.summary },
        loot = loot.toList(),
        zone = zone,
        redScore = redScore,
        blueScore = blueScore,
        remainingSec = remainingSec,
        winnerLabel = winnerLabel,
        serverTick = serverTick,
    )
}
