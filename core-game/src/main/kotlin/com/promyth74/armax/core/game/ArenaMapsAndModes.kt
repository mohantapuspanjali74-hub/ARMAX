package com.promyth74.armax.core.game

import com.promyth74.armax.core.common.GameMode
import kotlinx.serialization.Serializable

@Serializable
enum class ArenaEnvironment(val label: String) {
    INDOOR_ARENA("INDOOR"),
    OUTDOOR_ARENA("OUTDOOR"),
    TRAINING_GROUND("TRAINING"),
    ZOMBIE_ARENA("ZOMBIE"),
    DRONE_ARENA("DRONE"),
    BATTLE_ROYALE_ZONE("BR ZONE"),
}

@Serializable
enum class EnvironmentEffect(val label: String, val tintArgb: Long) {
    NONE("CLEAR", 0x00000000L),
    NIGHT_OPS("NIGHT OPS", 0x3A081022L),
    FOG_MIST("TACTICAL FOG", 0x2E9AA3B5L),
    STORM_WIND("DUST STORM", 0x2EA65D1EL),
    NEON_CYBER("CYBER HAZE", 0x28114055L),
}

@Serializable
enum class BotDifficulty(
    val label: String,
    val reactionSec: Float,
    val accuracy: Float,
    val moveSpeedDegPerSec: Float,
    val damageScale: Float,
    val hpScale: Float,
) {
    EASY("EASY", 1.8f, 0.25f, 10f, 0.55f, 0.80f),
    NORMAL("NORMAL", 1.25f, 0.42f, 15f, 0.78f, 1.00f),
    HARD("HARD", 0.85f, 0.62f, 22f, 1.00f, 1.15f),
    EXPERT("EXPERT", 0.55f, 0.80f, 28f, 1.15f, 1.30f),
}

@Serializable
enum class BrTeamFormat(val label: String, val teamSize: Int) {
    SOLO("SOLO", 1),
    DUO("DUO", 2),
    SQUAD("SQUAD", 4),
}

@Serializable
enum class WeaponRestriction(val label: String) {
    ALL_WEAPONS("ALL WEAPONS"),
    PISTOLS_ONLY("PISTOLS ONLY"),
    SMG_CQC("SMGs & SHOTGUNS"),
    SNIPERS_ONLY("SNIPERS ONLY"),
    ENERGY_ONLY("SPECIAL / ENERGY");

    fun isAllowed(weapon: WeaponDefinition): Boolean = when (this) {
        ALL_WEAPONS -> true
        PISTOLS_ONLY -> weapon.category == WeaponCategory.PISTOL
        SMG_CQC -> weapon.category == WeaponCategory.SMG || weapon.category == WeaponCategory.SHOTGUN
        SNIPERS_ONLY -> weapon.category == WeaponCategory.SNIPER
        ENERGY_ONLY -> weapon.category == WeaponCategory.SPECIAL
    }
}

@Serializable
data class MapPoint(val xMeters: Float, val zMeters: Float, val label: String = "")

@Serializable
data class MapCoverBlock(
    val id: String,
    val xMeters: Float,
    val zMeters: Float,
    val widthMeters: Float,
    val heightMeters: Float,
    val kind: String = "WALL",
)

@Serializable
data class ArenaMapDefinition(
    val id: String,
    val name: String,
    val environment: ArenaEnvironment,
    val sizeMeters: Float,
    val description: String,
    val recommendedModes: Set<GameMode>,
    val spawnPoints: List<MapPoint>,
    val lootPoints: List<MapPoint>,
    val coverObjects: List<MapCoverBlock>,
    val safeZoneStartRadiusMeters: Float,
    val defaultEffect: EnvironmentEffect = EnvironmentEffect.NONE,
)

/**
 * Compact, OPPO-F11-friendly modular map catalogue spanning all 6 arena archetypes.
 */
