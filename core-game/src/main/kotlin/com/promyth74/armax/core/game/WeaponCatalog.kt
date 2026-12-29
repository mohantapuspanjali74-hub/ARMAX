package com.promyth74.armax.core.game

import kotlinx.serialization.Serializable

@Serializable
enum class WeaponCategory(val label: String) {
    PISTOL("SIDEARM"),
    SMG("SMG"),
    ASSAULT_RIFLE("ASSAULT"),
    SHOTGUN("SHOTGUN"),
    SNIPER("MARKSMAN"),
    PULSE_BLASTER("PULSE"),
}

@Serializable
enum class AttachmentSlot(val label: String) {
    OPTIC("OPTIC"),
    EMITTER("EMITTER"),
    GRIP("GRIP"),
    LASER("LASER"),
    CELL("CELL"),
}

@Serializable
enum class ScopeTier(val label: String, val zoomFactor: Float, val defaultSensitivityScale: Float) {
    IRON("IRON", 1.0f, 1.0f),
    RED_DOT("RED DOT", 1.25f, 0.85f),
    SCOPE_2X("2X", 2.0f, 0.65f),
    SCOPE_4X("4X", 4.0f, 0.42f),
    SCOPE_8X("8X", 8.0f, 0.24f),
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
    val scopeTier: ScopeTier? = null,
)

@Serializable
data class WeaponDefinition(
    val id: String,
    val name: String,
    val category: WeaponCategory,
    val glbAssetPath: String,
    val iconAssetName: String,
    val baseStats: WeaponStats,
    val description: String,
)

@Serializable
data class BlasterBuild(
    val frameId: String,
    val attachments: Map<AttachmentSlot, String> = emptyMap(),
)

object WeaponCatalog {
    val weapons: List<WeaponDefinition> = listOf(
        WeaponDefinition(
            id = "arx_vector",
            name = "ARX-416 VECTOR",
            category = WeaponCategory.ASSAULT_RIFLE,
            glbAssetPath = "models/blasterA.glb",
            iconAssetName = "blasterA.png",
            baseStats = WeaponStats(28, 680, 30, 2.2f, 0.42f, 2.4f, 210, 85),
            description = "Balanced tactical pulse rifle suited for indoor and rooftop ranges.",
        ),
        WeaponDefinition(
            id = "vx_viper",
            name = "VX-9 VIPER",
            category = WeaponCategory.SMG,
            glbAssetPath = "models/blasterE.glb",
            iconAssetName = "blasterE.png",
            baseStats = WeaponStats(19, 920, 32, 1.8f, 0.31f, 2.9f, 150, 40),
            description = "High-cadence compact blaster built for fast CQC tags.",
        ),
        WeaponDefinition(
            id = "kr_striker",
            name = "KR-12 STRIKER",
            category = WeaponCategory.SHOTGUN,
            glbAssetPath = "models/blasterK.glb",
            iconAssetName = "blasterK.png",
            baseStats = WeaponStats(72, 120, 6, 2.6f, 0.85f, 5.2f, 240, 20),
            description = "Wide-aperture scatter emitter delivering heavy close-range impact.",
        ),
        WeaponDefinition(
            id = "m7_ghost",
            name = "M7 GHOST",
            category = WeaponCategory.PISTOL,
            glbAssetPath = "models/blasterB.glb",
            iconAssetName = "blasterB.png",
            baseStats = WeaponStats(22, 420, 15, 1.35f, 0.24f, 1.8f, 110, 35),
            description = "Featherweight backup sidearm with rapid draw and reload.",
        ),
        WeaponDefinition(
            id = "lynx_longbow",
            name = "LYNX-8 LONGBOW",
            category = WeaponCategory.SNIPER,
            glbAssetPath = "models/blasterM.glb",
            iconAssetName = "blasterM.png",
            baseStats = WeaponStats(96, 52, 5, 3.0f, 0.95f, 1.2f, 340, 180, headshotMultiplier = 2.5f),
            description = "Precision long-range beam lance optimized for 4x/8x optics.",
        ),
        WeaponDefinition(
            id = "nova_pulse",
            name = "NOVA-X PULSE",
            category = WeaponCategory.PULSE_BLASTER,
            glbAssetPath = "models/blasterF.glb",
            iconAssetName = "blasterF.png",
            baseStats = WeaponStats(34, 520, 24, 2.0f, 0.36f, 2.0f, 185, 70),
            description = "Balanced laser-tag arena emitter with low heat bloom.",
        ),
    )

