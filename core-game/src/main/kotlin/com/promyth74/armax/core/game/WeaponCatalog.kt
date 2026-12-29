package com.promyth74.armax.core.game

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Base64

@Serializable
enum class WeaponCategory(val label: String, val shortLabel: String) {
    ASSAULT_RIFLE("ASSAULT RIFLE", "AR"),
    SMG("SMG", "SMG"),
    PISTOL("PISTOL", "PISTOL"),
    SHOTGUN("SHOTGUN", "SHOTGUN"),
    SNIPER("SNIPER", "SNIPER"),
    SPECIAL("SPECIAL", "SPECIAL"),
}

@Serializable
enum class FireMode(val label: String, val burstCount: Int = 1) {
    AUTO("AUTO"),
    SEMI("SEMI"),
    BURST("BURST-3", burstCount = 3),
    PUMP("PUMP"),
    BOLT("BOLT"),
    BEAM("BEAM"),
    LAUNCHER("LAUNCHER"),
}

@Serializable
enum class AmmoType(val label: String, val defaultReserveMagCount: Int) {
    RIFLE_556("5.56 CELL", 4),
    SMG_9MM("9MM PULSE", 4),
    PISTOL_45(".45 PACK", 5),
    SHELL_12G("12G SHELL", 5),
    SNIPER_338(".338 SLUG", 4),
    ENERGY_CELL("PLASMA CELL", 4),
    ROCKET_CORE("NOVA CORE", 4),
}

@Serializable
enum class WeaponSfxId(val baseFreqHz: Float, val pitchJitter: Float = 0.04f) {
    FIRE_RIFLE(190f),
    FIRE_SMG(280f),
    FIRE_PISTOL(240f),
    FIRE_SHOTGUN(115f),
    FIRE_SNIPER(135f),
    FIRE_LAUNCHER(90f),
    FIRE_ENERGY(520f),
    FIRE_PLASMA(410f),
    FIRE_LASER(760f),
    FIRE_RAIL(320f),
    FIRE_HEAVY(160f),
}

@Serializable
enum class AttachmentSlot(val label: String) {
    BODY("BODY"),
    EMITTER("BARREL"),
    STOCK("STOCK"),
    OPTIC("OPTIC"),
    CELL("MAG"),
    GRIP("GRIP"),
    LASER("LASER"),
    DECORATIVE("DECOR"),
}

@Serializable
enum class ScopeTier(val label: String, val zoomFactor: Float, val defaultSensitivityScale: Float) {
    IRON("IRON", 1.0f, 1.0f),
    RED_DOT("RED DOT", 1.25f, 0.85f),
    HOLO("HOLO", 1.5f, 0.80f),
    SCOPE_2X("2X", 2.0f, 0.65f),
    SCOPE_3X("3X", 3.0f, 0.50f),
    SCOPE_4X("4X", 4.0f, 0.38f),
    SCOPE_6X("6X", 6.0f, 0.28f),
    SCOPE_8X("8X", 8.0f, 0.20f),
    SNIPER("SNIPER 10X", 10.0f, 0.15f),
    CYBER_PULSE("CYBER", 3.0f, 0.48f),
    THERMAL_MONO("ION VISOR", 4.0f, 0.36f),
}

@Serializable
enum class SkinPattern(val shaderId: Int, val label: String) {
    SOLID(0, "SOLID"),
    CAMO(1, "CAMO"),
    HEX_GRID(2, "HEX"),
    STRIPES(3, "STRIPES"),
    CIRCUIT(4, "CIRCUIT"),
    EMBER(5, "EMBER"),
    IRIDESCENT(6, "HOLO"),
}

@Serializable
enum class SkinRarity(val label: String) {
    STANDARD("STD"),
    TACTICAL("TAC"),
    EPIC("EPIC"),
    LEGENDARY("LEGEND"),
}

/**
 * Purely cosmetic surface materials adjusting shader metallic/roughness/rim/blend response.
 */
@Serializable
enum class WeaponMaterialPreset(
    val id: String,
    val label: String,
    val blendFactor: Float,
    val rimMultiplier: Float,
    val metallicBoost: Float,
    val roughnessBias: Float,
) {
    MATTE_POLYMER("mat_polymer", "Matte Polymer", 0.72f, 0.35f, 0.0f, 0.25f),
    ANODIZED_METAL("mat_anodized", "Anodized Metal", 0.82f, 0.80f, 0.35f, -0.10f),
    BRUSHED_STEEL("mat_steel", "Brushed Steel", 0.78f, 0.90f, 0.45f, -0.15f),
    CARBON_FIBER("mat_carbon", "Carbon Fiber", 0.85f, 0.65f, 0.20f, 0.05f),
    CERAMIC_COAT("mat_ceramic", "Ceramic Coat", 0.88f, 0.55f, 0.10f, -0.05f),
    HOLO_ALLOY("mat_holo", "Holo Alloy", 0.90f, 1.25f, 0.50f, -0.22f),
}

@Serializable
data class WeaponColorSwatch(
    val id: String,
    val label: String,
    val argb: Long,
)

/**
 * 10 original procedural weapon skin themes rendered live in GLES 3.0 without bitmap bloat.
 */
@Serializable
enum class WeaponSkinTheme(
    val title: String,
    val rarity: SkinRarity,
    val primaryArgb: Long,
    val secondaryArgb: Long,
    val accentArgb: Long,
    val emissiveArgb: Long,
    val pattern: SkinPattern,
    val metallic: Float,
    val roughness: Float,
    val rimStrength: Float,
    val muzzleTintArgb: Long,
    val tracerTintArgb: Long,
) {
    NEON_CYBER(
        "Neon Cyber", SkinRarity.EPIC,
        0xFF141826L, 0xFF00E5FFL, 0xFFFF2E88L, 0xFF00E5FFL,
        SkinPattern.CIRCUIT, 0.65f, 0.28f, 0.85f, 0xFF00E5FFL, 0xFFFF2E88L,
    ),
    HOLOGRAPHIC(
        "Holographic", SkinRarity.LEGENDARY,
        0xFF1E2238L, 0xFF4CF2E3L, 0xFFC86BFFL, 0xFF4CF2E3L,
        SkinPattern.IRIDESCENT, 0.85f, 0.16f, 0.95f, 0xFF4CF2E3L, 0xFFC86BFFL,
    ),
    ARCTIC(
        "Arctic", SkinRarity.TACTICAL,
        0xFFE4ECF4L, 0xFF6A8CAAL, 0xFF2CE6D6L, 0xFF8BE9FDL,
        SkinPattern.CAMO, 0.15f, 0.55f, 0.35f, 0xFFB8F2FFL, 0xFF8BE9FDL,
    ),
    LAVA(
        "Lava", SkinRarity.EPIC,
        0xFF241210L, 0xFFFF4D1AL, 0xFFFFB703L, 0xFFFF5500L,
        SkinPattern.EMBER, 0.35f, 0.45f, 0.82f, 0xFFFF6D00L, 0xFFFFB703L,
    ),
    MILITARY(
        "Military", SkinRarity.STANDARD,
        0xFF4B533EL, 0xFF2D3326L, 0xFFC2B280L, 0x00000000L,
        SkinPattern.CAMO, 0.10f, 0.78f, 0.15f, 0xFFF5B942L, 0xFFFFD166L,
    ),
    GOLDEN(
        "Golden", SkinRarity.LEGENDARY,
        0xFFD4AF37L, 0xFF262015L, 0xFFFFE57FL, 0xFFFFD54FL,
        SkinPattern.HEX_GRID, 0.95f, 0.18f, 0.88f, 0xFFFFE082L, 0xFFFFD54FL,
    ),
    SHADOW(
        "Shadow", SkinRarity.TACTICAL,
        0xFF1A1C22L, 0xFF2D3340L, 0xFFFF3B47L, 0xFFFF3B47L,
        SkinPattern.STRIPES, 0.45f, 0.42f, 0.45f, 0xFFFF5A5FL, 0xFFFF3B47L,
    ),
    PLASMA(
        "Plasma", SkinRarity.EPIC,
        0xFF16132CL, 0xFF7B2FFFL, 0xFF2CE6D6L, 0xFF9B5DE5L,
        SkinPattern.HEX_GRID, 0.55f, 0.25f, 0.90f, 0xFF9B5DE5L, 0xFF2CE6D6L,
    ),
    RETRO(
        "Retro", SkinRarity.TACTICAL,
        0xFFE63946L, 0xFFF1FAEEL, 0xFFF5B942L, 0xFFF5B942L,
        SkinPattern.STRIPES, 0.25f, 0.48f, 0.45f, 0xFFFFB703L, 0xFFF1FAEEL,
    ),
    LEGENDARY(
        "Legendary", SkinRarity.LEGENDARY,
        0xFF121218L, 0xFFFFB703L, 0xFFFF3B47L, 0xFFFFB703L,
        SkinPattern.CIRCUIT, 0.90f, 0.15f, 1.0f, 0xFFFFC300L, 0xFFFF3B47L,
    ),
}

