package com.promyth74.armax.core.game

import kotlinx.serialization.Serializable

@Serializable
enum class ReticleStyle(val label: String) {
    DOT("DOT"),
    CROSS("CROSS"),
    CHEVRON("CHEVRON"),
    RING_DOT("HOLO RING"),
    MIL_DOT("MIL-DOT"),
    CYBER_HEX("CYBER HEX"),
}

@Serializable
enum class ReticleColorPreset(val label: String, val argb: Long) {
    CRIMSON("Crimson", 0xFFFF3B47L),
    CYAN("Cyan", 0xFF2CE6D6L),
    AMBER("Amber", 0xFFF5B942L),
    EMERALD("Emerald", 0xFF3DDC84L),
    MAGENTA("Magenta", 0xFFFF4FCBL),
    WHITE("White", 0xFFF4F6FAL),
}

@Serializable
enum class ScopeSkinTheme(
    val label: String,
    val housingArgb: Long,
    val bezelArgb: Long,
    val accentArgb: Long,
    val glassTintArgb: Long,
) {
    TACTICAL_DARK("Tactical", 0xFF0A0C10L, 0xFF2D3340L, 0xFF9AA3B5L, 0x10000000L),
    NEON_CYBER("Neon Cyber", 0xFF090C18L, 0xFF1F2A44L, 0xFF00E5FFL, 0x2200E5FFL),
    GOLDEN_ELITE("Golden Elite", 0xFF121008L, 0xFF8C6D1FL, 0xFFFFD54FL, 0x18FFD54FL),
    ARCTIC_ICE("Arctic", 0xFF0B131CL, 0xFF6A8CAAL, 0xFFB8F2FFL, 0x1EB8F2FFL),
    LAVA_CORE("Lava Core", 0xFF140806L, 0xFF6E2012L, 0xFFFF6D00L, 0x1FFF5500L),
    HOLO_GLASS("Holo Glass", 0xFF0C0E1FL, 0xFF5A3F99L, 0xFFC86BFFL, 0x209B5DE5L),
}

@Serializable
enum class AdsControlMode(val label: String) {
    TAP("TAP"),
    HOLD("HOLD"),
    HYBRID("HYBRID"),
}

@Serializable
data class ScopeDefinition(
    val tier: ScopeTier,
    val displayName: String,
    val minZoom: Float,
    val maxZoom: Float,
    val zoomSteps: List<Float>,
    val defaultReticle: ReticleStyle,
    val defaultSensitivityScale: Float,
    val baseVignetteStrength: Float,
    val isFullScreenTube: Boolean,
    val isFuturistic: Boolean,
    val compatibleCategories: Set<WeaponCategory>,
    val glassTintRgb: Triple<Float, Float, Float> = Triple(0f, 0f, 0f),
) {
    val isVariableZoom: Boolean get() = zoomSteps.size > 1
}

@Serializable
data class ScopeCustomization(
    val reticleStyle: ReticleStyle? = null,
    val reticleColor: ReticleColorPreset = ReticleColorPreset.CYAN,
    val reticleSize: Float = 1.0f,
    val scopeSkin: ScopeSkinTheme = ScopeSkinTheme.TACTICAL_DARK,
    val brightness: Float = 1.0f,
    val blurEnabled: Boolean = true,
)

/**
 * Complete data-driven registry of all ARMAX scopes (Red Dot, Holographic, 2x, 3x, 4x, 6x, 8x,
 * Sniper 10x, and Futuristic Custom Scopes) with BGMI/Free Fire-inspired sensitivity & zoom math.
 */
object ScopeCatalog {
    private val allCats = WeaponCategory.entries.toSet()
    private val cqcToMid = setOf(WeaponCategory.ASSAULT_RIFLE, WeaponCategory.SMG, WeaponCategory.PISTOL, WeaponCategory.SHOTGUN, WeaponCategory.SPECIAL)
    private val rifleAndUp = setOf(WeaponCategory.ASSAULT_RIFLE, WeaponCategory.SNIPER, WeaponCategory.SPECIAL)
    private val longRange = setOf(WeaponCategory.SNIPER, WeaponCategory.SPECIAL)

