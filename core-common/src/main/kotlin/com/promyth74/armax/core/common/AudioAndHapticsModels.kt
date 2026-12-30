package com.promyth74.armax.core.common

import kotlinx.serialization.Serializable

@Serializable
enum class AudioBus(val label: String) {
    WEAPON("Weapon"),
    SFX("Combat SFX"),
    UI("Interface"),
    ENV("Environment"),
}

@Serializable
enum class MusicSlot(val label: String, val defaultLoop: Boolean) {
    MAIN_MENU("Main Menu Music", true),
    LOBBY("Lobby Music", true),
    MATCH_BGM("Match Background Music", true),
    VICTORY("Victory Music", false),
    DEFEAT("Defeat Music", false),
}

@Serializable
data class CustomMusicSlotConfig(
    val localPath: String = "",
    val displayName: String = "",
    val volume: Float = 0.75f,
    val loop: Boolean = true,
) {
    val hasCustomFile: Boolean get() = localPath.isNotBlank()
    fun clamped(): CustomMusicSlotConfig = copy(volume = volume.coerceIn(0f, 1f))
}

/**
 * All 18 customizable SFX upload slots required by Prompt 13.
 */
@Serializable
enum class AudioEventSlot(val label: String, val bus: AudioBus) {
    WEAPON_FIRE("Weapon Firing", AudioBus.WEAPON),
    RELOAD("Reload", AudioBus.WEAPON),
    WEAPON_SWITCH("Weapon Switching", AudioBus.WEAPON),
    HIT_MARKER("Hit Markers", AudioBus.SFX),
    HEADSHOT("Headshots", AudioBus.SFX),
    KILL_NOTIFY("Kill Notifications", AudioBus.SFX),
    FOOTSTEPS("Footsteps", AudioBus.ENV),
    ENEMY_SOUND("Enemy Sounds", AudioBus.ENV),
    ZOMBIE_SOUND("Zombie Sounds", AudioBus.ENV),
    DRONE_SOUND("Drone Sounds", AudioBus.ENV),
    EXPLOSION("Explosions", AudioBus.SFX),
    UI_INTERACTION("UI Interactions", AudioBus.UI),
    COUNTDOWN("Countdown", AudioBus.UI),
    MATCH_START("Match Start", AudioBus.UI),
    MATCH_END("Match End", AudioBus.UI),
    HEALING("Healing", AudioBus.SFX),
    REVIVING("Reviving", AudioBus.SFX),
    ITEM_PICKUP("Item Pickup", AudioBus.SFX),
}

@Serializable
data class CustomSfxSlotConfig(
    val localPath: String = "",
    val displayName: String = "",
    val volume: Float = 1.0f,
) {
    val hasCustomFile: Boolean get() = localPath.isNotBlank()
    fun clamped(): CustomSfxSlotConfig = copy(volume = volume.coerceIn(0f, 1f))
}

@Serializable
data class ModeAudioProfile(
    val mode: GameMode,
    val musicGainScale: Float,
    val envGainScale: Float,
    val weaponPitchScale: Float,
    val description: String,
)

object ModeAudioProfiles {
    fun forMode(mode: GameMode): ModeAudioProfile = when (mode) {
        GameMode.ZOMBIE_SURVIVAL -> ModeAudioProfile(mode, 0.90f, 1.20f, 0.92f, "Boosted ambient tension & zombie cues")
        GameMode.DRONE_COMBAT -> ModeAudioProfile(mode, 0.85f, 1.15f, 1.06f, "Crisp high-frequency drone & energy focus")
        GameMode.BATTLE_ROYALE -> ModeAudioProfile(mode, 0.70f, 1.25f, 1.00f, "Lower BGM, boosted footsteps & environmental audio")
        GameMode.TEAM_DEATHMATCH -> ModeAudioProfile(mode, 0.80f, 1.00f, 1.00f, "Balanced competitive squad mix")
        GameMode.FREE_FOR_ALL -> ModeAudioProfile(mode, 0.75f, 1.10f, 1.02f, "Sharp combat & kill-confirm emphasis")
        GameMode.SOLO_OPS -> ModeAudioProfile(mode, 0.85f, 1.05f, 1.00f, "Standard tactical solo profile")
        GameMode.CUSTOM_LAN -> ModeAudioProfile(mode, 0.80f, 1.05f, 1.00f, "Balanced custom match profile")
    }
}