@Serializable
data class WeaponSkin(
    val id: String,
    val theme: WeaponSkinTheme,
    val displayName: String,
) {
    val primaryArgb: Long get() = theme.primaryArgb
    val secondaryArgb: Long get() = theme.secondaryArgb
    val accentArgb: Long get() = theme.accentArgb
    val emissiveArgb: Long get() = theme.emissiveArgb
    val pattern: SkinPattern get() = theme.pattern
    val metallic: Float get() = theme.metallic
    val roughness: Float get() = theme.roughness
    val rimStrength: Float get() = theme.rimStrength
    val muzzleTintArgb: Long get() = theme.muzzleTintArgb
    val tracerTintArgb: Long get() = theme.tracerTintArgb
}

@Serializable
data class WeaponStats(
    val damage: Int,
    val fireRateRpm: Int,
    val magCapacity: Int,
    val reloadSeconds: Float,
    val recoilKick: Float,
    val hipSpreadDeg: Float,
    val adsSpeedMs: Int,
    val effectiveRangeMeters: Int,
    val headshotMultiplier: Float = 2.0f,
    val accuracyRating: Float = 0.78f,
    val stabilityRating: Float = 0.72f,
    val pelletCount: Int = 1,
    val splashRadiusNorm: Float = 0f,
) {
    val fireIntervalMs: Long get() = (60_000f / fireRateRpm.coerceAtLeast(15)).toLong().coerceAtLeast(45L)
}

@Serializable
data class BuildStatDiff(
    val damageDelta: Int,
    val rpmDelta: Int,
    val magDelta: Int,
    val reloadSecDelta: Float,   // negative is faster (better)
    val recoilDelta: Float,      // negative is lower (better)
    val adsSpeedMsDelta: Int,    // negative is faster (better)
    val rangeMetersDelta: Int,
    val accuracyDelta: Float,
    val stabilityDelta: Float,
)

@Serializable
data class WeaponAnimationProfile(
    val idleBobAmp: Float = 0.009f,
    val idleBobHz: Float = 1.6f,
    val fireKickZ: Float = 0.14f,
    val fireKickPitchDeg: Float = 9.0f,
    val reloadDipY: Float = -0.22f,
    val reloadRollDeg: Float = -24f,
    val switchTimeSec: Float = 0.35f,
)

@Serializable
data class WeaponMuzzleProfile(
    val flashScale: Float = 1.0f,
    val flashColorArgb: Long = 0xFFF5B942L,
    val tracerColorArgb: Long = 0xFF2CE6D6L,
    val impactColorArgb: Long = 0xFFFF3B47L,
)

@Serializable
data class BlasterAttachment(
    val id: String,
    val slot: AttachmentSlot,
    val name: String,
    val modelAsset: String? = null,
    val damageDelta: Int = 0,
    val rpmDelta: Int = 0,
    val magDelta: Int = 0,
    val reloadDeltaSec: Float = 0f,
    val recoilMultiplier: Float = 1.0f,
    val spreadMultiplier: Float = 1.0f,
    val adsSpeedDeltaMs: Int = 0,
    val rangeDeltaMeters: Int = 0,
    val stabilityDelta: Float = 0f,
    val scopeTier: ScopeTier? = null,
    val summary: String = "",
)

@Serializable
data class WeaponDefinition(
    val id: String,
    val code: String,
    val name: String,
    val category: WeaponCategory,
    val glbAssetPath: String,
    val iconAssetName: String,
    val baseStats: WeaponStats,
    val fireMode: FireMode,
    val ammoType: AmmoType,
    val sfxId: WeaponSfxId,
    val sfxPitchScale: Float = 1.0f,
    val animation: WeaponAnimationProfile = WeaponAnimationProfile(),
    val muzzle: WeaponMuzzleProfile = WeaponMuzzleProfile(),
    val supportsAds: Boolean = true,
    val compatibleSlots: Set<AttachmentSlot> = AttachmentSlot.entries.toSet(),
    val availableSkins: List<WeaponSkin> = emptyList(),
    val description: String,
) {
    val defaultSkin: WeaponSkin get() = availableSkins.first()
}

@Serializable
data class BlasterBuild(
    val frameId: String,
    val attachments: Map<AttachmentSlot, String> = emptyMap(),
    val skinId: String? = null,
    val materialId: String? = null,
    val colorHex: Long? = null,
    val customName: String? = null,
)

@Serializable
data class WeaponBalanceConfig(
    val globalDamageScale: Float = 1.0f,
    val globalRecoilScale: Float = 1.0f,
    val globalReloadScale: Float = 1.0f,
    val headshotScaleOverride: Float? = null,
)

/**
 * Offline shareable build code encoder/decoder (`ARMAX-B1:<base64url json>`).
 */
object BuildShareCodec {
    private const val PREFIX = "ARMAX-B1:"
    private val json = Json { ignoreUnknownKeys = true }

    fun encode(build: BlasterBuild, name: String = build.customName ?: "Custom"): String {
        val tagged = build.copy(customName = name.trim().take(24).ifBlank { "Custom" })
        val payload = json.encodeToString(tagged).toByteArray(Charsets.UTF_8)
        return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(payload)
    }

    fun decode(rawCode: String): Result<BlasterBuild> = runCatching {
        val clean = rawCode.trim()
        require(clean.startsWith(PREFIX)) { "Invalid build code prefix (expected $PREFIX)." }
        val encoded = clean.removePrefix(PREFIX)
        require(encoded.isNotBlank() && encoded.length <= 4096) { "Build code length invalid." }
        val decodedBytes = Base64.getUrlDecoder().decode(encoded)
        val build = json.decodeFromString<BlasterBuild>(String(decodedBytes, Charsets.UTF_8))
        val weapon = WeaponCatalog.weaponById(build.frameId)
        val safeAttachments = build.attachments.filter { (slot, attId) ->
            slot in weapon.compatibleSlots && WeaponCatalog.attachmentById(attId)?.slot == slot
        }
        build.copy(
            frameId = weapon.id,
            attachments = safeAttachments,
            customName = build.customName?.trim()?.take(24),
        )
    }
}

private data class WeaponSpec(
    val id: String,
    val code: String,
    val name: String,
    val category: WeaponCategory,
    val modelPath: String,
    val icon: String,
    val stats: WeaponStats,
    val fireMode: FireMode,
    val ammoType: AmmoType,
    val sfxId: WeaponSfxId,
    val sfxPitch: Float = 1.0f,
    val skinThemes: Triple<WeaponSkinTheme, WeaponSkinTheme, WeaponSkinTheme>,
    val desc: String,
    val compatibleSlots: Set<AttachmentSlot> = AttachmentSlot.entries.toSet(),
    val supportsAds: Boolean = true,
    val muzzle: WeaponMuzzleProfile = defaultMuzzleFor(category),
    val anim: WeaponAnimationProfile = defaultAnimFor(category),
)

