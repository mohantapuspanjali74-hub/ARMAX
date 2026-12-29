package com.promyth74.armax.core.game

import kotlinx.serialization.Serializable

enum class WeaponAnimPhase {
    IDLE,
    FIRE,
    RELOAD,
    SWITCH,
}

@Serializable
data class WeaponRuntimeSlot(
    val build: BlasterBuild,
    val magAmmo: Int,
    val magCapacity: Int,
    val reserveAmmo: Int,
    val totalShotsFired: Int = 0,
    val totalHits: Int = 0,
) {
    val isEmpty: Boolean get() = magAmmo <= 0
    val canReload: Boolean get() = magAmmo < magCapacity && reserveAmmo > 0
}

enum class FireAttemptStatus {
    FIRED,
    COOLDOWN,
    RELOADING,
    SWITCHING,
    EMPTY_MAG,
    PLAYER_DOWN,
}

data class FireAttemptResult(
    val status: FireAttemptStatus,
    val weapon: WeaponDefinition,
    val stats: WeaponStats,
    val scopeTier: ScopeTier,
    val skin: WeaponSkin,
    val pelletCount: Int = 0,
    val splashRadiusNorm: Float = 0f,
    val appliedSpreadDeg: Float = 0f,
    val recoilKick: Float = 0f,
    val remainingMag: Int = 0,
    val remainingReserve: Int = 0,
)

/**
 * Complete data-driven weapon & combat session engine for all 30 ARMAX weapons:
 * - Primary / secondary slot switching (cancels reload safely)
 * - Fire-rate RPM gating & 3-round burst queue
 * - Magazine + reserve ammunition & timed reload progress
 * - Recoil buildup & recovery + weapon animation phase
 * - Integrated virtual survival vitals (Damage, DBNO, Revive, Death, Respawn/Recall)
 */