    val definitions: List<ScopeDefinition> = listOf(
        ScopeDefinition(
            tier = ScopeTier.IRON,
            displayName = "Iron Sights",
            minZoom = 1.0f, maxZoom = 1.15f, zoomSteps = listOf(1.1f),
            defaultReticle = ReticleStyle.CROSS,
            defaultSensitivityScale = 1.0f,
            baseVignetteStrength = 0.0f,
            isFullScreenTube = false, isFuturistic = false,
            compatibleCategories = allCats,
        ),
        ScopeDefinition(
            tier = ScopeTier.RED_DOT,
            displayName = "Reflex Red Dot",
            minZoom = 1.25f, maxZoom = 1.25f, zoomSteps = listOf(1.25f),
            defaultReticle = ReticleStyle.DOT,
            defaultSensitivityScale = 0.85f,
            baseVignetteStrength = 0.18f,
            isFullScreenTube = false, isFuturistic = false,
            compatibleCategories = allCats,
        ),
        ScopeDefinition(
            tier = ScopeTier.HOLO,
            displayName = "Holographic Sight",
            minZoom = 1.5f, maxZoom = 1.5f, zoomSteps = listOf(1.5f),
            defaultReticle = ReticleStyle.RING_DOT,
            defaultSensitivityScale = 0.80f,
            baseVignetteStrength = 0.24f,
            isFullScreenTube = false, isFuturistic = false,
            compatibleCategories = cqcToMid + WeaponCategory.SNIPER,
        ),
        ScopeDefinition(
            tier = ScopeTier.SCOPE_2X,
            displayName = "TAC 2x Optic",
            minZoom = 2.0f, maxZoom = 2.0f, zoomSteps = listOf(2.0f),
            defaultReticle = ReticleStyle.CHEVRON,
            defaultSensitivityScale = 0.65f,
            baseVignetteStrength = 0.42f,
            isFullScreenTube = false, isFuturistic = false,
            compatibleCategories = setOf(WeaponCategory.ASSAULT_RIFLE, WeaponCategory.SMG, WeaponCategory.PISTOL, WeaponCategory.SNIPER, WeaponCategory.SPECIAL),
        ),
        ScopeDefinition(
            tier = ScopeTier.SCOPE_3X,
            displayName = "3x Tactical BDC",
            minZoom = 3.0f, maxZoom = 3.0f, zoomSteps = listOf(3.0f),
            defaultReticle = ReticleStyle.CROSS,
            defaultSensitivityScale = 0.50f,
            baseVignetteStrength = 0.54f,
            isFullScreenTube = true, isFuturistic = false,
            compatibleCategories = setOf(WeaponCategory.ASSAULT_RIFLE, WeaponCategory.SMG, WeaponCategory.SNIPER, WeaponCategory.SPECIAL),
        ),
        ScopeDefinition(
            tier = ScopeTier.SCOPE_4X,
            displayName = "Vanguard 4x",
            minZoom = 4.0f, maxZoom = 4.0f, zoomSteps = listOf(4.0f),
            defaultReticle = ReticleStyle.CHEVRON,
            defaultSensitivityScale = 0.38f,
            baseVignetteStrength = 0.66f,
            isFullScreenTube = true, isFuturistic = false,
            compatibleCategories = rifleAndUp,
        ),
        ScopeDefinition(
            tier = ScopeTier.SCOPE_6X,
            displayName = "6x Variable Optic",
            minZoom = 3.0f, maxZoom = 6.0f, zoomSteps = listOf(3.0f, 4.5f, 6.0f),
            defaultReticle = ReticleStyle.MIL_DOT,
            defaultSensitivityScale = 0.28f,
            baseVignetteStrength = 0.78f,
            isFullScreenTube = true, isFuturistic = false,
            compatibleCategories = rifleAndUp,
        ),
        ScopeDefinition(
            tier = ScopeTier.SCOPE_8X,
            displayName = "8x Longbow Optic",
            minZoom = 4.0f, maxZoom = 8.0f, zoomSteps = listOf(4.0f, 6.0f, 8.0f),
            defaultReticle = ReticleStyle.MIL_DOT,
            defaultSensitivityScale = 0.20f,
            baseVignetteStrength = 0.88f,
            isFullScreenTube = true, isFuturistic = false,
            compatibleCategories = longRange,
        ),
        ScopeDefinition(
            tier = ScopeTier.SNIPER,
            displayName = "Apex 10x Sniper",
            minZoom = 5.0f, maxZoom = 10.0f, zoomSteps = listOf(5.0f, 7.5f, 10.0f),
            defaultReticle = ReticleStyle.MIL_DOT,
            defaultSensitivityScale = 0.15f,
            baseVignetteStrength = 0.94f,
            isFullScreenTube = true, isFuturistic = false,
            compatibleCategories = longRange,
        ),
        ScopeDefinition(
            tier = ScopeTier.CYBER_PULSE,
            displayName = "ARX Cyber Optic",
            minZoom = 1.5f, maxZoom = 4.5f, zoomSteps = listOf(1.5f, 3.0f, 4.5f),
            defaultReticle = ReticleStyle.CYBER_HEX,
            defaultSensitivityScale = 0.48f,
            baseVignetteStrength = 0.58f,
            isFullScreenTube = true, isFuturistic = true,
            compatibleCategories = setOf(WeaponCategory.ASSAULT_RIFLE, WeaponCategory.SMG, WeaponCategory.SNIPER, WeaponCategory.SPECIAL),
            glassTintRgb = Triple(0.05f, 0.22f, 0.26f),
        ),
        ScopeDefinition(
            tier = ScopeTier.THERMAL_MONO,
            displayName = "Ion Visor Optic",
            minZoom = 2.0f, maxZoom = 6.0f, zoomSteps = listOf(2.0f, 4.0f, 6.0f),
            defaultReticle = ReticleStyle.RING_DOT,
            defaultSensitivityScale = 0.36f,
            baseVignetteStrength = 0.72f,
            isFullScreenTube = true, isFuturistic = true,
            compatibleCategories = rifleAndUp,
            glassTintRgb = Triple(0.22f, 0.10f, 0.02f),
        ),
    )

