package com.promyth74.armax.core.common

import kotlinx.serialization.Serializable

@Serializable
enum class ArmaxMenuTheme(
    val label: String,
    val bgHex: Long,
    val surfaceHex: Long,
    val elevatedHex: Long,
    val borderHex: Long,
    val secondaryAccentHex: Long,
    val glassAlpha: Float,
) {
    OBSIDIAN_TACTICAL("Obsidian Tactical", 0xFF0B0D11L, 0xFF141820L, 0xFF1E232EL, 0xFF2D3545L, 0xFF2CE6D6L, 0.80f),
    NEON_CYBER("Neon Cyber", 0xFF070814L, 0xFF101326L, 0xFF191F3BL, 0xFF334073L, 0xFF00F0FFL, 0.72f),
    ARCTIC_RECON("Arctic Recon", 0xFF0E141AL, 0xFF17212BL, 0xFF223140L, 0xFF385069L, 0xFF7AD7F0L, 0.78f),
    DESERT_STRIKE("Desert Strike", 0xFF13110CL, 0xFF1E1A12L, 0xFF2B251AL, 0xFF473C29L, 0xFFF5B942L, 0.82f),
    PHANTOM_STEALTH("Phantom Stealth", 0xFF090A0CL, 0xFF111317L, 0xFF191C22L, 0xFF282D37L, 0xFF9EA9BDL, 0.86f),
}

@Serializable
enum class ArmaxAccentColor(val label: String, val hex: Long) {
    CRIMSON("Crimson", 0xFFFF3B47L),
    HOLO_CYAN("Holo Cyan", 0xFF2CE6D6L),
    AMBER_STRIKE("Amber Strike", 0xFFF5B942L),
    EMERALD_OPS("Emerald Ops", 0xFF3DDC84L),
    VIOLET_PULSE("Violet Pulse", 0xFFB36BFFL),
    SOLAR_GOLD("Solar Gold", 0xFFFFD166L),
}

@Serializable
enum class ArmaxFontPreset(val label: String, val familyKey: String) {
    TACTICAL_SANS("Tactical Sans", "sans"),
    CYBER_MONO("Cyber Mono", "mono"),
    COMMAND_SERIF("Command Serif", "serif"),
    COMPACT_CLEAN("Compact Clean", "default"),
    CUSTOM_IMPORTED("Custom SAF Font", "custom"),
}

@Serializable
enum class CrosshairStyle(val label: String) {
    TACTICAL_CROSS("Cross"),
    PRECISION_DOT("Dot"),
    CHEVRON("Chevron"),
    CIRCLE_DOT("Circle+Dot"),
    DYNAMIC_BRACKET("Brackets"),
}

@Serializable
data class CrosshairConfig(
    val style: CrosshairStyle = CrosshairStyle.TACTICAL_CROSS,
    val colorHex: Long = 0xFF2CE6D6L,
    val sizeScale: Float = 1.0f,
    val gapPx: Float = 8f,
    val thicknessPx: Float = 2.6f,
    val opacity: Float = 0.92f,
    val showCenterDot: Boolean = true,
) {
    fun clamped(): CrosshairConfig = copy(
        sizeScale = sizeScale.coerceIn(0.6f, 1.8f),
        gapPx = gapPx.coerceIn(2f, 20f),
        thicknessPx = thicknessPx.coerceIn(1.5f, 5.5f),
        opacity = opacity.coerceIn(0.25f, 1.0f),
    )
}

@Serializable
enum class RadarRotationMode(val label: String) {
    HEADING_UP("Heading Up"),
    NORTH_UP("North Up"),
}

@Serializable
data class RadarSettings(
    val radarEnabled: Boolean = true,
    val compassEnabled: Boolean = true,
    val rotationMode: RadarRotationMode = RadarRotationMode.HEADING_UP,
    val rangeMeters: Int = 60,
    val opacity: Float = 0.85f,
    val showSafeZoneRing: Boolean = true,
    val showTeammatePings: Boolean = true,
    val showEnemyBlips: Boolean = true,
) {
    fun clamped(): RadarSettings = copy(
        rangeMeters = rangeMeters.coerceIn(25, 160),
        opacity = opacity.coerceIn(0.25f, 1.0f),
    )
}

/**
 * All 18 customizable in-match HUD controls required by Prompt 12.
 */