@Serializable
data class AudioMixConfig(
    val masterVolume: Float = 0.85f,
    val musicVolume: Float = 0.50f,
    val sfxVolume: Float = 0.90f,
    val uiVolume: Float = 0.80f,
    val weaponVolume: Float = 0.95f,
    val envVolume: Float = 0.75f,
    val perEventVolumes: Map<String, Float> = AudioEventSlot.entries.associate { it.name to 1.0f },
    val customMusicSlots: Map<String, CustomMusicSlotConfig> = MusicSlot.entries.associate {
        it.name to CustomMusicSlotConfig(loop = it.defaultLoop)
    },
    val customSfxSlots: Map<String, CustomSfxSlotConfig> = emptyMap(),
) {
    fun busVolume(bus: AudioBus): Float = when (bus) {
        AudioBus.WEAPON -> weaponVolume
        AudioBus.SFX -> sfxVolume
        AudioBus.UI -> uiVolume
        AudioBus.ENV -> envVolume
    }.coerceIn(0f, 1f)

    fun eventVolume(slot: AudioEventSlot): Float =
        (perEventVolumes[slot.name] ?: 1.0f).coerceIn(0f, 1f)

    fun effectiveSfxVolume(slot: AudioEventSlot, mode: GameMode? = null): Float {
        val modeBoost = if (mode != null && slot.bus == AudioBus.ENV) ModeAudioProfiles.forMode(mode).envGainScale else 1.0f
        return (masterVolume.coerceIn(0f, 1f) * busVolume(slot.bus) * eventVolume(slot) * modeBoost).coerceIn(0f, 1f)
    }

    fun musicConfig(slot: MusicSlot): CustomMusicSlotConfig =
        (customMusicSlots[slot.name] ?: CustomMusicSlotConfig(loop = slot.defaultLoop)).clamped()

    fun effectiveMusicVolume(slot: MusicSlot, mode: GameMode? = null): Float {
        val modeGain = if (mode != null && slot == MusicSlot.MATCH_BGM) ModeAudioProfiles.forMode(mode).musicGainScale else 1.0f
        return (masterVolume.coerceIn(0f, 1f) * musicVolume.coerceIn(0f, 1f) * musicConfig(slot).volume * modeGain).coerceIn(0f, 1f)
    }

    fun sfxConfig(slot: AudioEventSlot): CustomSfxSlotConfig =
        (customSfxSlots[slot.name] ?: CustomSfxSlotConfig()).clamped()

    fun clamped(): AudioMixConfig = copy(
        masterVolume = masterVolume.coerceIn(0f, 1f),
        musicVolume = musicVolume.coerceIn(0f, 1f),
        sfxVolume = sfxVolume.coerceIn(0f, 1f),
        uiVolume = uiVolume.coerceIn(0f, 1f),
        weaponVolume = weaponVolume.coerceIn(0f, 1f),
        envVolume = envVolume.coerceIn(0f, 1f),
        perEventVolumes = perEventVolumes.mapValues { (_, v) -> v.coerceIn(0f, 1f) },
        customMusicSlots = customMusicSlots.mapValues { (_, v) -> v.clamped() },
        customSfxSlots = customSfxSlots.mapValues { (_, v) -> v.clamped() },
    )

    companion object {
        const val MAX_CONCURRENT_SFX = 6
        const val MAX_CACHED_CUSTOM_SFX = 16
        val supportedAudioExtensions: Set<String> = setOf("mp3", "wav", "ogg", "flac")
    }
}