class CombatSessionEngine(
    initialPrimary: BlasterBuild,
    initialSecondary: BlasterBuild = BlasterBuild("pis_tactical"),
    private val balance: WeaponBalanceConfig = WeaponBalanceConfig(),
    private val survivalMachine: SurvivalStateMachine = SurvivalStateMachine(
        baseBleedOutSec = 20f,
        reviveHoldSec = 4f,
        squadAliveOnKnock = false,
    ),
) {
    private val slots = mutableListOf(
        createSlot(initialPrimary),
        createSlot(initialSecondary),
    )

    var activeSlotIndex: Int = 0
        private set

    var animPhase: WeaponAnimPhase = WeaponAnimPhase.IDLE
        private set

    var lastFireTimeMs: Long = 0L
        private set

    var recoilAccum: Float = 0f
        private set

    var reloadElapsedSec: Float = 0f
        private set

    var reloadTotalSec: Float = 0f
        private set

    var switchRemainingSec: Float = 0f
        private set

    var fireAnimTimerSec: Float = 0f
        private set

    var burstRemaining: Int = 0
        private set

    private var burstNextShotMs: Long = 0L

    var vitals: PlayerVitalState = PlayerVitalState(health = 100, maxHealth = 100, armor = 50, maxArmor = 100)
        private set

    var deaths: Int = 0
        private set

    var respawns: Int = 0
        private set

    val activeSlot: WeaponRuntimeSlot get() = slots[activeSlotIndex]
    val secondarySlot: WeaponRuntimeSlot get() = slots[(activeSlotIndex + 1) % slots.size]
    val allSlots: List<WeaponRuntimeSlot> get() = slots.toList()

    val activeWeapon: WeaponDefinition get() = WeaponCatalog.weaponById(activeSlot.build.frameId)
    val activeSkin: WeaponSkin get() = WeaponCatalog.resolveSkin(activeSlot.build)
    val activeStatsAndScope: Pair<WeaponStats, ScopeTier>
        get() = WeaponCatalog.computeEffectiveStats(activeSlot.build, balance)

    val reloadProgress: Float
        get() = if (animPhase == WeaponAnimPhase.RELOAD && reloadTotalSec > 0f) {
            (reloadElapsedSec / reloadTotalSec).coerceIn(0f, 1f)
        } else {
            0f
        }

    val switchProgress: Float
        get() {
            val total = activeWeapon.animation.switchTimeSec.coerceAtLeast(0.1f)
            return if (animPhase == WeaponAnimPhase.SWITCH) (switchRemainingSec / total).coerceIn(0f, 1f) else 0f
        }

    fun updateLoadout(primary: BlasterBuild, secondary: BlasterBuild? = null) {
        slots[0] = createSlot(primary)
        if (secondary != null) {
            slots[1] = createSlot(secondary)
        } else if (slots[1].build.frameId == primary.frameId) {
            val fallback = if (primary.frameId == "pis_tactical") "smg_mp5" else "pis_tactical"
            slots[1] = createSlot(BlasterBuild(fallback))
        }
        activeSlotIndex = 0
        cancelTransientStates()
    }

    fun switchWeapon(targetSlotIndex: Int = (activeSlotIndex + 1) % slots.size): Boolean {
        if (targetSlotIndex !in slots.indices || targetSlotIndex == activeSlotIndex) return false
        if (vitals.lifeState != LifeState.ALIVE) return false
        activeSlotIndex = targetSlotIndex
        cancelTransientStates()
        switchRemainingSec = activeWeapon.animation.switchTimeSec.coerceAtLeast(0.12f)
        animPhase = WeaponAnimPhase.SWITCH
        return true
    }

    fun startReload(): Boolean {
        if (vitals.lifeState != LifeState.ALIVE) return false
        if (animPhase == WeaponAnimPhase.RELOAD || animPhase == WeaponAnimPhase.SWITCH) return false
        val slot = activeSlot
        if (!slot.canReload) return false
        val (stats, _) = activeStatsAndScope
        reloadElapsedSec = 0f
        reloadTotalSec = stats.reloadSeconds.coerceAtLeast(0.4f)
        burstRemaining = 0
        animPhase = WeaponAnimPhase.RELOAD
        return true
    }

    fun tryFire(nowMs: Long, isAds: Boolean = false, isBurstFollowUp: Boolean = false): FireAttemptResult {
        val weapon = activeWeapon
        val (stats, scope) = activeStatsAndScope
        val skin = activeSkin
        val slot = activeSlot

        if (vitals.lifeState != LifeState.ALIVE) {
            return FireAttemptResult(FireAttemptStatus.PLAYER_DOWN, weapon, stats, scope, skin, remainingMag = slot.magAmmo, remainingReserve = slot.reserveAmmo)
        }
        if (animPhase == WeaponAnimPhase.SWITCH) {
            return FireAttemptResult(FireAttemptStatus.SWITCHING, weapon, stats, scope, skin, remainingMag = slot.magAmmo, remainingReserve = slot.reserveAmmo)
        }
        if (animPhase == WeaponAnimPhase.RELOAD) {
            return FireAttemptResult(FireAttemptStatus.RELOADING, weapon, stats, scope, skin, remainingMag = slot.magAmmo, remainingReserve = slot.reserveAmmo)
        }
        if (slot.magAmmo <= 0) {
            burstRemaining = 0
            return FireAttemptResult(FireAttemptStatus.EMPTY_MAG, weapon, stats, scope, skin, remainingMag = 0, remainingReserve = slot.reserveAmmo)
        }

        val intervalMs = if (isBurstFollowUp) {
            (stats.fireIntervalMs * 0.65f).toLong().coerceAtLeast(45L)
        } else {
            stats.fireIntervalMs
        }
        if (lastFireTimeMs > 0L && (nowMs - lastFireTimeMs) < intervalMs) {
            return FireAttemptResult(FireAttemptStatus.COOLDOWN, weapon, stats, scope, skin, remainingMag = slot.magAmmo, remainingReserve = slot.reserveAmmo)
        }

        // Execute shot
        val newMag = (slot.magAmmo - 1).coerceAtLeast(0)
        slots[activeSlotIndex] = slot.copy(magAmmo = newMag, totalShotsFired = slot.totalShotsFired + 1)
        lastFireTimeMs = nowMs
        recoilAccum = (recoilAccum + stats.recoilKick * (if (isAds) 0.65f else 1.0f)).coerceAtMost(2.5f)
        fireAnimTimerSec = 0.14f
        animPhase = WeaponAnimPhase.FIRE

        // Schedule remaining rounds in burst if this starts a burst fire
        if (!isBurstFollowUp && weapon.fireMode == FireMode.BURST && newMag > 0) {
            burstRemaining = (weapon.fireMode.burstCount - 1).coerceAtMost(newMag)
            burstNextShotMs = nowMs + (stats.fireIntervalMs * 0.65f).toLong().coerceAtLeast(45L)
        } else if (isBurstFollowUp && burstRemaining > 0) {
            burstRemaining -= 1
            burstNextShotMs = nowMs + (stats.fireIntervalMs * 0.65f).toLong().coerceAtLeast(45L)
        }

        val baseSpread = if (isAds) stats.hipSpreadDeg * 0.35f else stats.hipSpreadDeg
        val appliedSpread = baseSpread + recoilAccum * 1.4f

        return FireAttemptResult(
            status = FireAttemptStatus.FIRED,
            weapon = weapon,
            stats = stats,
            scopeTier = scope,
            skin = skin,
            pelletCount = stats.pelletCount,
            splashRadiusNorm = stats.splashRadiusNorm,
            appliedSpreadDeg = appliedSpread,
            recoilKick = stats.recoilKick,
            remainingMag = newMag,
            remainingReserve = slot.reserveAmmo,
        )
    }

    fun recordHitConfirmed() {
        val s = activeSlot
        slots[activeSlotIndex] = s.copy(totalHits = s.totalHits + 1)
    }

    fun applyIncomingDamage(rawDamage: Int): LifeState {
        val prev = vitals.lifeState
        vitals = survivalMachine.applyDamage(vitals, rawDamage)
        if (prev != LifeState.ELIMINATED && vitals.lifeState == LifeState.ELIMINATED) {
            deaths += 1
            cancelTransientStates()
        }
        return vitals.lifeState
    }

    fun heal(item: HealItem) {
        vitals = survivalMachine.applyHeal(vitals, item)
    }

    fun respawn(keepRecallState: Boolean = false) {
        val nextRecall = if (keepRecallState) vitals.recallAvailable else true
        vitals = PlayerVitalState(
            health = 100,
            maxHealth = 100,
            armor = 50,
            maxArmor = 100,
            lifeState = LifeState.ALIVE,
            recallAvailable = nextRecall,
        )
        // Refill both weapons on fresh respawn
        for (i in slots.indices) {
            slots[i] = createSlot(slots[i].build)
        }
        respawns += 1
        cancelTransientStates()
    }

    fun refillAmmo() {
        for (i in slots.indices) {
            val w = WeaponCatalog.weaponById(slots[i].build.frameId)
            val (stats, _) = WeaponCatalog.computeEffectiveStats(slots[i].build, balance)
            slots[i] = slots[i].copy(
                magAmmo = stats.magCapacity,
                magCapacity = stats.magCapacity,
                reserveAmmo = stats.magCapacity * w.ammoType.defaultReserveMagCount,
            )
        }
    }

    /**
     * Advances timers (reload, switch, fire animation, recoil recovery, queued burst rounds).
     * Returns a [FireAttemptResult] if a queued burst round automatically fired on this tick.
     */
    fun tick(dtSec: Float, nowMs: Long, isAds: Boolean = false): FireAttemptResult? {
        val dt = dtSec.coerceIn(0f, 0.25f)

        // Smooth recoil recovery
        if (recoilAccum > 0f) {
            recoilAccum = (recoilAccum - dt * 2.2f).coerceAtLeast(0f)
        }
        if (fireAnimTimerSec > 0f) {
            fireAnimTimerSec = (fireAnimTimerSec - dt).coerceAtLeast(0f)
            if (fireAnimTimerSec == 0f && animPhase == WeaponAnimPhase.FIRE) {
                animPhase = WeaponAnimPhase.IDLE
            }
        }

        if (animPhase == WeaponAnimPhase.SWITCH) {
            switchRemainingSec = (switchRemainingSec - dt).coerceAtLeast(0f)
            if (switchRemainingSec == 0f) {
                animPhase = WeaponAnimPhase.IDLE
            }
        }

        if (animPhase == WeaponAnimPhase.RELOAD) {
            reloadElapsedSec += dt
            if (reloadElapsedSec >= reloadTotalSec) {
                val s = activeSlot
                val needed = s.magCapacity - s.magAmmo
                val taken = minOf(needed, s.reserveAmmo)
                slots[activeSlotIndex] = s.copy(
                    magAmmo = s.magAmmo + taken,
                    reserveAmmo = s.reserveAmmo - taken,
                )
                reloadElapsedSec = 0f
                reloadTotalSec = 0f
                animPhase = WeaponAnimPhase.IDLE
            }
        }

        if (burstRemaining > 0 && nowMs >= burstNextShotMs && vitals.lifeState == LifeState.ALIVE && animPhase != WeaponAnimPhase.RELOAD && animPhase != WeaponAnimPhase.SWITCH) {
            return tryFire(nowMs = nowMs, isAds = isAds, isBurstFollowUp = true)
        }
        return null
    }

    private fun cancelTransientStates() {
        reloadElapsedSec = 0f
        reloadTotalSec = 0f
        switchRemainingSec = 0f
        fireAnimTimerSec = 0f
        burstRemaining = 0
        animPhase = WeaponAnimPhase.IDLE
    }

    private fun createSlot(build: BlasterBuild): WeaponRuntimeSlot {
        val weapon = WeaponCatalog.weaponById(build.frameId)
        val (stats, _) = WeaponCatalog.computeEffectiveStats(build, balance)
        return WeaponRuntimeSlot(
            build = build,
            magAmmo = stats.magCapacity,
            magCapacity = stats.magCapacity,
            reserveAmmo = stats.magCapacity * weapon.ammoType.defaultReserveMagCount,
        )
    }
}
