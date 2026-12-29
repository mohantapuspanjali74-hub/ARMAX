package com.promyth74.armax.core.game

import com.promyth74.armax.core.common.TrackingSpace
import kotlinx.serialization.Serializable

@Serializable
enum class TeamSide(val label: String) {
    NONE("FREE"),
    RED("RED"),
    BLUE("BLUE"),
}

@Serializable
enum class TeamDecisionSource(val label: String) {
    EXPLICIT_ASSIGNMENT("EXPLICIT TEAM"),
    HSV_COLOR_HEURISTIC("HSV COLOR HINT"),
    UNASSIGNED("UNASSIGNED"),
}

@Serializable
enum class CombatHitZone(val label: String, val defaultMultiplier: Float, val isCrit: Boolean) {
    HEAD("HEADSHOT", 2.0f, true),
    TORSO("BODY", 1.0f, false),
    LIMB("LIMB", 0.75f, false),
    MISS("MISS", 0.0f, false),
}

@Serializable
data class HitboxConfig(
    val headRadiusScale: Float = 1.0f,
    val torsoPadding: Float = 0.015f,
    val limbRadius: Float = 0.032f,
    val minConfidence: Float = 0.45f,
    val includeLimbs: Boolean = true,
    val useColorHeuristicFallback: Boolean = false,
)

@Serializable
data class CombatHitEvent(
    val eventId: Long,
    val timestampMs: Long,
    val shooterId: String,
    val shooterTeam: TeamSide,
    val targetTrackId: Int?,
    val targetTeam: TeamSide,
    val teamDecisionSource: TeamDecisionSource,
    val hitZone: CombatHitZone,
    val isCrit: Boolean,
    val damage: Int,
    val blockedByFriendlyFire: Boolean,
    val crosshairX: Float,
    val crosshairY: Float,
    val confidence: Float,
    val trackingSpace: TrackingSpace = TrackingSpace.SCREEN_SPACE_2D,
)

@Serializable
data class EliminationNotification(
    val targetTrackId: Int,
    val targetTeam: TeamSide,
    val hitZone: CombatHitZone,
    val timestampMs: Long,
    val message: String,
)

data class TeamDecision(
    val effectiveTeam: TeamSide,
    val source: TeamDecisionSource,
    val friendlyFireBlocked: Boolean,
)

/**
 * Team identification policy:
 * 1) Explicit team assignment is ALWAYS the primary authority.
 * 2) Optional HSV torso color sampling is strictly a secondary heuristic fallback.
 * Never relies on raw RGB values because clothing and lighting vary wildly.
 */
object TeamHitPolicy {
    fun evaluate(
        shooterTeam: TeamSide,
        explicitTargetTeam: TeamSide,
        hsvColorHint: TeamSide,
        friendlyFireEnabled: Boolean,
        allowColorHeuristicFallback: Boolean,
    ): TeamDecision {
        val (resolvedTeam, source) = when {
            explicitTargetTeam != TeamSide.NONE -> explicitTargetTeam to TeamDecisionSource.EXPLICIT_ASSIGNMENT
            allowColorHeuristicFallback && hsvColorHint != TeamSide.NONE -> hsvColorHint to TeamDecisionSource.HSV_COLOR_HEURISTIC
            else -> TeamSide.NONE to TeamDecisionSource.UNASSIGNED
        }

        val isSameTeam = shooterTeam != TeamSide.NONE &&
            resolvedTeam != TeamSide.NONE &&
            shooterTeam == resolvedTeam
        val blocked = isSameTeam && !friendlyFireEnabled

        return TeamDecision(
            effectiveTeam = resolvedTeam,
            source = source,
            friendlyFireBlocked = blocked,
        )
    }
}

/**
 * Interface for match hit authority (local offline authority now; LAN host authority in Phase 5+).
 */
interface MatchAuthority {
    fun submitHit(event: CombatHitEvent): EliminationNotification?
    fun healthOf(trackId: Int): Int
    fun reset()
}

class LocalMatchAuthority(
    private val maxHp: Int = 100,
) : MatchAuthority {
    private val hpMap = mutableMapOf<Int, Int>()
    var totalHits: Int = 0
        private set
    var totalHeadshots: Int = 0
        private set
    var totalEliminations: Int = 0
        private set
    var totalBlockedFriendly: Int = 0
        private set

    override fun healthOf(trackId: Int): Int = hpMap.getOrPut(trackId) { maxHp }

    override fun submitHit(event: CombatHitEvent): EliminationNotification? {
        if (event.targetTrackId == null || event.hitZone == CombatHitZone.MISS) return null
        if (event.blockedByFriendlyFire) {
            totalBlockedFriendly += 1
            return null
        }

        val id = event.targetTrackId
        val before = hpMap.getOrPut(id) { maxHp }
        val after = (before - event.damage).coerceAtLeast(0)
        hpMap[id] = after
        totalHits += 1
        if (event.hitZone == CombatHitZone.HEAD) totalHeadshots += 1

        if (after == 0 && before > 0) {
            totalEliminations += 1
            // Reset virtual target HP after brief cycle so arena stays testable
            hpMap[id] = maxHp
            val label = if (event.hitZone == CombatHitZone.HEAD) "HEADSHOT ELIMINATION" else "ELIMINATED"
            return EliminationNotification(
                targetTrackId = id,
                targetTeam = event.targetTeam,
                hitZone = event.hitZone,
                timestampMs = event.timestampMs,
                message = "$label • T-$id (${event.targetTeam.label})",
            )
        }
        return null
    }

    override fun reset() {
        hpMap.clear()
        totalHits = 0
        totalHeadshots = 0
        totalEliminations = 0
        totalBlockedFriendly = 0
    }
}