/**
 * All 10 required vibration events from Prompt 13.
 */
@Serializable
enum class HapticEvent(val label: String, val defaultPattern: HapticPatternStyle) {
    WEAPON_FIRE("Weapon Firing", HapticPatternStyle.CRISP),
    HIT_CONFIRM("Hit Confirmation", HapticPatternStyle.CRISP),
    CRITICAL_HIT("Critical Hit / Headshot", HapticPatternStyle.DOUBLE_TAP),
    TAKE_DAMAGE("Taking Damage", HapticPatternStyle.HEAVY),
    EXPLOSION("Explosion", HapticPatternStyle.HEAVY),
    RELOAD_COMPLETE("Reload Completion", HapticPatternStyle.DOUBLE_TAP),
    UI_BUTTON("Button Interaction", HapticPatternStyle.CRISP),
    VICTORY("Victory", HapticPatternStyle.FANFARE),
    DEFEAT("Defeat", HapticPatternStyle.HEARTBEAT),
    COUNTDOWN("Countdown", HapticPatternStyle.RHYTHMIC),
}

@Serializable
enum class HapticPatternStyle(val label: String) {
    CRISP("Crisp"),
    HEAVY("Heavy"),
    DOUBLE_TAP("Double Tap"),
    RHYTHMIC("Rhythmic"),
    HEARTBEAT("Heartbeat"),
    FANFARE("Fanfare"),
}

data class HapticWaveformSpec(
    val timingsMs: LongArray,
    val amplitudes: IntArray,
)

@Serializable
data class HapticsConfig(
    val masterEnabled: Boolean = true,
    val intensity: Float = 0.85f,
    val eventEnabled: Map<String, Boolean> = HapticEvent.entries.associate { it.name to true },
    val eventPatterns: Map<String, HapticPatternStyle> = HapticEvent.entries.associate { it.name to it.defaultPattern },
) {
    fun isEnabled(event: HapticEvent): Boolean = masterEnabled && (eventEnabled[event.name] ?: true)

    fun patternFor(event: HapticEvent): HapticPatternStyle =
        eventPatterns[event.name] ?: event.defaultPattern

    fun waveformFor(event: HapticEvent, strengthMultiplier: Float = 1.0f): HapticWaveformSpec {
        val style = patternFor(event)
        val scale = (intensity.coerceIn(0.2f, 1.0f) * strengthMultiplier.coerceIn(0.4f, 1.5f)).coerceIn(0.15f, 1.0f)
        fun amp(base: Int): Int = (base * scale).toInt().coerceIn(30, 255)
        return when (style) {
            HapticPatternStyle.CRISP -> HapticWaveformSpec(longArrayOf(0, 18), intArrayOf(0, amp(175)))
            HapticPatternStyle.HEAVY -> HapticWaveformSpec(longArrayOf(0, 65), intArrayOf(0, amp(255)))
            HapticPatternStyle.DOUBLE_TAP -> HapticWaveformSpec(longArrayOf(0, 20, 45, 28), intArrayOf(0, amp(180), 0, amp(255)))
            HapticPatternStyle.RHYTHMIC -> HapticWaveformSpec(longArrayOf(0, 25, 90, 25, 90, 40), intArrayOf(0, amp(150), 0, amp(170), 0, amp(230)))
            HapticPatternStyle.HEARTBEAT -> HapticWaveformSpec(longArrayOf(0, 50, 75, 95), intArrayOf(0, amp(210), 0, amp(150)))
            HapticPatternStyle.FANFARE -> HapticWaveformSpec(longArrayOf(0, 35, 50, 35, 50, 110), intArrayOf(0, amp(180), 0, amp(210), 0, amp(255)))
        }
    }

    fun clamped(): HapticsConfig = copy(intensity = intensity.coerceIn(0.2f, 1.0f))
}