    fun forTier(tier: ScopeTier): ScopeDefinition =
        definitions.firstOrNull { it.tier == tier } ?: definitions.first()

    fun isCompatible(tier: ScopeTier, category: WeaponCategory): Boolean =
        category in forTier(tier).compatibleCategories

    fun compatibleScopesFor(category: WeaponCategory): List<ScopeDefinition> =
        definitions.filter { category in it.compatibleCategories }

    fun defaultSensitivities(): Map<String, Float> =
        definitions.associate { it.tier.name to it.defaultSensitivityScale }
}

/**
 * Optical magnification, FOV, sensitivity, and exact camera-to-scoped-screen coordinate math.
 */
object ScopeMath {
    fun effectiveZoom(targetZoom: Float, adsBlend: Float): Float {
        val t = adsBlend.coerceIn(0f, 1f)
        // Smoothstep ease so ADS entry feels snappy yet organic
        val eased = t * t * (3f - 2f * t)
        return 1.0f + (targetZoom.coerceAtLeast(1.0f) - 1.0f) * eased
    }

    fun effectiveFovDeg(baseFovDeg: Float, currentZoom: Float): Float =
        (baseFovDeg / currentZoom.coerceAtLeast(1.0f)).coerceIn(5f, baseFovDeg)

    fun effectiveTouchSensitivity(
        adsSensitivity: Float,
        perScopeSensitivity: Float,
        currentZoom: Float,
        adsBlend: Float,
    ): Float {
        val t = adsBlend.coerceIn(0f, 1f)
        val scopedScale = (adsSensitivity * perScopeSensitivity * (1.25f / currentZoom.coerceAtLeast(1.0f)).coerceIn(0.15f, 1.0f))
        return (1.0f * (1f - t) + scopedScale * t).coerceIn(0.06f, 2.0f)
    }

    fun effectiveGyroSensitivity(
        gyroSensitivity: Float,
        perScopeSensitivity: Float,
        currentZoom: Float,
        adsBlend: Float,
    ): Float {
        val t = adsBlend.coerceIn(0f, 1f)
        val scopedGyro = gyroSensitivity * (0.5f + 0.5f * perScopeSensitivity) / currentZoom.coerceAtLeast(1.0f)
        return (gyroSensitivity * (1f - t) + scopedGyro * t).coerceIn(0.08f, 2.5f)
    }

    /**
     * Exact forward mapping matching GLSL `centered = (vTexCoord - 0.5) / uZoom + 0.5`.
     * Maps a raw camera normalized coordinate (0..1) to its displayed scoped screen coordinate.
     */
    fun rawCameraToScopedScreen(rawX: Float, rawY: Float, activeZoom: Float): Pair<Float, Float> {
        val z = activeZoom.coerceAtLeast(1.0f)
        val sx = (rawX - 0.5f) * z + 0.5f
        val sy = (rawY - 0.5f) * z + 0.5f
        return sx to sy
    }

    /**
     * Exact inverse mapping: maps a displayed scoped screen coordinate back to raw camera space (0..1).
     */
    fun scopedScreenToRawCamera(screenX: Float, screenY: Float, activeZoom: Float): Pair<Float, Float> {
        val z = activeZoom.coerceAtLeast(1.0f)
        val rx = (screenX - 0.5f) / z + 0.5f
        val ry = (screenY - 0.5f) / z + 0.5f
        return rx to ry
    }
}