private fun defaultMuzzleFor(cat: WeaponCategory): WeaponMuzzleProfile = when (cat) {
    WeaponCategory.ASSAULT_RIFLE -> WeaponMuzzleProfile(1.0f, 0xFFF5B942L, 0xFF2CE6D6L, 0xFFFF3B47L)
    WeaponCategory.SMG -> WeaponMuzzleProfile(0.75f, 0xFFFFD166L, 0xFF7AE582L, 0xFFF5B942L)
    WeaponCategory.PISTOL -> WeaponMuzzleProfile(0.68f, 0xFFFFE082L, 0xFF2CE6D6L, 0xFFFFFFFFL)
    WeaponCategory.SHOTGUN -> WeaponMuzzleProfile(1.45f, 0xFFFF7F11L, 0xFFFFB703L, 0xFFFF3B47L)
    WeaponCategory.SNIPER -> WeaponMuzzleProfile(1.30f, 0xFFFFFFFFL, 0xFF4CC9F0L, 0xFFFF3B47L)
    WeaponCategory.SPECIAL -> WeaponMuzzleProfile(1.55f, 0xFF2CE6D6L, 0xFFC86BFFL, 0xFF00E5FFL)
}

private fun defaultAnimFor(cat: WeaponCategory): WeaponAnimationProfile = when (cat) {
    WeaponCategory.ASSAULT_RIFLE -> WeaponAnimationProfile(0.009f, 1.6f, 0.13f, 8.5f, -0.22f, -24f, 0.36f)
    WeaponCategory.SMG -> WeaponAnimationProfile(0.008f, 2.0f, 0.09f, 6.0f, -0.18f, -20f, 0.25f)
    WeaponCategory.PISTOL -> WeaponAnimationProfile(0.007f, 1.8f, 0.11f, 12.0f, -0.20f, -28f, 0.20f)
    WeaponCategory.SHOTGUN -> WeaponAnimationProfile(0.011f, 1.4f, 0.22f, 15.0f, -0.26f, -30f, 0.42f)
    WeaponCategory.SNIPER -> WeaponAnimationProfile(0.010f, 1.2f, 0.24f, 16.5f, -0.28f, -26f, 0.48f)
    WeaponCategory.SPECIAL -> WeaponAnimationProfile(0.012f, 1.5f, 0.18f, 11.0f, -0.25f, -22f, 0.45f)
}

private fun buildDefinition(spec: WeaponSpec): WeaponDefinition {
    val themes = listOf(spec.skinThemes.first, spec.skinThemes.second, spec.skinThemes.third)
    val skins = themes.map { theme ->
        WeaponSkin(
            id = "${spec.id}_${theme.name.lowercase()}",
            theme = theme,
            displayName = theme.title,
        )
    }
    return WeaponDefinition(
        id = spec.id,
        code = spec.code,
        name = spec.name,
        category = spec.category,
        glbAssetPath = spec.modelPath,
        iconAssetName = spec.icon,
        baseStats = spec.stats,
        fireMode = spec.fireMode,
        ammoType = spec.ammoType,
        sfxId = spec.sfxId,
        sfxPitchScale = spec.sfxPitch,
        animation = spec.anim,
        muzzle = spec.muzzle,
        supportsAds = spec.supportsAds,
        compatibleSlots = spec.compatibleSlots,
        availableSkins = skins,
        description = spec.desc,
    )
}

/**
 * Complete data-driven ARMAX arsenal: 30 unique weapons across 6 categories,
 * 9 modular customization slots, 10 skin themes (90 skins), 6 materials, 8 colour swatches,
 * and balanced 8-stat computation + build comparison + offline share codes.
 */
object WeaponCatalog {
    private val pistolSlots = setOf(
        AttachmentSlot.BODY, AttachmentSlot.OPTIC, AttachmentSlot.EMITTER,
        AttachmentSlot.LASER, AttachmentSlot.CELL,
    )
    private val launcherSlots = setOf(
        AttachmentSlot.BODY, AttachmentSlot.OPTIC, AttachmentSlot.CELL, AttachmentSlot.DECORATIVE,
    )
    private val heavySlots = setOf(
        AttachmentSlot.BODY, AttachmentSlot.OPTIC, AttachmentSlot.STOCK,
        AttachmentSlot.GRIP, AttachmentSlot.LASER, AttachmentSlot.CELL, AttachmentSlot.DECORATIVE,
    )

    val colorSwatches: List<WeaponColorSwatch> = listOf(
        WeaponColorSwatch("col_charcoal", "Charcoal", 0xFF1F2430L),
        WeaponColorSwatch("col_crimson", "Crimson", 0xFFFF3B47L),
        WeaponColorSwatch("col_amber", "Amber Gold", 0xFFF5B942L),
        WeaponColorSwatch("col_cyan", "Cyber Cyan", 0xFF2CE6D6L),
        WeaponColorSwatch("col_arctic", "Arctic", 0xFFE4ECF4L),
        WeaponColorSwatch("col_olive", "Olive Drab", 0xFF556B45L),
        WeaponColorSwatch("col_cobalt", "Cobalt", 0xFF3A86FFL),
        WeaponColorSwatch("col_violet", "Plasma Violet", 0xFF9B5DE5L),
    )