@Serializable
enum class HudControlId(
    val label: String,
    val isInteractive: Boolean,
    val defaultX: Float,
    val defaultY: Float,
    val defaultScale: Float = 1.0f,
) {
    FIRE("FIRE", true, 0.90f, 0.78f, 1.15f),
    ADS("ADS", true, 0.79f, 0.67f, 1.0f),
    RELOAD("RELOAD", true, 0.80f, 0.85f, 0.95f),
    SWAP("SWAP", true, 0.69f, 0.86f, 0.92f),
    JUMP("JUMP", true, 0.91f, 0.56f, 0.92f),
    CROUCH("CROUCH", true, 0.82f, 0.54f, 0.92f),
    SPRINT("SPRINT", true, 0.10f, 0.62f, 0.95f),
    HEAL("HEAL", true, 0.10f, 0.76f, 0.95f),
    INVENTORY("BAG", true, 0.20f, 0.86f, 0.92f),
    MAP("MAP", true, 0.17f, 0.20f, 0.88f),
    RADAR("RADAR", false, 0.08f, 0.18f, 1.0f),
    HEALTH("HP", false, 0.14f, 0.90f, 1.0f),
    SHIELD("SHD", false, 0.29f, 0.90f, 0.95f),
    AMMO("AMMO", false, 0.54f, 0.89f, 1.0f),
    KILL_FEED("FEED", false, 0.88f, 0.24f, 0.92f),
    TEAM_SCORE("SCORE", false, 0.50f, 0.11f, 0.95f),
    MATCH_TIMER("TIMER", false, 0.63f, 0.11f, 0.92f),
    COMPASS("COMPASS", false, 0.50f, 0.05f, 0.95f),
}

@Serializable
enum class HudHandedness(val label: String) {
    RIGHT_HANDED("Right-Handed"),
    LEFT_HANDED("Left-Handed"),
}

@Serializable
data class HudElementPlacement(
    val xNorm: Float,
    val yNorm: Float,
    val scale: Float = 1.0f,
    val opacity: Float = 0.90f,
    val visible: Boolean = true,
) {
    fun clamped(): HudElementPlacement = copy(
        xNorm = xNorm.coerceIn(0.05f, 0.95f),
        yNorm = yNorm.coerceIn(0.05f, 0.95f),
        scale = scale.coerceIn(0.60f, 1.60f),
        opacity = opacity.coerceIn(0.20f, 1.00f),
    )

    fun mirrored(): HudElementPlacement = copy(xNorm = (1.0f - xNorm).coerceIn(0.05f, 0.95f))
}

@Serializable
enum class HudLayoutPreset(val label: String, val subtitle: String) {
    TACTICAL_2_FINGER("Tactical 2-Finger", "Balanced thumbs layout"),
    CLAW_3_FINGER("Claw 3-Finger", "Left-index Fire & fast ADS"),
    PRO_4_FINGER("Pro 4-Finger", "Split Fire/ADS + Crouch/Jump claw"),
    LEFTY_ASSAULT("Left-Handed", "Mirrored controls for left-thumb fire"),
}

@Serializable
data class HudLayoutConfig(
    val name: String = "Tactical 2-Finger",
    val preset: HudLayoutPreset = HudLayoutPreset.TACTICAL_2_FINGER,
    val handedness: HudHandedness = HudHandedness.RIGHT_HANDED,
    val globalOpacity: Float = 0.90f,
    val placements: Map<String, HudElementPlacement> = defaultPlacementsFor(HudLayoutPreset.TACTICAL_2_FINGER),
) {
    fun placementOf(id: HudControlId): HudElementPlacement {
        val base = placements[id.name] ?: HudElementPlacement(id.defaultX, id.defaultY, id.defaultScale, globalOpacity)
        return base.clamped()
    }

    fun updatePlacement(id: HudControlId, next: HudElementPlacement): HudLayoutConfig =
        copy(placements = placements + (id.name to next.clamped()))

    fun withHandedness(target: HudHandedness): HudLayoutConfig {
        if (target == handedness) return this
        val mirroredMap = placements.mapValues { (key, value) ->
            val id = HudControlId.entries.firstOrNull { it.name == key }
            // Keep top-center telemetry symmetric; mirror thumb & shoulder controls
            if (id in setOf(HudControlId.COMPASS, HudControlId.TEAM_SCORE)) value else value.mirrored()
        }
        return copy(handedness = target, placements = mirroredMap)
    }

    companion object {
        fun defaultPlacementsFor(preset: HudLayoutPreset): Map<String, HudElementPlacement> {
            val base = HudControlId.entries.associate { id ->
                id.name to HudElementPlacement(id.defaultX, id.defaultY, id.defaultScale, 0.90f)
            }.toMutableMap()

            when (preset) {
                HudLayoutPreset.TACTICAL_2_FINGER -> Unit
                HudLayoutPreset.CLAW_3_FINGER -> {
                    base[HudControlId.FIRE.name] = HudElementPlacement(0.11f, 0.36f, 1.15f, 0.92f)
                    base[HudControlId.ADS.name] = HudElementPlacement(0.89f, 0.68f, 1.08f, 0.92f)
                    base[HudControlId.CROUCH.name] = HudElementPlacement(0.80f, 0.72f, 0.98f, 0.90f)
                    base[HudControlId.JUMP.name] = HudElementPlacement(0.91f, 0.52f, 0.98f, 0.90f)
                }
                HudLayoutPreset.PRO_4_FINGER -> {
                    base[HudControlId.FIRE.name] = HudElementPlacement(0.11f, 0.35f, 1.16f, 0.90f)
                    base[HudControlId.ADS.name] = HudElementPlacement(0.89f, 0.35f, 1.08f, 0.90f)
                    base[HudControlId.CROUCH.name] = HudElementPlacement(0.90f, 0.60f, 1.00f, 0.88f)
                    base[HudControlId.JUMP.name] = HudElementPlacement(0.81f, 0.68f, 1.00f, 0.88f)
                    base[HudControlId.RELOAD.name] = HudElementPlacement(0.74f, 0.82f, 0.96f, 0.88f)
                }
                HudLayoutPreset.LEFTY_ASSAULT -> {
                    HudControlId.entries.forEach { id ->
                        if (id !in setOf(HudControlId.COMPASS, HudControlId.TEAM_SCORE)) {
                            base[id.name] = HudElementPlacement((1f - id.defaultX).coerceIn(0.05f, 0.95f), id.defaultY, id.defaultScale, 0.90f)
                        }
                    }
                }
            }
            return base
        }

        fun forPreset(preset: HudLayoutPreset): HudLayoutConfig = HudLayoutConfig(
            name = preset.label,
            preset = preset,
            handedness = if (preset == HudLayoutPreset.LEFTY_ASSAULT) HudHandedness.LEFT_HANDED else HudHandedness.RIGHT_HANDED,
            globalOpacity = 0.90f,
            placements = defaultPlacementsFor(preset),
        )
    }
}