    val attachments: List<BlasterAttachment> = listOf(
        // Optics (CC0 Quaternius accessory mappings)
        BlasterAttachment("opt_red_dot", AttachmentSlot.OPTIC, "Reflex Red Dot", "Scope_1.obj", adsSpeedDeltaMs = -10, spreadMultiplier = 0.95f, scopeTier = ScopeTier.RED_DOT),
        BlasterAttachment("opt_2x", AttachmentSlot.OPTIC, "TAC 2x Holo", "Scope_2.obj", rangeDeltaMeters = 10, scopeTier = ScopeTier.SCOPE_2X),
        BlasterAttachment("opt_4x", AttachmentSlot.OPTIC, "Vanguard 4x", "Scope_3.obj", adsSpeedDeltaMs = 45, rangeDeltaMeters = 25, scopeTier = ScopeTier.SCOPE_4X),
        BlasterAttachment("opt_8x", AttachmentSlot.OPTIC, "Longbow 8x", "Scope_3.obj", adsSpeedDeltaMs = 95, rangeDeltaMeters = 55, scopeTier = ScopeTier.SCOPE_8X),

        // Emitters / Barrels
        BlasterAttachment("em_suppressor", AttachmentSlot.EMITTER, "Whisper Suppressor", "Silencer_1.obj", recoilMultiplier = 0.88f, rangeDeltaMeters = -5),
        BlasterAttachment("em_heavy_barrel", AttachmentSlot.EMITTER, "Focused Coil", "Silencer_long.obj", damageDelta = 4, rangeDeltaMeters = 20, adsSpeedDeltaMs = 30),
        BlasterAttachment("em_comp", AttachmentSlot.EMITTER, "Recoil Compensator", "Silencer_Short.obj", recoilMultiplier = 0.78f, spreadMultiplier = 0.92f),

        // Grips
        BlasterAttachment("grp_vertical", AttachmentSlot.GRIP, "Vertical Foregrip", "Grip.obj", recoilMultiplier = 0.82f, adsSpeedDeltaMs = 15),
        BlasterAttachment("grp_angled", AttachmentSlot.GRIP, "Angled Sprint Grip", "Grip.obj", adsSpeedDeltaMs = -35, recoilMultiplier = 0.92f),

        // Lasers
        BlasterAttachment("las_cyan", AttachmentSlot.LASER, "Cyan Tac Laser", "Flashlight.obj", spreadMultiplier = 0.76f, adsSpeedDeltaMs = -15),
        BlasterAttachment("las_crimson", AttachmentSlot.LASER, "Crimson Lock Beam", "Flashlight.obj", spreadMultiplier = 0.72f),

        // Cells / Magazines
        BlasterAttachment("cell_ext", AttachmentSlot.CELL, "Extended Energy Cell", null, magDelta = 12, reloadDeltaSec = 0.35f),
        BlasterAttachment("cell_quick", AttachmentSlot.CELL, "Quick-Swap Cell", null, reloadDeltaSec = -0.45f, magDelta = -2),
    )

    fun weaponById(id: String): WeaponDefinition =
        weapons.firstOrNull { it.id == id } ?: weapons.first()

    fun attachmentById(id: String): BlasterAttachment? =
        attachments.firstOrNull { it.id == id }

    fun attachmentsForSlot(slot: AttachmentSlot): List<BlasterAttachment> =
        attachments.filter { it.slot == slot }

    fun computeEffectiveStats(build: BlasterBuild): Pair<WeaponStats, ScopeTier> {
        val base = weaponById(build.frameId).baseStats
        var damage = base.damage
        var rpm = base.fireRateRpm
        var mag = base.magCapacity
        var reload = base.reloadSeconds
        var recoil = base.recoilKick
        var spread = base.hipSpreadDeg
        var adsMs = base.adsSpeedMs
        var range = base.effectiveRangeMeters
        var scope = ScopeTier.IRON

        for ((slot, attachmentId) in build.attachments) {
            val att = attachmentById(attachmentId) ?: continue
            if (att.slot != slot) continue
            damage += att.damageDelta
            rpm += att.rpmDelta
            mag += att.magDelta
            reload += att.reloadDeltaSec
            recoil *= att.recoilMultiplier
            spread *= att.spreadMultiplier
            adsMs += att.adsSpeedDeltaMs
            range += att.rangeDeltaMeters
            if (att.scopeTier != null) scope = att.scopeTier
        }

        return WeaponStats(
            damage = damage.coerceAtLeast(1),
            fireRateRpm = rpm.coerceAtLeast(30),
            magCapacity = mag.coerceAtLeast(1),
            reloadSeconds = reload.coerceAtLeast(0.5f),
            recoilKick = recoil.coerceAtLeast(0.05f),
            hipSpreadDeg = spread.coerceAtLeast(0.2f),
            adsSpeedMs = adsMs.coerceAtLeast(60),
            effectiveRangeMeters = range.coerceAtLeast(5),
            headshotMultiplier = base.headshotMultiplier,
        ) to scope
    }
}