    private val specs: List<WeaponSpec> = listOf(
        // === ASSAULT RIFLES (6) ===
        WeaponSpec(
            id = "arx_vector", code = "AR-01", name = "AR-01 VANGUARD",
            category = WeaponCategory.ASSAULT_RIFLE,
            modelPath = "models/weapons/AssaultRifle_1.obj", icon = "AssaultRifle_1",
            stats = WeaponStats(28, 680, 30, 2.2f, 0.42f, 2.4f, 210, 85, accuracyRating = 0.82f, stabilityRating = 0.78f),
            fireMode = FireMode.AUTO, ammoType = AmmoType.RIFLE_556, sfxId = WeaponSfxId.FIRE_RIFLE, sfxPitch = 1.0f,
            skinThemes = Triple(WeaponSkinTheme.MILITARY, WeaponSkinTheme.NEON_CYBER, WeaponSkinTheme.GOLDEN),
            desc = "Balanced tactical assault rifle built for reliable mid-range control.",
        ),
        WeaponSpec(
            id = "ar_02", code = "AR-02", name = "AR-02 SENTINEL",
            category = WeaponCategory.ASSAULT_RIFLE,
            modelPath = "models/weapons/AssaultRifle_2.obj", icon = "AssaultRifle_2",
            stats = WeaponStats(33, 590, 28, 2.35f, 0.50f, 2.6f, 225, 95, accuracyRating = 0.84f, stabilityRating = 0.72f),
            fireMode = FireMode.AUTO, ammoType = AmmoType.RIFLE_556, sfxId = WeaponSfxId.FIRE_RIFLE, sfxPitch = 0.90f,
            skinThemes = Triple(WeaponSkinTheme.SHADOW, WeaponSkinTheme.ARCTIC, WeaponSkinTheme.LAVA),
            desc = "Hard-hitting rifle with high stopping power and steady auto rhythm.",
        ),
        WeaponSpec(
            id = "ar_03", code = "AR-03", name = "AR-03 TEMPEST",
            category = WeaponCategory.ASSAULT_RIFLE,
            modelPath = "models/weapons/AssaultRifle_3.obj", icon = "AssaultRifle_3",
            stats = WeaponStats(25, 760, 32, 2.0f, 0.36f, 2.2f, 185, 78, accuracyRating = 0.80f, stabilityRating = 0.82f),
            fireMode = FireMode.BURST, ammoType = AmmoType.RIFLE_556, sfxId = WeaponSfxId.FIRE_RIFLE, sfxPitch = 1.08f,
            skinThemes = Triple(WeaponSkinTheme.RETRO, WeaponSkinTheme.PLASMA, WeaponSkinTheme.HOLOGRAPHIC),
            desc = "High-tempo 3-round burst rifle rewarding crisp crosshair tracking.",
        ),
        WeaponSpec(
            id = "ar_04", code = "AR-04", name = "AR-04 BULLPUP-X",
            category = WeaponCategory.ASSAULT_RIFLE,
            modelPath = "models/weapons/Bullpup_1.obj", icon = "Bullpup_1",
            stats = WeaponStats(29, 710, 30, 2.15f, 0.39f, 2.1f, 175, 82, accuracyRating = 0.85f, stabilityRating = 0.80f),
            fireMode = FireMode.AUTO, ammoType = AmmoType.RIFLE_556, sfxId = WeaponSfxId.FIRE_RIFLE, sfxPitch = 1.04f,
            skinThemes = Triple(WeaponSkinTheme.ARCTIC, WeaponSkinTheme.NEON_CYBER, WeaponSkinTheme.SHADOW),
            desc = "Compact bullpup frame delivering fast ADS with rifle-grade velocity.",
        ),
        WeaponSpec(
            id = "ar_05", code = "AR-05", name = "AR-05 PHANTOM",
            category = WeaponCategory.ASSAULT_RIFLE,
            modelPath = "models/weapons/Bullpup_2.obj", icon = "Bullpup_2",
            stats = WeaponStats(27, 740, 30, 2.1f, 0.34f, 2.0f, 180, 88, accuracyRating = 0.86f, stabilityRating = 0.84f),
            fireMode = FireMode.BURST, ammoType = AmmoType.RIFLE_556, sfxId = WeaponSfxId.FIRE_RIFLE, sfxPitch = 1.12f,
            skinThemes = Triple(WeaponSkinTheme.SHADOW, WeaponSkinTheme.PLASMA, WeaponSkinTheme.LEGENDARY),
            desc = "Low-signature precision bullpup tuned for stealth flank engagements.",
        ),
        WeaponSpec(
            id = "ar_06", code = "AR-06", name = "AR-06 REAPER",
            category = WeaponCategory.ASSAULT_RIFLE,
            modelPath = "models/weapons/AssaultRifle_5.obj", icon = "AssaultRifle_5",
            stats = WeaponStats(36, 540, 25, 2.5f, 0.56f, 2.8f, 240, 105, accuracyRating = 0.81f, stabilityRating = 0.68f),
            fireMode = FireMode.AUTO, ammoType = AmmoType.RIFLE_556, sfxId = WeaponSfxId.FIRE_RIFLE, sfxPitch = 0.84f,
            skinThemes = Triple(WeaponSkinTheme.LAVA, WeaponSkinTheme.MILITARY, WeaponSkinTheme.LEGENDARY),
            desc = "Heavy-caliber assault platform punishing exposed targets at range.",
        ),

        // === SMGs (5) ===
        WeaponSpec(
            id = "smg_mp5", code = "SMG-01", name = "MP-5K SPECTRE",
            category = WeaponCategory.SMG,
            modelPath = "models/weapons/SubmachineGun_1.obj", icon = "SubmachineGun_1",
            stats = WeaponStats(21, 820, 30, 1.75f, 0.27f, 2.6f, 145, 44, accuracyRating = 0.78f, stabilityRating = 0.85f),
            fireMode = FireMode.AUTO, ammoType = AmmoType.SMG_9MM, sfxId = WeaponSfxId.FIRE_SMG, sfxPitch = 0.96f,
            skinThemes = Triple(WeaponSkinTheme.SHADOW, WeaponSkinTheme.MILITARY, WeaponSkinTheme.NEON_CYBER),
            desc = "MP5-inspired classic tactical SMG with silky controllable recoil.",
        ),
        WeaponSpec(
            id = "smg_ump", code = "SMG-02", name = "UM-45 BRUISER",
            category = WeaponCategory.SMG,
            modelPath = "models/weapons/SubmachineGun_2.obj", icon = "SubmachineGun_2",
            stats = WeaponStats(25, 650, 25, 1.85f, 0.33f, 2.7f, 155, 48, accuracyRating = 0.79f, stabilityRating = 0.80f),
            fireMode = FireMode.AUTO, ammoType = AmmoType.SMG_9MM, sfxId = WeaponSfxId.FIRE_SMG, sfxPitch = 0.86f,
            skinThemes = Triple(WeaponSkinTheme.MILITARY, WeaponSkinTheme.LAVA, WeaponSkinTheme.GOLDEN),
            desc = "UMP-inspired heavy SMG punching above its class inside indoor arenas.",
        ),
        WeaponSpec(
            id = "smg_vector", code = "SMG-03", name = "VEC-9 VIPER",
            category = WeaponCategory.SMG,
            modelPath = "models/weapons/SubmachineGun_3.obj", icon = "SubmachineGun_3",
            stats = WeaponStats(18, 1080, 28, 1.65f, 0.29f, 3.0f, 130, 34, accuracyRating = 0.74f, stabilityRating = 0.83f),
            fireMode = FireMode.AUTO, ammoType = AmmoType.SMG_9MM, sfxId = WeaponSfxId.FIRE_SMG, sfxPitch = 1.22f,
            skinThemes = Triple(WeaponSkinTheme.NEON_CYBER, WeaponSkinTheme.HOLOGRAPHIC, WeaponSkinTheme.ARCTIC),
            desc = "Vector-inspired hyper-rate shredder built to dominate CQC rooms.",
        ),
        WeaponSpec(
            id = "smg_compact", code = "SMG-04", name = "CX-7 POCKET",
            category = WeaponCategory.SMG,
            modelPath = "models/weapons/SubmachineGun_4.obj", icon = "SubmachineGun_4",
            stats = WeaponStats(19, 890, 24, 1.50f, 0.26f, 2.8f, 120, 32, accuracyRating = 0.75f, stabilityRating = 0.86f),
            fireMode = FireMode.AUTO, ammoType = AmmoType.SMG_9MM, sfxId = WeaponSfxId.FIRE_SMG, sfxPitch = 1.15f,
            skinThemes = Triple(WeaponSkinTheme.RETRO, WeaponSkinTheme.ARCTIC, WeaponSkinTheme.SHADOW),
            desc = "Featherweight compact SMG optimized for sprint-and-strafe dueling.",
        ),
        WeaponSpec(
            id = "smg_tactical", code = "SMG-05", name = "TAC-11 RAZOR",
            category = WeaponCategory.SMG,
            modelPath = "models/weapons/SubmachineGun_5.obj", icon = "SubmachineGun_5",
            stats = WeaponStats(22, 860, 32, 1.80f, 0.28f, 2.5f, 140, 46, accuracyRating = 0.80f, stabilityRating = 0.84f),
            fireMode = FireMode.BURST, ammoType = AmmoType.SMG_9MM, sfxId = WeaponSfxId.FIRE_SMG, sfxPitch = 1.05f,
            skinThemes = Triple(WeaponSkinTheme.PLASMA, WeaponSkinTheme.MILITARY, WeaponSkinTheme.LEGENDARY),
            desc = "Tactical burst SMG pairing crisp 3-shot clusters with generous cells.",
        ),

        // === PISTOLS (4) ===
        WeaponSpec(
            id = "pis_deagle", code = "PIS-01", name = "DX-50 TITAN",
            category = WeaponCategory.PISTOL,
            modelPath = "models/weapons/Pistol_1.obj", icon = "Pistol_1",
            stats = WeaponStats(54, 210, 7, 1.95f, 0.72f, 2.2f, 145, 52, headshotMultiplier = 2.4f, accuracyRating = 0.81f, stabilityRating = 0.56f),
            fireMode = FireMode.SEMI, ammoType = AmmoType.PISTOL_45, sfxId = WeaponSfxId.FIRE_PISTOL, sfxPitch = 0.74f,
            skinThemes = Triple(WeaponSkinTheme.GOLDEN, WeaponSkinTheme.LAVA, WeaponSkinTheme.SHADOW),
            desc = "Desert Eagle-inspired hand cannon rewarding decisive headshots.",
            compatibleSlots = pistolSlots,
        ),
        WeaponSpec(
            id = "pis_tactical", code = "PIS-02", name = "P-19 OPERATOR",
            category = WeaponCategory.PISTOL,
            modelPath = "models/weapons/Pistol_2.obj", icon = "Pistol_2",
            stats = WeaponStats(26, 440, 15, 1.40f, 0.25f, 1.9f, 115, 38, accuracyRating = 0.83f, stabilityRating = 0.85f),
            fireMode = FireMode.SEMI, ammoType = AmmoType.PISTOL_45, sfxId = WeaponSfxId.FIRE_PISTOL, sfxPitch = 1.0f,
            skinThemes = Triple(WeaponSkinTheme.MILITARY, WeaponSkinTheme.ARCTIC, WeaponSkinTheme.NEON_CYBER),
            desc = "Reliable tactical sidearm with clean iron sight alignment.",
            compatibleSlots = pistolSlots,
        ),
        WeaponSpec(
            id = "pis_compact", code = "PIS-03", name = "M7 GHOST",
            category = WeaponCategory.PISTOL,
            modelPath = "models/weapons/Pistol_3.obj", icon = "Pistol_3",
            stats = WeaponStats(22, 480, 12, 1.25f, 0.20f, 1.8f, 100, 32, accuracyRating = 0.80f, stabilityRating = 0.88f),
            fireMode = FireMode.SEMI, ammoType = AmmoType.PISTOL_45, sfxId = WeaponSfxId.FIRE_PISTOL, sfxPitch = 1.15f,
            skinThemes = Triple(WeaponSkinTheme.SHADOW, WeaponSkinTheme.RETRO, WeaponSkinTheme.HOLOGRAPHIC),
            desc = "Ultra-light compact pistol for instant weapon-swap finishers.",
            compatibleSlots = pistolSlots,
        ),
        WeaponSpec(
            id = "pis_burst", code = "PIS-04", name = "B-93 TRIAD",
            category = WeaponCategory.PISTOL,
            modelPath = "models/weapons/Pistol_5.obj", icon = "Pistol_5",
            stats = WeaponStats(20, 680, 18, 1.60f, 0.34f, 2.4f, 120, 35, accuracyRating = 0.76f, stabilityRating = 0.77f),
            fireMode = FireMode.BURST, ammoType = AmmoType.PISTOL_45, sfxId = WeaponSfxId.FIRE_PISTOL, sfxPitch = 1.10f,
            skinThemes = Triple(WeaponSkinTheme.NEON_CYBER, WeaponSkinTheme.PLASMA, WeaponSkinTheme.GOLDEN),
            desc = "3-round burst machine pistol capable of shocking close-range drops.",
            compatibleSlots = pistolSlots,
        ),

        // === SHOTGUNS (4) ===
        WeaponSpec(
            id = "sg_pump", code = "SG-01", name = "SG-8 TRENCH",
            category = WeaponCategory.SHOTGUN,
            modelPath = "models/weapons/Shotgun_1.obj", icon = "Shotgun_1",
            stats = WeaponStats(18, 85, 6, 2.65f, 0.86f, 5.4f, 230, 18, accuracyRating = 0.58f, stabilityRating = 0.55f, pelletCount = 6),
            fireMode = FireMode.PUMP, ammoType = AmmoType.SHELL_12G, sfxId = WeaponSfxId.FIRE_SHOTGUN, sfxPitch = 0.94f,
            skinThemes = Triple(WeaponSkinTheme.MILITARY, WeaponSkinTheme.LAVA, WeaponSkinTheme.RETRO),
            desc = "Classic pump-action shotgun delivering 6 heavy spread pellets.",
        ),
        WeaponSpec(
            id = "sg_double", code = "SG-02", name = "DB-2 OUTLAW",
            category = WeaponCategory.SHOTGUN,
            modelPath = "models/weapons/Shotgun_SawedOff.obj", icon = "Shotgun_SawedOff",
            stats = WeaponStats(22, 160, 2, 1.85f, 1.05f, 6.2f, 195, 14, accuracyRating = 0.50f, stabilityRating = 0.45f, pelletCount = 7),
            fireMode = FireMode.SEMI, ammoType = AmmoType.SHELL_12G, sfxId = WeaponSfxId.FIRE_SHOTGUN, sfxPitch = 0.82f,
            skinThemes = Triple(WeaponSkinTheme.RETRO, WeaponSkinTheme.GOLDEN, WeaponSkinTheme.SHADOW),
            desc = "Devastating sawed-off double barrel built for high-risk hallway peaks.",
        ),
        WeaponSpec(
            id = "sg_tactical", code = "SG-03", name = "TS-12 BREACHER",
            category = WeaponCategory.SHOTGUN,
            modelPath = "models/weapons/Shotgun_3.obj", icon = "Shotgun_3",
            stats = WeaponStats(16, 155, 8, 2.40f, 0.78f, 4.8f, 215, 22, accuracyRating = 0.64f, stabilityRating = 0.62f, pelletCount = 6),
            fireMode = FireMode.SEMI, ammoType = AmmoType.SHELL_12G, sfxId = WeaponSfxId.FIRE_SHOTGUN, sfxPitch = 1.04f,
            skinThemes = Triple(WeaponSkinTheme.ARCTIC, WeaponSkinTheme.SHADOW, WeaponSkinTheme.NEON_CYBER),
            desc = "Semi-auto tactical shotgun balancing tube capacity and tighter spread.",
        ),
        WeaponSpec(
            id = "sg_auto", code = "SG-04", name = "AA-16 CYCLONE",
            category = WeaponCategory.SHOTGUN,
            modelPath = "models/weapons/Shotgun_4.obj", icon = "Shotgun_4",
            stats = WeaponStats(14, 240, 12, 2.85f, 0.72f, 5.2f, 245, 19, accuracyRating = 0.60f, stabilityRating = 0.60f, pelletCount = 5),
            fireMode = FireMode.AUTO, ammoType = AmmoType.SHELL_12G, sfxId = WeaponSfxId.FIRE_SHOTGUN, sfxPitch = 1.12f,
            skinThemes = Triple(WeaponSkinTheme.LAVA, WeaponSkinTheme.PLASMA, WeaponSkinTheme.LEGENDARY),
            desc = "Full-auto drum shotgun sweeping rooms with relentless scatter fire.",
        ),

        // === SNIPERS (4) ===
        WeaponSpec(
            id = "sn_awm", code = "SN-01", name = "AW-338 APEX",
            category = WeaponCategory.SNIPER,
            modelPath = "models/weapons/SniperRifle_1.obj", icon = "SniperRifle_1",
            stats = WeaponStats(108, 44, 5, 3.15f, 0.98f, 1.0f, 340, 220, headshotMultiplier = 2.6f, accuracyRating = 0.96f, stabilityRating = 0.66f),
            fireMode = FireMode.BOLT, ammoType = AmmoType.SNIPER_338, sfxId = WeaponSfxId.FIRE_SNIPER, sfxPitch = 0.85f,
            skinThemes = Triple(WeaponSkinTheme.MILITARY, WeaponSkinTheme.ARCTIC, WeaponSkinTheme.LEGENDARY),
            desc = "AWM-inspired bolt-action titan built for decisive long-range headshots.",
        ),
        WeaponSpec(
            id = "sn_bolt", code = "SN-02", name = "BA-70 NOMAD",
            category = WeaponCategory.SNIPER,
            modelPath = "models/weapons/SniperRifle_2.obj", icon = "SniperRifle_2",
            stats = WeaponStats(92, 54, 6, 2.80f, 0.88f, 1.1f, 300, 190, headshotMultiplier = 2.5f, accuracyRating = 0.94f, stabilityRating = 0.70f),
            fireMode = FireMode.BOLT, ammoType = AmmoType.SNIPER_338, sfxId = WeaponSfxId.FIRE_SNIPER, sfxPitch = 0.96f,
            skinThemes = Triple(WeaponSkinTheme.SHADOW, WeaponSkinTheme.RETRO, WeaponSkinTheme.GOLDEN),
            desc = "Agile field bolt-action rifle trading peak punch for snappy cycling.",
        ),
        WeaponSpec(
            id = "sn_semi", code = "SN-03", name = "SA-50 VALKYRIE",
            category = WeaponCategory.SNIPER,
            modelPath = "models/weapons/SniperRifle_3.obj", icon = "SniperRifle_3",
            stats = WeaponStats(64, 145, 10, 2.60f, 0.68f, 1.4f, 275, 175, headshotMultiplier = 2.2f, accuracyRating = 0.91f, stabilityRating = 0.74f),
            fireMode = FireMode.SEMI, ammoType = AmmoType.SNIPER_338, sfxId = WeaponSfxId.FIRE_SNIPER, sfxPitch = 1.08f,
            skinThemes = Triple(WeaponSkinTheme.NEON_CYBER, WeaponSkinTheme.ARCTIC, WeaponSkinTheme.HOLOGRAPHIC),
            desc = "Semi-automatic sniper delivering rapid follow-up shots under pressure.",
        ),
        WeaponSpec(
            id = "sn_dmr", code = "SN-04", name = "DMR-14 FALCON",
            category = WeaponCategory.SNIPER,
            modelPath = "models/weapons/SniperRifle_4.obj", icon = "SniperRifle_4",
            stats = WeaponStats(48, 250, 16, 2.30f, 0.50f, 1.6f, 235, 150, headshotMultiplier = 2.1f, accuracyRating = 0.90f, stabilityRating = 0.79f),
            fireMode = FireMode.SEMI, ammoType = AmmoType.SNIPER_338, sfxId = WeaponSfxId.FIRE_SNIPER, sfxPitch = 1.18f,
            skinThemes = Triple(WeaponSkinTheme.MILITARY, WeaponSkinTheme.LAVA, WeaponSkinTheme.PLASMA),
            desc = "Designated marksman rifle bridging AR mobility and sniper accuracy.",
        ),

        // === SPECIAL / SCI-FI WEAPONS (7) ===
        WeaponSpec(
            id = "sp_rpg", code = "SP-01", name = "HR-9 NOVA LAUNCHER",
            category = WeaponCategory.SPECIAL,
            modelPath = "models/blasterM.glb", icon = "blasterM.png",
            stats = WeaponStats(125, 34, 2, 3.30f, 1.15f, 3.2f, 320, 120, headshotMultiplier = 1.3f, accuracyRating = 0.72f, stabilityRating = 0.48f, splashRadiusNorm = 0.14f),
            fireMode = FireMode.LAUNCHER, ammoType = AmmoType.ROCKET_CORE, sfxId = WeaponSfxId.FIRE_LAUNCHER, sfxPitch = 0.92f,
            skinThemes = Triple(WeaponSkinTheme.LAVA, WeaponSkinTheme.MILITARY, WeaponSkinTheme.LEGENDARY),
            desc = "RPG-inspired sci-fi rocket core launcher with AoE blast radius.",
            compatibleSlots = launcherSlots,
            muzzle = WeaponMuzzleProfile(1.8f, 0xFFFF5500L, 0xFFFFB703L, 0xFFFF3B47L),
        ),
        WeaponSpec(
            id = "sp_energy", code = "SP-02", name = "EB-4 PULSE BLASTER",
            category = WeaponCategory.SPECIAL,
            modelPath = "models/blasterA.glb", icon = "blasterA.png",
            stats = WeaponStats(34, 560, 24, 2.00f, 0.34f, 1.9f, 180, 75, accuracyRating = 0.85f, stabilityRating = 0.83f),
            fireMode = FireMode.AUTO, ammoType = AmmoType.ENERGY_CELL, sfxId = WeaponSfxId.FIRE_ENERGY, sfxPitch = 1.0f,
            skinThemes = Triple(WeaponSkinTheme.NEON_CYBER, WeaponSkinTheme.HOLOGRAPHIC, WeaponSkinTheme.RETRO),
            desc = "Kenney-inspired core energy blaster tuned for clean arena laser tag.",
        ),
        WeaponSpec(
            id = "sp_plasma", code = "SP-03", name = "PL-7 ION RIFLE",
            category = WeaponCategory.SPECIAL,
            modelPath = "models/blasterE.glb", icon = "blasterE.png",
            stats = WeaponStats(42, 430, 20, 2.25f, 0.42f, 2.1f, 200, 88, accuracyRating = 0.84f, stabilityRating = 0.78f),
            fireMode = FireMode.AUTO, ammoType = AmmoType.ENERGY_CELL, sfxId = WeaponSfxId.FIRE_PLASMA, sfxPitch = 1.0f,
            skinThemes = Triple(WeaponSkinTheme.PLASMA, WeaponSkinTheme.NEON_CYBER, WeaponSkinTheme.LAVA),
            desc = "Superheated plasma rifle trading slower travel for heavy bolt impact.",
            muzzle = WeaponMuzzleProfile(1.35f, 0xFF9B5DE5L, 0xFF2CE6D6L, 0xFFC86BFFL),
        ),
        WeaponSpec(
            id = "sp_laser", code = "SP-04", name = "LC-12 PHOTON CANNON",
            category = WeaponCategory.SPECIAL,
            modelPath = "models/blasterF.glb", icon = "blasterF.png",
            stats = WeaponStats(19, 980, 40, 2.40f, 0.14f, 0.9f, 195, 110, accuracyRating = 0.95f, stabilityRating = 0.94f),
            fireMode = FireMode.BEAM, ammoType = AmmoType.ENERGY_CELL, sfxId = WeaponSfxId.FIRE_LASER, sfxPitch = 1.0f,
            skinThemes = Triple(WeaponSkinTheme.HOLOGRAPHIC, WeaponSkinTheme.ARCTIC, WeaponSkinTheme.PLASMA),
            desc = "Ultra-low recoil continuous photon beam emitter for pinpoint burns.",
            muzzle = WeaponMuzzleProfile(1.2f, 0xFF00E5FFL, 0xFF00E5FFL, 0xFFFFFFFFL),
        ),
        WeaponSpec(
            id = "sp_rail", code = "SP-05", name = "RB-88 RAIL BLASTER",
            category = WeaponCategory.SPECIAL,
            modelPath = "models/blasterK.glb", icon = "blasterK.png",
            stats = WeaponStats(110, 48, 4, 3.00f, 0.92f, 0.8f, 305, 200, headshotMultiplier = 2.4f, accuracyRating = 0.97f, stabilityRating = 0.68f),
            fireMode = FireMode.SEMI, ammoType = AmmoType.ENERGY_CELL, sfxId = WeaponSfxId.FIRE_RAIL, sfxPitch = 1.0f,
            skinThemes = Triple(WeaponSkinTheme.GOLDEN, WeaponSkinTheme.NEON_CYBER, WeaponSkinTheme.LEGENDARY),
            desc = "Electromagnetic rail blaster delivering blistering hyper-velocity slugs.",
            muzzle = WeaponMuzzleProfile(1.6f, 0xFF4CC9F0L, 0xFFFFFFFFL, 0xFF00E5FFL),
        ),
        WeaponSpec(
            id = "sp_heavy", code = "SP-06", name = "HB-20 TITAN BLASTER",
            category = WeaponCategory.SPECIAL,
            modelPath = "models/blasterH.glb", icon = "blasterH.png",
            stats = WeaponStats(48, 360, 45, 2.95f, 0.62f, 3.1f, 285, 72, accuracyRating = 0.74f, stabilityRating = 0.65f),
            fireMode = FireMode.AUTO, ammoType = AmmoType.ENERGY_CELL, sfxId = WeaponSfxId.FIRE_HEAVY, sfxPitch = 1.0f,
            skinThemes = Triple(WeaponSkinTheme.SHADOW, WeaponSkinTheme.LAVA, WeaponSkinTheme.GOLDEN),
            desc = "High-capacity suppression blaster built to lock down entire corridors.",
            compatibleSlots = heavySlots,
        ),
        WeaponSpec(
            id = "sp_disruptor", code = "SP-07", name = "DX-04 ARC CARBINE",
            category = WeaponCategory.SPECIAL,
            modelPath = "models/blasterB.glb", icon = "blasterB.png",
            stats = WeaponStats(30, 620, 26, 1.90f, 0.30f, 1.7f, 155, 68, accuracyRating = 0.87f, stabilityRating = 0.86f),
            fireMode = FireMode.BURST, ammoType = AmmoType.ENERGY_CELL, sfxId = WeaponSfxId.FIRE_ENERGY, sfxPitch = 1.18f,
            skinThemes = Triple(WeaponSkinTheme.RETRO, WeaponSkinTheme.HOLOGRAPHIC, WeaponSkinTheme.PLASMA),
            desc = "Agile sci-fi arc carbine blending pistol handling with burst precision.",
        ),
    )