/**
 * Character customization presets (100% offline procedural operator cards).
 */
@Serializable
data class OperatorPreset(
    val id: String,
    val label: String,
    val roleTag: String,
    val primaryHex: Long,
    val visorHex: Long,
    val priceCredits: Int = 0,
)

object OperatorCatalog {
    val suits: List<OperatorPreset> = listOf(
        OperatorPreset("op_vanguard", "VANGUARD", "ASSAULT", 0xFF28303DL, 0xFF2CE6D6L, 0),
        OperatorPreset("op_phantom", "PHANTOM", "RECON", 0xFF1A1C24L, 0xFFFF3B47L, 0),
        OperatorPreset("op_aegis", "AEGIS", "SUPPORT", 0xFF2B352EL, 0xFF3DDC84L, 450),
        OperatorPreset("op_solaris", "SOLARIS", "STRIKER", 0xFF3C2D1EL, 0xFFF5B942L, 650),
        OperatorPreset("op_valkyrie", "VALKYRIE", "ELITE", 0xFF2A1E3CL, 0xFFB36BFFL, 900),
        OperatorPreset("op_apex", "APEX GOLD", "LEGEND", 0xFF3A3018L, 0xFFFFD166L, 1400),
    )

    val badges: List<String> = listOf("ALPHA", "GHOST", "VIPER", "TITAN", "MYTH", "NOVA")

    fun suitById(id: String): OperatorPreset = suits.firstOrNull { it.id == id } ?: suits.first()
}

/**
 * Pure-Kotlin mission & Battle Pass definitions backed by real local stats.
 */
data class MissionDefinition(
    val id: String,
    val title: String,
    val category: String, // DAILY, WEEKLY, CAREER
    val target: Int,
    val currentValue: (kills: Int, matches: Int, wins: Int, medsUsed: Int, revives: Int, cratesLooted: Int) -> Int,
    val rewardCredits: Int,
    val rewardShards: Int,
    val rewardXp: Int,
)

data class BattlePassTierDef(
    val tier: Int,
    val requiredXp: Long,
    val title: String,
    val rewardCredits: Int,
    val rewardShards: Int,
)

object ProgressionCatalog {
    val missions: List<MissionDefinition> = listOf(
        MissionDefinition("m_first_blood", "First Deployment", "DAILY", 1, { _, m, _, _, _, _ -> m }, 120, 20, 100),
        MissionDefinition("m_elim_5", "Tactical Eliminations (5)", "DAILY", 5, { k, _, _, _, _, _ -> k }, 200, 35, 160),
        MissionDefinition("m_med_2", "Field Medic (2 Meds)", "DAILY", 2, { _, _, _, med, _, _ -> med }, 150, 25, 120),
        MissionDefinition("m_crate_3", "Supply Scavenger (3 Crates)", "WEEKLY", 3, { _, _, _, _, _, c -> c }, 250, 40, 200),
        MissionDefinition("m_revive_1", "No Operator Left Behind", "WEEKLY", 1, { _, _, _, _, r, _ -> r }, 300, 50, 250),
        MissionDefinition("m_elim_25", "Sharpshooter Veteran (25)", "CAREER", 25, { k, _, _, _, _, _ -> k }, 500, 100, 400),
        MissionDefinition("m_win_5", "Squad Champion (5 Wins)", "CAREER", 5, { _, _, w, _, _, _ -> w }, 750, 150, 600),
    )

    val battlePassTiers: List<BattlePassTierDef> = (1..20).map { tier ->
        val label = when {
            tier == 1 -> "Phantom Calling Card"
            tier == 5 -> "Holo Cyan Accent Unlock"
            tier == 10 -> "Epic Supply Bundle"
            tier == 15 -> "Valkyrie Emblem"
            tier == 20 -> "Apex Legend Title"
            else -> "Tier $tier Tactical Drop"
        }
        BattlePassTierDef(
            tier = tier,
            requiredXp = (tier - 1) * 200L,
            title = label,
            rewardCredits = 100 + tier * 25,
            rewardShards = 15 + tier * 5,
        )
    }
}
