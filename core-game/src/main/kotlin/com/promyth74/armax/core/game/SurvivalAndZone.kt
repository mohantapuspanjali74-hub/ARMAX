package com.promyth74.armax.core.game

import kotlin.math.max
import kotlin.math.min

enum class LifeState {
    ALIVE,
    DBNO,
    ELIMINATED,
}

enum class HealItem(
    val label: String,
    val channelSeconds: Float,
    val healthRestore: Int,
    val maxHealthCap: Int,
    val boostRestore: Int,
    val shieldRestore: Int = 0,
    val armorRestore: Int = 0,
) {
    BANDAGE("Bandage", 3.0f, 15, 75, 0),
    MEDKIT("Medical Kit", 6.0f, 100, 100, 0),
    FIRST_AID("First-Aid Kit", 4.5f, 75, 75, 0),
    ENERGY_DRINK("Energy Drink", 3.5f, 0, 100, 40),
    SHIELD_CELL("Shield Cell", 2.5f, 0, 100, 0, shieldRestore = 35),
    ARMOR_REPAIR_KIT("Armor Repair Kit", 3.5f, 0, 100, 0, armorRestore = 50),
}

data class PlayerVitalState(
    val health: Int = 100,
    val maxHealth: Int = 100,
    val armor: Int = 50,
    val maxArmor: Int = 100,
    val boost: Int = 0,
    val lifeState: LifeState = LifeState.ALIVE,
    val bleedOutRemainingSec: Float = 0f,
    val reviveProgressSec: Float = 0f,
    val recallAvailable: Boolean = true,
    val knockCount: Int = 0,
    val shield: Int = 0,
    val maxShield: Int = 50,
)

class SurvivalStateMachine(
    private val baseBleedOutSec: Float = 30.0f,
    private val reviveHoldSec: Float = 5.0f,
    private val squadAliveOnKnock: Boolean = true,
) {
    fun applyDamage(state: PlayerVitalState, rawDamage: Int): PlayerVitalState {
        if (state.lifeState == LifeState.ELIMINATED || rawDamage <= 0) return state
        if (state.lifeState == LifeState.DBNO) {
            val remaining = (state.bleedOutRemainingSec - rawDamage * 0.25f).coerceAtLeast(0f)
            return if (remaining <= 0f) {
                state.copy(health = 0, lifeState = LifeState.ELIMINATED, bleedOutRemainingSec = 0f, reviveProgressSec = 0f)
            } else {
                state.copy(bleedOutRemainingSec = remaining)
            }
        }

        // Layer 1: Energy Shield absorbs first
        val shieldAbsorb = min(state.shield, rawDamage)
        val afterShield = rawDamage - shieldAbsorb
        val newShield = state.shield - shieldAbsorb

        // Layer 2: Armor absorbs 50% of remaining damage until depleted.
        val absorbed = min(state.armor, afterShield / 2)
        val hpDamage = afterShield - absorbed
        val newArmor = state.armor - absorbed
        val newHealth = max(0, state.health - hpDamage)

        return if (newHealth == 0) {
            if (squadAliveOnKnock) {
                val knocks = state.knockCount + 1
                val scaledBleedOut = (baseBleedOutSec / knocks.coerceAtMost(3)).coerceAtLeast(10f)
                state.copy(
                    health = 0,
                    armor = newArmor,
                    shield = newShield,
                    lifeState = LifeState.DBNO,
                    bleedOutRemainingSec = scaledBleedOut,
                    reviveProgressSec = 0f,
                    knockCount = knocks,
                )
            } else {
                state.copy(health = 0, armor = newArmor, shield = newShield, lifeState = LifeState.ELIMINATED)
            }
        } else {
            state.copy(health = newHealth, armor = newArmor, shield = newShield)
        }
    }

    fun tickBleedOut(state: PlayerVitalState, deltaSec: Float): PlayerVitalState {
        if (state.lifeState != LifeState.DBNO || deltaSec <= 0f) return state
        val remaining = (state.bleedOutRemainingSec - deltaSec).coerceAtLeast(0f)
        return if (remaining <= 0f) {
            state.copy(lifeState = LifeState.ELIMINATED, bleedOutRemainingSec = 0f, reviveProgressSec = 0f)
        } else {
            state.copy(bleedOutRemainingSec = remaining)
        }
    }

    fun tickRevive(state: PlayerVitalState, deltaSec: Float): PlayerVitalState {
        if (state.lifeState != LifeState.DBNO || deltaSec <= 0f) return state
        val next = state.reviveProgressSec + deltaSec
        return if (next >= reviveHoldSec) {
            state.copy(
                health = 25,
                lifeState = LifeState.ALIVE,
                bleedOutRemainingSec = 0f,
                reviveProgressSec = 0f,
            )
        } else {
            state.copy(reviveProgressSec = next)
        }
    }

    fun applyHeal(state: PlayerVitalState, item: HealItem): PlayerVitalState {
        if (state.lifeState != LifeState.ALIVE) return state
        val healedHp = if (item.healthRestore > 0) {
            max(state.health, min(item.maxHealthCap, state.health + item.healthRestore))
        } else {
            state.health
        }
        val nextBoost = (state.boost + item.boostRestore).coerceAtMost(100)
        return state.copy(health = healedHp, boost = nextBoost)
    }

    fun triggerRecall(state: PlayerVitalState): PlayerVitalState {
        if (state.lifeState != LifeState.ELIMINATED || !state.recallAvailable) return state
        return state.copy(
            health = 100,
            armor = 0,
            boost = 0,
            lifeState = LifeState.ALIVE,
            bleedOutRemainingSec = 0f,
            reviveProgressSec = 0f,
            recallAvailable = false,
        )
    }
}

data class SafeZonePhase(
    val phaseIndex: Int,
    val radiusMeters: Float,
    val holdSeconds: Float,
    val shrinkSeconds: Float,
    val damagePerSecond: Int,
)

class SafeZoneController(
    val phases: List<SafeZonePhase> = defaultPhases,
) {
    fun phaseAt(index: Int): SafeZonePhase =
        phases[index.coerceIn(0, phases.lastIndex)]

    fun interpolatedRadius(phaseIndex: Int, shrinkProgress: Float): Float {
        val current = phaseAt(phaseIndex)
        val previousRadius = if (phaseIndex <= 0) initialRadiusMeters else phaseAt(phaseIndex - 1).radiusMeters
        val t = shrinkProgress.coerceIn(0f, 1f)
        return previousRadius + (current.radiusMeters - previousRadius) * t
    }

    fun isOutsideZone(distanceFromCenterMeters: Float, currentRadiusMeters: Float): Boolean =
        distanceFromCenterMeters > currentRadiusMeters

    companion object {
        const val initialRadiusMeters: Float = 200f
        val defaultPhases: List<SafeZonePhase> = listOf(
            SafeZonePhase(0, 120f, 40f, 30f, 2),
            SafeZonePhase(1, 70f, 30f, 25f, 4),
            SafeZonePhase(2, 35f, 25f, 20f, 7),
            SafeZonePhase(3, 15f, 20f, 15f, 12),
            SafeZonePhase(4, 0f, 15f, 15f, 20),
        )
    }
}