object MapCatalog {
    val maps: List<ArenaMapDefinition> = listOf(
        ArenaMapDefinition(
            id = "map_cyber_bunker",
            name = "CYBER BUNKER",
            environment = ArenaEnvironment.INDOOR_ARENA,
            sizeMeters = 40f,
            description = "Tight indoor corridor arena built for fast CQC firefights.",
            recommendedModes = setOf(GameMode.FREE_FOR_ALL, GameMode.TEAM_DEATHMATCH, GameMode.CUSTOM_LAN),
            spawnPoints = listOf(
                MapPoint(-14f, -14f, "Red-A"), MapPoint(-14f, 0f, "Red-B"),
                MapPoint(-14f, 14f, "Red-C"), MapPoint(0f, -15f, "Mid-N"),
                MapPoint(14f, -14f, "Blue-A"), MapPoint(14f, 0f, "Blue-B"),
                MapPoint(14f, 14f, "Blue-C"), MapPoint(0f, 15f, "Mid-S"),
            ),
            lootPoints = listOf(
                MapPoint(0f, 0f, "Core"), MapPoint(-6f, -8f, "Med-W"),
                MapPoint(6f, 8f, "Med-E"), MapPoint(-6f, 8f, "Ammo-SW"),
                MapPoint(6f, -8f, "Ammo-NE"), MapPoint(0f, 6f, "Armor-S"),
            ),
            coverObjects = listOf(
                MapCoverBlock("cb1", -5f, 0f, 2f, 2.2f, "PILLAR"),
                MapCoverBlock("cb2", 5f, 0f, 2f, 2.2f, "PILLAR"),
                MapCoverBlock("cb3", 0f, -7f, 6f, 1.4f, "BARRICADE"),
                MapCoverBlock("cb4", 0f, 7f, 6f, 1.4f, "BARRICADE"),
                MapCoverBlock("cb5", -10f, 6f, 3f, 2.0f, "CRATE"),
                MapCoverBlock("cb6", 10f, -6f, 3f, 2.0f, "CRATE"),
            ),
            safeZoneStartRadiusMeters = 22f,
            defaultEffect = EnvironmentEffect.NEON_CYBER,
        ),
        ArenaMapDefinition(
            id = "map_outpost_yard",
            name = "OUTPOST YARD",
            environment = ArenaEnvironment.OUTDOOR_ARENA,
            sizeMeters = 60f,
            description = "Sunlit outdoor compound balancing SMG flanks and sniper lanes.",
            recommendedModes = setOf(GameMode.TEAM_DEATHMATCH, GameMode.FREE_FOR_ALL, GameMode.SOLO_OPS, GameMode.CUSTOM_LAN),
            spawnPoints = listOf(
                MapPoint(-24f, -18f, "A1"), MapPoint(-24f, 0f, "A2"),
                MapPoint(-24f, 18f, "A3"), MapPoint(0f, -24f, "N1"),
                MapPoint(24f, -18f, "B1"), MapPoint(24f, 0f, "B2"),
                MapPoint(24f, 18f, "B3"), MapPoint(0f, 24f, "S1"),
            ),
            lootPoints = listOf(
                MapPoint(0f, 0f, "Drop-C"), MapPoint(-12f, -10f, "Crate-W"),
                MapPoint(12f, 10f, "Crate-E"), MapPoint(-12f, 12f, "Crate-SW"),
                MapPoint(12f, -12f, "Crate-NE"), MapPoint(0f, -14f, "Tower-N"),
                MapPoint(0f, 14f, "Tower-S"), MapPoint(8f, 0f, "Bunker-E"),
            ),
            coverObjects = listOf(
                MapCoverBlock("oy1", -14f, 0f, 4f, 2.5f, "CONTAINER"),
                MapCoverBlock("oy2", 14f, 0f, 4f, 2.5f, "CONTAINER"),
                MapCoverBlock("oy3", 0f, -12f, 5f, 1.5f, "SANDBAG"),
                MapCoverBlock("oy4", 0f, 12f, 5f, 1.5f, "SANDBAG"),
                MapCoverBlock("oy5", -8f, -16f, 3f, 2.2f, "WALL"),
                MapCoverBlock("oy6", 8f, 16f, 3f, 2.2f, "WALL"),
                MapCoverBlock("oy7", 0f, 0f, 3f, 1.2f, "HUB"),
            ),
            safeZoneStartRadiusMeters = 32f,
            defaultEffect = EnvironmentEffect.NONE,
        ),
        ArenaMapDefinition(
            id = "map_tactical_range",
            name = "TACTICAL RANGE",
            environment = ArenaEnvironment.TRAINING_GROUND,
            sizeMeters = 35f,
            description = "Compact calibration range for scopes, recoil, and bot drills.",
            recommendedModes = setOf(GameMode.SOLO_OPS, GameMode.DRONE_COMBAT, GameMode.CUSTOM_LAN),
            spawnPoints = listOf(
                MapPoint(0f, -12f, "Line-1"), MapPoint(-6f, -12f, "Line-2"),
                MapPoint(6f, -12f, "Line-3"), MapPoint(0f, 12f, "Target"),
            ),
            lootPoints = listOf(
                MapPoint(-5f, -6f, "Rack-W"), MapPoint(5f, -6f, "Rack-E"),
                MapPoint(0f, -4f, "Ammo-C"), MapPoint(0f, 4f, "Med-N"),
            ),
            coverObjects = listOf(
                MapCoverBlock("tr1", -8f, 2f, 3f, 1.3f, "BENCH"),
                MapCoverBlock("tr2", 8f, 2f, 3f, 1.3f, "BENCH"),
                MapCoverBlock("tr3", -3f, 8f, 2f, 1.8f, "TARGET_WALL"),
                MapCoverBlock("tr4", 3f, 8f, 2f, 1.8f, "TARGET_WALL"),
            ),
            safeZoneStartRadiusMeters = 20f,
            defaultEffect = EnvironmentEffect.NONE,
        ),
        ArenaMapDefinition(
            id = "map_quarantine_lab",
            name = "QUARANTINE LAB",
            environment = ArenaEnvironment.ZOMBIE_ARENA,
            sizeMeters = 45f,
            description = "Containment sector overrun by infected waves and boss brutes.",
            recommendedModes = setOf(GameMode.ZOMBIE_SURVIVAL, GameMode.SOLO_OPS, GameMode.CUSTOM_LAN),
            spawnPoints = listOf(
                MapPoint(0f, 0f, "Hold"), MapPoint(-18f, -12f, "Gate-W"),
                MapPoint(18f, -12f, "Gate-E"), MapPoint(-18f, 12f, "Vent-SW"),
                MapPoint(18f, 12f, "Vent-SE"), MapPoint(0f, 18f, "Hatch-N"),
            ),
            lootPoints = listOf(
                MapPoint(-4f, 0f, "Med-Lab"), MapPoint(4f, 0f, "Ammo-Bay"),
                MapPoint(0f, -8f, "Crate-S"), MapPoint(0f, 8f, "Armor-N"),
                MapPoint(-10f, -6f, "Supply-W"), MapPoint(10f, 6f, "Supply-E"),
            ),
            coverObjects = listOf(
                MapCoverBlock("ql1", -8f, 0f, 2.4f, 2.2f, "TANK"),
                MapCoverBlock("ql2", 8f, 0f, 2.4f, 2.2f, "TANK"),
                MapCoverBlock("ql3", 0f, -11f, 5f, 1.5f, "AIRLOCK"),
                MapCoverBlock("ql4", 0f, 11f, 5f, 1.5f, "AIRLOCK"),
                MapCoverBlock("ql5", -12f, 9f, 2f, 1.8f, "CRATE"),
            ),
            safeZoneStartRadiusMeters = 25f,
            defaultEffect = EnvironmentEffect.FOG_MIST,
        ),
        ArenaMapDefinition(
            id = "map_sky_deck",
            name = "SKY DECK",
            environment = ArenaEnvironment.DRONE_ARENA,
            sizeMeters = 50f,
            description = "Open-air rooftop helipad engineered for vertical drone tracking.",
            recommendedModes = setOf(GameMode.DRONE_COMBAT, GameMode.SOLO_OPS, GameMode.CUSTOM_LAN),
            spawnPoints = listOf(
                MapPoint(0f, -16f, "Pad-S"), MapPoint(-16f, 0f, "Pad-W"),
                MapPoint(16f, 0f, "Pad-E"), MapPoint(0f, 16f, "Pad-N"),
            ),
            lootPoints = listOf(
                MapPoint(0f, 0f, "Heli-Core"), MapPoint(-9f, -9f, "Cell-SW"),
                MapPoint(9f, 9f, "Cell-NE"), MapPoint(9f, -9f, "Med-SE"),
            ),
            coverObjects = listOf(
                MapCoverBlock("sd1", -6f, -6f, 3f, 1.4f, "CONSOLE"),
                MapCoverBlock("sd2", 6f, 6f, 3f, 1.4f, "CONSOLE"),
                MapCoverBlock("sd3", -6f, 6f, 2.5f, 1.8f, "BEACON"),
                MapCoverBlock("sd4", 6f, -6f, 2.5f, 1.8f, "BEACON"),
            ),
            safeZoneStartRadiusMeters = 28f,
            defaultEffect = EnvironmentEffect.NIGHT_OPS,
        ),
        ArenaMapDefinition(
            id = "map_ashford_drop",
            name = "ASHFORD SECTOR",
            environment = ArenaEnvironment.BATTLE_ROYALE_ZONE,
            sizeMeters = 120f,
            description = "Compact multi-zone Battle Royale map tuned for OPPO F11 & LAN.",
            recommendedModes = setOf(GameMode.BATTLE_ROYALE, GameMode.CUSTOM_LAN),
            spawnPoints = listOf(
                MapPoint(-45f, -45f, "West Docks"), MapPoint(45f, -45f, "Solar Array"),
                MapPoint(-45f, 45f, "Pine Camp"), MapPoint(45f, 45f, "Radar Hill"),
                MapPoint(0f, -48f, "South Gate"), MapPoint(0f, 48f, "North Dam"),
                MapPoint(-48f, 0f, "Old Mill"), MapPoint(48f, 0f, "Cargo Yard"),
            ),
            lootPoints = (0 until 16).map { idx ->
                val col = idx % 4
                val row = idx / 4
                MapPoint(-36f + col * 24f, -36f + row * 24f, "Loot-${idx + 1}")
            },
            coverObjects = (0 until 10).map { idx ->
                val angle = idx * (360f / 10f) * Math.PI / 180.0
                MapCoverBlock(
                    id = "ad$idx",
                    xMeters = (kotlin.math.cos(angle) * 28.0).toFloat(),
                    zMeters = (kotlin.math.sin(angle) * 28.0).toFloat(),
                    widthMeters = 4.5f,
                    heightMeters = 2.6f,
                    kind = if (idx % 2 == 0) "HOUSE" else "BUNKER",
                )
            },
            safeZoneStartRadiusMeters = 64f,
            defaultEffect = EnvironmentEffect.STORM_WIND,
        ),
    )