    val weapons: List<WeaponDefinition> = specs.map(::buildDefinition)

    private val legacyAliases = mapOf(
        "ar_01" to "arx_vector",
        "vx_viper" to "smg_vector",
        "kr_striker" to "sg_pump",
        "m7_ghost" to "pis_compact",
        "lynx_longbow" to "sn_awm",
        "nova_pulse" to "sp_energy",
    )

    val attachments: List<BlasterAttachment> = listOf(
        // BODY shells (real alternate CC0 Kenney .glb chassis swap!)
        BlasterAttachment("body_compact", AttachmentSlot.BODY, "Aero Shell C", "models/blasterC.glb", adsSpeedDeltaMs = -25, recoilMultiplier = 1.05f, stabilityDelta = -0.03f, summary = "-25ms ADS"),
        BlasterAttachment("body_heavy", AttachmentSlot.BODY, "Heavy Rail D", "models/blasterD.glb", recoilMultiplier = 0.88f, adsSpeedDeltaMs = 28, stabilityDelta = 0.08f, summary = "+8% STAB"),
        BlasterAttachment("body_pulse", AttachmentSlot.BODY, "Pulse Frame G", "models/blasterG.glb", rpmDelta = 25, reloadDeltaSec = -0.10f, stabilityDelta = 0.03f, summary = "+25 RPM"),
        BlasterAttachment("body_recon", AttachmentSlot.BODY, "Recon Shell L", "models/blasterL.glb", rangeDeltaMeters = 12, spreadMultiplier = 0.94f, summary = "+12m RNG"),

        // OPTICS (Red Dot / Holo / 2x / 3x / 4x / 6x / 8x / Sniper 10x / Cyber / Ion Visor)
        BlasterAttachment("opt_red_dot", AttachmentSlot.OPTIC, "Reflex Red Dot", "Scope_1.obj", adsSpeedDeltaMs = -10, spreadMultiplier = 0.95f, scopeTier = ScopeTier.RED_DOT, summary = "1.25x • -10ms ADS"),
        BlasterAttachment("opt_holo", AttachmentSlot.OPTIC, "Holographic Sight", "Scope_1.obj", adsSpeedDeltaMs = -5, spreadMultiplier = 0.92f, stabilityDelta = 0.02f, scopeTier = ScopeTier.HOLO, summary = "1.5x • Holo Ring"),
        BlasterAttachment("opt_2x", AttachmentSlot.OPTIC, "TAC 2x Optic", "Scope_2.obj", rangeDeltaMeters = 10, stabilityDelta = 0.03f, scopeTier = ScopeTier.SCOPE_2X, summary = "2x • +10m"),
        BlasterAttachment("opt_3x", AttachmentSlot.OPTIC, "3x Tactical BDC", "Scope_2.obj", adsSpeedDeltaMs = 24, rangeDeltaMeters = 18, stabilityDelta = 0.04f, scopeTier = ScopeTier.SCOPE_3X, summary = "3x • +18m"),
        BlasterAttachment("opt_4x", AttachmentSlot.OPTIC, "Vanguard 4x Scope", "Scope_3.obj", adsSpeedDeltaMs = 45, rangeDeltaMeters = 25, stabilityDelta = 0.04f, scopeTier = ScopeTier.SCOPE_4X, summary = "4x • +25m"),
        BlasterAttachment("opt_6x", AttachmentSlot.OPTIC, "6x Variable Optic", "Scope_3.obj", adsSpeedDeltaMs = 70, rangeDeltaMeters = 40, stabilityDelta = 0.05f, scopeTier = ScopeTier.SCOPE_6X, summary = "3x–6x • +40m"),
        BlasterAttachment("opt_8x", AttachmentSlot.OPTIC, "Longbow 8x Scope", "Scope_3.obj", adsSpeedDeltaMs = 95, rangeDeltaMeters = 55, scopeTier = ScopeTier.SCOPE_8X, summary = "4x–8x • +55m"),
        BlasterAttachment("opt_sniper", AttachmentSlot.OPTIC, "Apex 10x Sniper", "Scope_3.obj", adsSpeedDeltaMs = 120, rangeDeltaMeters = 75, spreadMultiplier = 0.85f, scopeTier = ScopeTier.SNIPER, summary = "5x–10x • +75m"),
        BlasterAttachment("opt_cyber", AttachmentSlot.OPTIC, "ARX Cyber Optic", "Scope_2.obj", adsSpeedDeltaMs = 28, rangeDeltaMeters = 28, stabilityDelta = 0.06f, scopeTier = ScopeTier.CYBER_PULSE, summary = "1.5x–4.5x • HUD"),
        BlasterAttachment("opt_thermal", AttachmentSlot.OPTIC, "Ion Visor Optic", "Scope_3.obj", adsSpeedDeltaMs = 60, rangeDeltaMeters = 42, spreadMultiplier = 0.90f, scopeTier = ScopeTier.THERMAL_MONO, summary = "2x–6x • Visor"),

        // BARRELS / EMITTERS (all 5 CC0 Quaternius silencer/barrel meshes)
        BlasterAttachment("em_suppressor", AttachmentSlot.EMITTER, "Whisper Suppressor", "Silencer_1.obj", recoilMultiplier = 0.88f, rangeDeltaMeters = -5, stabilityDelta = 0.05f, summary = "-12% RCL"),
        BlasterAttachment("em_heavy_barrel", AttachmentSlot.EMITTER, "Focused Coil", "Silencer_long.obj", damageDelta = 4, rangeDeltaMeters = 20, adsSpeedDeltaMs = 30, summary = "+4 DMG • +20m"),
        BlasterAttachment("em_comp", AttachmentSlot.EMITTER, "Recoil Compensator", "Silencer_Short.obj", recoilMultiplier = 0.78f, spreadMultiplier = 0.92f, stabilityDelta = 0.08f, summary = "-22% RCL"),
        BlasterAttachment("em_tactical", AttachmentSlot.EMITTER, "Tactical Baffle", "Silencer_2.obj", damageDelta = 2, recoilMultiplier = 0.90f, rangeDeltaMeters = 10, summary = "+2 DMG • +10m"),
        BlasterAttachment("em_fluted", AttachmentSlot.EMITTER, "Fluted Long Barrel", "Silencer_3.obj", damageDelta = 3, rangeDeltaMeters = 28, adsSpeedDeltaMs = 38, summary = "+3 DMG • +28m"),

        // STOCKS (real CC0 Stock.obj)
        BlasterAttachment("stk_tactical", AttachmentSlot.STOCK, "Tactical Stock", "Stock.obj", recoilMultiplier = 0.82f, adsSpeedDeltaMs = 18, stabilityDelta = 0.10f, summary = "+10% STAB"),
        BlasterAttachment("stk_skeleton", AttachmentSlot.STOCK, "Skeleton Stock", "Stock.obj", recoilMultiplier = 0.92f, adsSpeedDeltaMs = -18, stabilityDelta = 0.04f, summary = "-18ms ADS"),
        BlasterAttachment("stk_marksman", AttachmentSlot.STOCK, "Marksman Stock", "Stock.obj", recoilMultiplier = 0.75f, spreadMultiplier = 0.88f, adsSpeedDeltaMs = 35, stabilityDelta = 0.14f, summary = "+14% STAB"),

        // GRIPS (real CC0 Grip.obj)
        BlasterAttachment("grp_vertical", AttachmentSlot.GRIP, "Vertical Foregrip", "Grip.obj", recoilMultiplier = 0.82f, adsSpeedDeltaMs = 15, stabilityDelta = 0.09f, summary = "-18% RCL"),
        BlasterAttachment("grp_angled", AttachmentSlot.GRIP, "Angled Sprint Grip", "Grip.obj", adsSpeedDeltaMs = -35, recoilMultiplier = 0.92f, stabilityDelta = 0.04f, summary = "-35ms ADS"),
        BlasterAttachment("grp_stability", AttachmentSlot.GRIP, "Precision Stub Grip", "Grip.obj", recoilMultiplier = 0.85f, spreadMultiplier = 0.90f, stabilityDelta = 0.11f, summary = "+11% STAB"),

        // LASERS (real CC0 Flashlight.obj + live GLSL laser beam)
        BlasterAttachment("las_cyan", AttachmentSlot.LASER, "Cyan Tac Laser", "Flashlight.obj", spreadMultiplier = 0.76f, adsSpeedDeltaMs = -15, summary = "Tight hipfire"),
        BlasterAttachment("las_crimson", AttachmentSlot.LASER, "Crimson Lock Beam", "Flashlight.obj", spreadMultiplier = 0.72f, stabilityDelta = 0.04f, summary = "Max hipfire"),
        BlasterAttachment("las_amber", AttachmentSlot.LASER, "Amber Pulse Beam", "Flashlight.obj", spreadMultiplier = 0.80f, adsSpeedDeltaMs = -20, summary = "-20ms ADS"),

        // MAGAZINES / CELLS (real CC0 clipA.glb!)
        BlasterAttachment("cell_ext", AttachmentSlot.CELL, "Extended Energy Cell", "models/clipA.glb", magDelta = 12, reloadDeltaSec = 0.35f, summary = "+12 RD • +0.35s"),
        BlasterAttachment("cell_quick", AttachmentSlot.CELL, "Quick-Swap Cell", "models/clipA.glb", reloadDeltaSec = -0.45f, magDelta = -2, summary = "-0.45s RLD"),
        BlasterAttachment("cell_drum", AttachmentSlot.CELL, "High-Cap Drum Cell", "models/clipA.glb", magDelta = 20, reloadDeltaSec = 0.65f, adsSpeedDeltaMs = 28, summary = "+20 RD"),
        BlasterAttachment("cell_overclock", AttachmentSlot.CELL, "Overclock Cell", "models/clipA.glb", rpmDelta = 55, reloadDeltaSec = 0.18f, summary = "+55 RPM"),

        // DECORATIVE (real CC0 Bayonet, Bipod, Tripod, Shell Holder — purely cosmetic except subtle bipod poise)
        BlasterAttachment("dec_bayonet", AttachmentSlot.DECORATIVE, "Tactical Bayonet", "Bayonet.obj", summary = "Cosmetic"),
        BlasterAttachment("dec_blade", AttachmentSlot.DECORATIVE, "Plasma Blade Charm", "Bayonet_2.obj", summary = "Cosmetic"),
        BlasterAttachment("dec_bipod", AttachmentSlot.DECORATIVE, "Recon Bipod", "Bipod.obj", summary = "Cosmetic"),
        BlasterAttachment("dec_tripod", AttachmentSlot.DECORATIVE, "Heavy Tripod", "Tripod.obj", summary = "Cosmetic"),
        BlasterAttachment("dec_shells", AttachmentSlot.DECORATIVE, "Side Shell Rack", "models/foamBulletB.glb", summary = "Cosmetic"),
    )

    fun weaponById(id: String): WeaponDefinition {
        val resolved = legacyAliases[id] ?: id
        return weapons.firstOrNull { it.id == resolved } ?: weapons.first()
    }

    fun weaponsInCategory(category: WeaponCategory): List<WeaponDefinition> =
        weapons.filter { it.category == category }

    fun resolveSkin(build: BlasterBuild): WeaponSkin {
        val weapon = weaponById(build.frameId)
        val requested = build.skinId
        return weapon.availableSkins.firstOrNull { it.id == requested } ?: weapon.defaultSkin
    }

    fun resolveMaterial(build: BlasterBuild): WeaponMaterialPreset =
        WeaponMaterialPreset.entries.firstOrNull { it.id == build.materialId } ?: WeaponMaterialPreset.MATTE_POLYMER

    fun resolveBodyAssetPath(build: BlasterBuild): String {
        val weapon = weaponById(build.frameId)
        val bodyAttId = build.attachments[AttachmentSlot.BODY]
        val bodyModel = bodyAttId?.let { attachmentById(it)?.modelAsset }
        return if (!bodyModel.isNullOrBlank()) bodyModel else weapon.glbAssetPath
    }

    fun attachmentById(id: String): BlasterAttachment? =
        attachments.firstOrNull { it.id == id }