    fun byId(id: String): ArenaMapDefinition =
        maps.firstOrNull { it.id == id } ?: maps.first()

    fun defaultMapFor(mode: GameMode): ArenaMapDefinition =
        maps.firstOrNull { mode in it.recommendedModes } ?: maps.first()
}

@Serializable
data class CustomMatchRules(
    val baseMode: GameMode = GameMode.TEAM_DEATHMATCH,
    val mapId: String = "map_cyber_bunker",
    val brFormat: BrTeamFormat = BrTeamFormat.SOLO,
    val maxPlayers: Int = 8,
    val teamSize: Int = 4,
    val durationSec: Int = 240,
    val startingHealth: Int = 100,
    val startingArmor: Int = 50,
    val weaponRestriction: WeaponRestriction = WeaponRestriction.ALL_WEAPONS,
    val friendlyFireEnabled: Boolean = false,
    val respawnEnabled: Boolean = true,
    val respawnDelaySec: Int = 3,
    val scoreLimit: Int = 20,
    val botCount: Int = 4,
    val botDifficulty: BotDifficulty = BotDifficulty.NORMAL,
    val environmentEffect: EnvironmentEffect = EnvironmentEffect.NONE,
    val safeZoneEnabled: Boolean = false,
) {
    companion object {
        fun defaultsFor(mode: GameMode): CustomMatchRules {
            val map = MapCatalog.defaultMapFor(mode)
            return when (mode) {
                GameMode.FREE_FOR_ALL -> CustomMatchRules(
                    baseMode = mode, mapId = map.id, maxPlayers = 8, teamSize = 1,
                    durationSec = 210, scoreLimit = 15, botCount = 5, respawnEnabled = true,
                    environmentEffect = map.defaultEffect,
                )
                GameMode.TEAM_DEATHMATCH -> CustomMatchRules(
                    baseMode = mode, mapId = map.id, maxPlayers = 8, teamSize = 4,
                    durationSec = 240, scoreLimit = 20, botCount = 5, respawnEnabled = true,
                    environmentEffect = map.defaultEffect,
                )
                GameMode.BATTLE_ROYALE -> CustomMatchRules(
                    baseMode = mode, mapId = map.id, brFormat = BrTeamFormat.SOLO, maxPlayers = 8,
                    teamSize = 1, durationSec = 300, scoreLimit = 8, botCount = 7,
                    respawnEnabled = false, safeZoneEnabled = true, environmentEffect = map.defaultEffect,
                )
                GameMode.SOLO_OPS -> CustomMatchRules(
                    baseMode = mode, mapId = map.id, maxPlayers = 1, teamSize = 1,
                    durationSec = 300, scoreLimit = 5, botCount = 4, respawnEnabled = false,
                    environmentEffect = map.defaultEffect,
                )
                GameMode.ZOMBIE_SURVIVAL -> CustomMatchRules(
                    baseMode = mode, mapId = map.id, maxPlayers = 4, teamSize = 4,
                    durationSec = 360, scoreLimit = 5, botCount = 6, respawnEnabled = false,
                    environmentEffect = map.defaultEffect,
                )
                GameMode.DRONE_COMBAT -> CustomMatchRules(
                    baseMode = mode, mapId = map.id, maxPlayers = 4, teamSize = 4,
                    durationSec = 300, scoreLimit = 5, botCount = 5, respawnEnabled = false,
                    environmentEffect = map.defaultEffect,
                )
                GameMode.CUSTOM_LAN -> CustomMatchRules(
                    baseMode = GameMode.TEAM_DEATHMATCH, mapId = map.id, maxPlayers = 8, teamSize = 4,
                    durationSec = 240, scoreLimit = 20, botCount = 4, respawnEnabled = true,
                    environmentEffect = map.defaultEffect,
                )
            }
        }
    }
}