    fun attachmentsForSlot(slot: AttachmentSlot): List<BlasterAttachment> =
        attachments.filter { it.slot == slot }

    fun computeEffectiveStats(
        build: BlasterBuild,
        balance: WeaponBalanceConfig = WeaponBalanceConfig(),
    ): Pair<WeaponStats, ScopeTier> {
        val weapon = weaponById(build.frameId)
        val base = weapon.baseStats
        var damage = base.damage
        var rpm = base.fireRateRpm
        var mag = base.magCapacity
        var reload = base.reloadSeconds
        var recoil = base.recoilKick
        var spread = base.hipSpreadDeg
        var adsMs = base.adsSpeedMs
        var range = base.effectiveRangeMeters
        var stability = base.stabilityRating
        var scope = ScopeTier.IRON

        for ((slot, attachmentId) in build.attachments) {
            if (slot !in weapon.compatibleSlots) continue
            val att = attachmentById(attachmentId) ?: continue
            if (att.slot != slot) continue
            if (att.scopeTier != null && !ScopeCatalog.isCompatible(att.scopeTier, weapon.category)) continue
            damage += att.damageDelta
            rpm += att.rpmDelta
            mag += att.magDelta
            reload += att.reloadDeltaSec
            recoil *= att.recoilMultiplier
            spread *= att.spreadMultiplier
            adsMs += att.adsSpeedDeltaMs
            range += att.rangeDeltaMeters
            stability += att.stabilityDelta
            if (att.scopeTier != null) scope = att.scopeTier
        }

        val finalDamage = (damage * balance.globalDamageScale).toInt().coerceAtLeast(1)
        val finalRecoil = (recoil * balance.globalRecoilScale).coerceAtLeast(0.05f)
        val finalReload = (reload * balance.globalReloadScale).coerceAtLeast(0.5f)
        val finalAccuracy = (base.accuracyRating + (base.hipSpreadDeg - spread) * 0.045f).coerceIn(0.2f, 0.99f)
        val finalStability = stability.coerceIn(0.2f, 0.99f)

        return WeaponStats(
            damage = finalDamage,
            fireRateRpm = rpm.coerceAtLeast(20),
            magCapacity = mag.coerceAtLeast(1),
            reloadSeconds = finalReload,
            recoilKick = finalRecoil,
            hipSpreadDeg = spread.coerceAtLeast(0.2f),
            adsSpeedMs = adsMs.coerceAtLeast(60),
            effectiveRangeMeters = range.coerceAtLeast(5),
            headshotMultiplier = balance.headshotScaleOverride ?: base.headshotMultiplier,
            accuracyRating = finalAccuracy,
            stabilityRating = finalStability,
            pelletCount = base.pelletCount,
            splashRadiusNorm = base.splashRadiusNorm,
        ) to scope
    }

    fun compareBuilds(candidate: BlasterBuild, baseline: BlasterBuild): BuildStatDiff {
        val (a, _) = computeEffectiveStats(candidate)
        val (b, _) = computeEffectiveStats(baseline)
        return BuildStatDiff(
            damageDelta = a.damage - b.damage,
            rpmDelta = a.fireRateRpm - b.fireRateRpm,
            magDelta = a.magCapacity - b.magCapacity,
            reloadSecDelta = a.reloadSeconds - b.reloadSeconds,
            recoilDelta = a.recoilKick - b.recoilKick,
            adsSpeedMsDelta = a.adsSpeedMs - b.adsSpeedMs,
            rangeMetersDelta = a.effectiveRangeMeters - b.effectiveRangeMeters,
            accuracyDelta = a.accuracyRating - b.accuracyRating,
            stabilityDelta = a.stabilityRating - b.stabilityRating,
        )
    }
}
