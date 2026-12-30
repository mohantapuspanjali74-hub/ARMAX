package com.promyth74.armax.core.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.promyth74.armax.core.common.ArMode
import com.promyth74.armax.core.common.ArmaxAccentColor
import com.promyth74.armax.core.common.ArmaxFontPreset
import com.promyth74.armax.core.common.ArmaxLogger
import com.promyth74.armax.core.common.ArmaxMenuTheme
import com.promyth74.armax.core.common.AudioMixConfig
import com.promyth74.armax.core.common.CrosshairConfig
import com.promyth74.armax.core.common.HapticsConfig
import com.promyth74.armax.core.common.HudLayoutConfig
import com.promyth74.armax.core.common.HudLayoutPreset
import com.promyth74.armax.core.common.QualityProfile
import com.promyth74.armax.core.common.RadarSettings
import com.promyth74.armax.core.game.AdsControlMode
import com.promyth74.armax.core.game.BlasterBuild
import com.promyth74.armax.core.game.ReticleColorPreset
import com.promyth74.armax.core.game.ReticleStyle
import com.promyth74.armax.core.game.ScopeCatalog
import com.promyth74.armax.core.game.ScopeCustomization
import com.promyth74.armax.core.game.ScopeSkinTheme
import com.promyth74.armax.core.game.TeamSide
import com.promyth74.armax.core.game.WeaponCatalog
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.armaxDataStore by preferencesDataStore(name = "armax_settings")

enum class HudPreset(val label: String) {
    TWO_FINGER("2-FINGER"),
    THREE_FINGER_CLAW("3-FINGER CLAW"),
    FOUR_FINGER_CLAW("4-FINGER CLAW"),
}

data class ArmaxSettings(
    val autoQualityEnabled: Boolean = true,
    val qualityProfile: QualityProfile = QualityProfile.BALANCED,
    val thermalGuardEnabled: Boolean = true,
    val reducedFlashEnabled: Boolean = false,
    val arMode: ArMode = ArMode.AUTO,
    val preferArCoreWhenAvailable: Boolean = true,
    val playerTeam: TeamSide = TeamSide.RED,
    val friendlyFireEnabled: Boolean = false,
    val useColorTeamHeuristic: Boolean = false,
    val hitboxScale: Float = 1.0f,
    val poseMinConfidence: Float = 0.45f,
    val showPoseOverlay: Boolean = true,
    val poseDelegatePreference: String = "AUTO",
    val masterVolume: Float = 0.85f,
    val sfxVolume: Float = 0.90f,
    val musicVolume: Float = 0.45f,
    val hapticsEnabled: Boolean = true,
    val gyroSensitivity: Float = 1.0f,
    val adsSensitivity: Float = 0.75f,
    val adsControlMode: AdsControlMode = AdsControlMode.TAP,
    val scopeBlurEnabled: Boolean = true,
    val reticleStyle: ReticleStyle? = null,
    val reticleColor: ReticleColorPreset = ReticleColorPreset.CYAN,
    val reticleSize: Float = 1.0f,
    val scopeSkin: ScopeSkinTheme = ScopeSkinTheme.TACTICAL_DARK,
    val scopeBrightness: Float = 1.0f,
    val scopeSensitivities: Map<String, Float> = ScopeCatalog.defaultSensitivities(),
    val hudPreset: HudPreset = HudPreset.TWO_FINGER,
    val callsign: String = "MYTH_OP",
    val safetyAccepted: Boolean = false,
    // Prompt 12 UI & HUD Customization
    val menuTheme: ArmaxMenuTheme = ArmaxMenuTheme.OBSIDIAN_TACTICAL,
    val accentColor: ArmaxAccentColor = ArmaxAccentColor.CRIMSON,
    val fontPreset: ArmaxFontPreset = ArmaxFontPreset.TACTICAL_SANS,
    val customFontPath: String = "",
    val fontScale: Float = 1.0f,
    val uiScale: Float = 1.0f,
    val crosshairConfig: CrosshairConfig = CrosshairConfig(),
    val radarSettings: RadarSettings = RadarSettings(),
    val hudLayoutConfig: HudLayoutConfig = HudLayoutConfig.forPreset(HudLayoutPreset.TACTICAL_2_FINGER),
    val savedHudLayouts: List<HudLayoutConfig> = emptyList(),
    val operatorSuitId: String = "op_vanguard",
    val operatorBadge: String = "MYTH",
    // Prompt 13 Audio, Music Import & Haptics
    val audioMixConfig: AudioMixConfig = AudioMixConfig(),
    val hapticsConfig: HapticsConfig = HapticsConfig(),
    // Prompt 15 Power-Saving & Accessibility
    val powerSavingMode: Boolean = false,
    val highContrastHud: Boolean = false,
) {
    fun toScopeCustomization(): ScopeCustomization = ScopeCustomization(
        reticleStyle = reticleStyle,
        reticleColor = reticleColor,
        reticleSize = reticleSize.coerceIn(0.6f, 1.6f),
        scopeSkin = scopeSkin,
        brightness = scopeBrightness.coerceIn(0.4f, 1.4f),
        blurEnabled = scopeBlurEnabled,
    )
}

interface ArmaxSettingsStore {
    suspend fun readSettings(): ArmaxSettings
    suspend fun writeSettings(settings: ArmaxSettings)
    suspend fun readActiveBuild(): BlasterBuild
    suspend fun writeActiveBuild(build: BlasterBuild)

    fun loadSettings(): ArmaxSettings = runBlocking { readSettings() }
    fun saveSettings(settings: ArmaxSettings) = runBlocking { writeSettings(settings) }
    fun loadActiveBuild(): BlasterBuild = runBlocking { readActiveBuild() }
    fun saveActiveBuild(build: BlasterBuild) = runBlocking { writeActiveBuild(build) }
}

/**
 * Persistent offline DataStore Preferences implementation.
 */
class DataStoreArmaxSettingsStore(private val context: Context) : ArmaxSettingsStore {
    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val AUTO_QUALITY = booleanPreferencesKey("auto_quality")
        val QUALITY_PROFILE = stringPreferencesKey("quality_profile")
        val THERMAL_GUARD = booleanPreferencesKey("thermal_guard")
        val REDUCED_FLASH = booleanPreferencesKey("reduced_flash")
        val AR_MODE = stringPreferencesKey("ar_mode")
        val PREFER_ARCORE = booleanPreferencesKey("prefer_arcore")
        val PLAYER_TEAM = stringPreferencesKey("player_team")
        val FRIENDLY_FIRE = booleanPreferencesKey("friendly_fire")
        val COLOR_HEURISTIC = booleanPreferencesKey("color_team_heuristic")
        val HITBOX_SCALE = floatPreferencesKey("hitbox_scale")
        val POSE_MIN_CONF = floatPreferencesKey("pose_min_confidence")
        val SHOW_POSE_OVERLAY = booleanPreferencesKey("show_pose_overlay")
        val POSE_DELEGATE = stringPreferencesKey("pose_delegate")
        val MASTER_VOL = floatPreferencesKey("master_volume")
        val SFX_VOL = floatPreferencesKey("sfx_volume")
        val MUSIC_VOL = floatPreferencesKey("music_volume")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val GYRO_SENS = floatPreferencesKey("gyro_sensitivity")
        val ADS_SENS = floatPreferencesKey("ads_sensitivity")
        val ADS_MODE = stringPreferencesKey("ads_control_mode")
        val SCOPE_BLUR = booleanPreferencesKey("scope_blur_enabled")
        val RETICLE_STYLE = stringPreferencesKey("reticle_style")
        val RETICLE_COLOR = stringPreferencesKey("reticle_color")
        val RETICLE_SIZE = floatPreferencesKey("reticle_size")
        val SCOPE_SKIN = stringPreferencesKey("scope_skin")
        val SCOPE_BRIGHTNESS = floatPreferencesKey("scope_brightness")
        val SCOPE_SENS_JSON = stringPreferencesKey("scope_sensitivities_json")
        val HUD_PRESET = stringPreferencesKey("hud_preset")
        val CALLSIGN = stringPreferencesKey("callsign")
        val SAFETY_ACCEPTED = booleanPreferencesKey("safety_accepted")
        val ACTIVE_BUILD_JSON = stringPreferencesKey("active_build_json")
        val MENU_THEME = stringPreferencesKey("menu_theme")
        val ACCENT_COLOR = stringPreferencesKey("accent_color")
        val FONT_PRESET = stringPreferencesKey("font_preset")
        val CUSTOM_FONT_PATH = stringPreferencesKey("custom_font_path")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val UI_SCALE = floatPreferencesKey("ui_scale")
        val CROSSHAIR_JSON = stringPreferencesKey("crosshair_json")
        val RADAR_JSON = stringPreferencesKey("radar_json")
        val HUD_LAYOUT_JSON = stringPreferencesKey("hud_layout_json")
        val SAVED_HUD_LAYOUTS_JSON = stringPreferencesKey("saved_hud_layouts_json")
        val OPERATOR_SUIT = stringPreferencesKey("operator_suit_id")
        val OPERATOR_BADGE = stringPreferencesKey("operator_badge")
        val AUDIO_MIX_JSON = stringPreferencesKey("audio_mix_json")
        val HAPTICS_CONFIG_JSON = stringPreferencesKey("haptics_config_json")
        val POWER_SAVING = booleanPreferencesKey("power_saving_mode")
        val HIGH_CONTRAST_HUD = booleanPreferencesKey("high_contrast_hud")
    }

    override suspend fun readSettings(): ArmaxSettings = runCatching {
        context.armaxDataStore.data.map { prefs ->
            val profileName = prefs[Keys.QUALITY_PROFILE]
            val presetName = prefs[Keys.HUD_PRESET]
            val arModeName = prefs[Keys.AR_MODE]
            val teamName = prefs[Keys.PLAYER_TEAM]
            val adsModeName = prefs[Keys.ADS_MODE]
            val reticleStyleName = prefs[Keys.RETICLE_STYLE]
            val reticleColorName = prefs[Keys.RETICLE_COLOR]
            val scopeSkinName = prefs[Keys.SCOPE_SKIN]
            val sensMap = prefs[Keys.SCOPE_SENS_JSON]?.takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { json.decodeFromString<Map<String, Float>>(raw) }.getOrNull()
            }?.let { saved ->
                ScopeCatalog.defaultSensitivities() + saved
            } ?: ScopeCatalog.defaultSensitivities()

            val crosshair = prefs[Keys.CROSSHAIR_JSON]?.takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { json.decodeFromString<CrosshairConfig>(raw).clamped() }.getOrNull()
            } ?: CrosshairConfig()
            val radar = prefs[Keys.RADAR_JSON]?.takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { json.decodeFromString<RadarSettings>(raw).clamped() }.getOrNull()
            } ?: RadarSettings()
            val hudLayout = prefs[Keys.HUD_LAYOUT_JSON]?.takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { json.decodeFromString<HudLayoutConfig>(raw) }.getOrNull()
            } ?: HudLayoutConfig.forPreset(HudLayoutPreset.TACTICAL_2_FINGER)
            val savedLayouts = prefs[Keys.SAVED_HUD_LAYOUTS_JSON]?.takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { json.decodeFromString<List<HudLayoutConfig>>(raw) }.getOrNull()
            } ?: emptyList()

            val loadedMaster = prefs[Keys.MASTER_VOL] ?: 0.85f
            val loadedSfx = prefs[Keys.SFX_VOL] ?: 0.90f
            val loadedMusic = prefs[Keys.MUSIC_VOL] ?: 0.45f
            val loadedHaptics = prefs[Keys.HAPTICS] ?: true
            val audioMix = prefs[Keys.AUDIO_MIX_JSON]?.takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { json.decodeFromString<AudioMixConfig>(raw).clamped() }.getOrNull()
            } ?: AudioMixConfig(
                masterVolume = loadedMaster.coerceIn(0f, 1f),
                musicVolume = loadedMusic.coerceIn(0f, 1f),
                sfxVolume = loadedSfx.coerceIn(0f, 1f),
            )
            val hapticsCfg = prefs[Keys.HAPTICS_CONFIG_JSON]?.takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { json.decodeFromString<HapticsConfig>(raw).clamped() }.getOrNull()
            } ?: HapticsConfig(masterEnabled = loadedHaptics)

            ArmaxSettings(
                autoQualityEnabled = prefs[Keys.AUTO_QUALITY] ?: true,
                qualityProfile = QualityProfile.entries.firstOrNull { it.name == profileName } ?: QualityProfile.BALANCED,
                thermalGuardEnabled = prefs[Keys.THERMAL_GUARD] ?: true,
                reducedFlashEnabled = prefs[Keys.REDUCED_FLASH] ?: false,
                arMode = ArMode.entries.firstOrNull { it.name == arModeName } ?: ArMode.AUTO,
                preferArCoreWhenAvailable = prefs[Keys.PREFER_ARCORE] ?: true,
                playerTeam = TeamSide.entries.firstOrNull { it.name == teamName } ?: TeamSide.RED,
                friendlyFireEnabled = prefs[Keys.FRIENDLY_FIRE] ?: false,
                useColorTeamHeuristic = prefs[Keys.COLOR_HEURISTIC] ?: false,
                hitboxScale = prefs[Keys.HITBOX_SCALE] ?: 1.0f,
                poseMinConfidence = prefs[Keys.POSE_MIN_CONF] ?: 0.45f,
                showPoseOverlay = prefs[Keys.SHOW_POSE_OVERLAY] ?: true,
                poseDelegatePreference = prefs[Keys.POSE_DELEGATE] ?: "AUTO",
                masterVolume = audioMix.masterVolume,
                sfxVolume = audioMix.sfxVolume,
                musicVolume = audioMix.musicVolume,
                hapticsEnabled = hapticsCfg.masterEnabled,
                gyroSensitivity = prefs[Keys.GYRO_SENS] ?: 1.0f,
                adsSensitivity = prefs[Keys.ADS_SENS] ?: 0.75f,
                adsControlMode = AdsControlMode.entries.firstOrNull { it.name == adsModeName } ?: AdsControlMode.TAP,
                scopeBlurEnabled = prefs[Keys.SCOPE_BLUR] ?: true,
                reticleStyle = ReticleStyle.entries.firstOrNull { it.name == reticleStyleName },
                reticleColor = ReticleColorPreset.entries.firstOrNull { it.name == reticleColorName } ?: ReticleColorPreset.CYAN,
                reticleSize = (prefs[Keys.RETICLE_SIZE] ?: 1.0f).coerceIn(0.6f, 1.6f),
                scopeSkin = ScopeSkinTheme.entries.firstOrNull { it.name == scopeSkinName } ?: ScopeSkinTheme.TACTICAL_DARK,
                scopeBrightness = (prefs[Keys.SCOPE_BRIGHTNESS] ?: 1.0f).coerceIn(0.4f, 1.4f),
                scopeSensitivities = sensMap,
                hudPreset = HudPreset.entries.firstOrNull { it.name == presetName } ?: HudPreset.TWO_FINGER,
                callsign = prefs[Keys.CALLSIGN]?.take(16)?.ifBlank { "MYTH_OP" } ?: "MYTH_OP",
                safetyAccepted = prefs[Keys.SAFETY_ACCEPTED] ?: false,
                menuTheme = ArmaxMenuTheme.entries.firstOrNull { it.name == prefs[Keys.MENU_THEME] } ?: ArmaxMenuTheme.OBSIDIAN_TACTICAL,
                accentColor = ArmaxAccentColor.entries.firstOrNull { it.name == prefs[Keys.ACCENT_COLOR] } ?: ArmaxAccentColor.CRIMSON,
                fontPreset = ArmaxFontPreset.entries.firstOrNull { it.name == prefs[Keys.FONT_PRESET] } ?: ArmaxFontPreset.TACTICAL_SANS,
                customFontPath = prefs[Keys.CUSTOM_FONT_PATH] ?: "",
                fontScale = (prefs[Keys.FONT_SCALE] ?: 1.0f).coerceIn(0.85f, 1.25f),
                uiScale = (prefs[Keys.UI_SCALE] ?: 1.0f).coerceIn(0.85f, 1.15f),
                crosshairConfig = crosshair,
                radarSettings = radar,
                hudLayoutConfig = hudLayout,
                savedHudLayouts = savedLayouts,
                operatorSuitId = prefs[Keys.OPERATOR_SUIT] ?: "op_vanguard",
                operatorBadge = prefs[Keys.OPERATOR_BADGE] ?: "MYTH",
                audioMixConfig = audioMix,
                hapticsConfig = hapticsCfg,
                powerSavingMode = prefs[Keys.POWER_SAVING] ?: false,
                highContrastHud = prefs[Keys.HIGH_CONTRAST_HUD] ?: false,
            )
        }.first()
    }.onFailure { err ->
        ArmaxLogger.e("DATASTORE", "Failed to read settings, using defaults", err)
    }.getOrDefault(ArmaxSettings())

    override suspend fun writeSettings(settings: ArmaxSettings) {
        runCatching {
            val encodedSens = json.encodeToString(settings.scopeSensitivities)
            val encodedCrosshair = json.encodeToString(settings.crosshairConfig.clamped())
            val encodedRadar = json.encodeToString(settings.radarSettings.clamped())
            val encodedHud = json.encodeToString(settings.hudLayoutConfig)
            val encodedSavedHuds = json.encodeToString(settings.savedHudLayouts.take(6))
            val clampedAudio = settings.audioMixConfig.clamped()
            val clampedHaptics = settings.hapticsConfig.clamped()
            val encodedAudioMix = json.encodeToString(clampedAudio)
            val encodedHaptics = json.encodeToString(clampedHaptics)
            context.armaxDataStore.edit { prefs ->
                prefs[Keys.AUTO_QUALITY] = settings.autoQualityEnabled
                prefs[Keys.QUALITY_PROFILE] = settings.qualityProfile.name
                prefs[Keys.THERMAL_GUARD] = settings.thermalGuardEnabled
                prefs[Keys.REDUCED_FLASH] = settings.reducedFlashEnabled
                prefs[Keys.AR_MODE] = settings.arMode.name
                prefs[Keys.PREFER_ARCORE] = settings.preferArCoreWhenAvailable
                prefs[Keys.PLAYER_TEAM] = settings.playerTeam.name
                prefs[Keys.FRIENDLY_FIRE] = settings.friendlyFireEnabled
                prefs[Keys.COLOR_HEURISTIC] = settings.useColorTeamHeuristic
                prefs[Keys.HITBOX_SCALE] = settings.hitboxScale.coerceIn(0.6f, 1.6f)
                prefs[Keys.POSE_MIN_CONF] = settings.poseMinConfidence.coerceIn(0.25f, 0.85f)
                prefs[Keys.SHOW_POSE_OVERLAY] = settings.showPoseOverlay
                prefs[Keys.POSE_DELEGATE] = settings.poseDelegatePreference
                prefs[Keys.MASTER_VOL] = clampedAudio.masterVolume
                prefs[Keys.SFX_VOL] = clampedAudio.sfxVolume
                prefs[Keys.MUSIC_VOL] = clampedAudio.musicVolume
                prefs[Keys.HAPTICS] = clampedHaptics.masterEnabled
                prefs[Keys.GYRO_SENS] = settings.gyroSensitivity.coerceIn(0.1f, 2.0f)
                prefs[Keys.ADS_SENS] = settings.adsSensitivity.coerceIn(0.1f, 2.0f)
                prefs[Keys.ADS_MODE] = settings.adsControlMode.name
                prefs[Keys.SCOPE_BLUR] = settings.scopeBlurEnabled
                prefs[Keys.RETICLE_STYLE] = settings.reticleStyle?.name ?: "AUTO"
                prefs[Keys.RETICLE_COLOR] = settings.reticleColor.name
                prefs[Keys.RETICLE_SIZE] = settings.reticleSize.coerceIn(0.6f, 1.6f)
                prefs[Keys.SCOPE_SKIN] = settings.scopeSkin.name
                prefs[Keys.SCOPE_BRIGHTNESS] = settings.scopeBrightness.coerceIn(0.4f, 1.4f)
                prefs[Keys.SCOPE_SENS_JSON] = encodedSens
                prefs[Keys.HUD_PRESET] = settings.hudPreset.name
                prefs[Keys.CALLSIGN] = settings.callsign.trim().take(16).ifBlank { "MYTH_OP" }
                prefs[Keys.SAFETY_ACCEPTED] = settings.safetyAccepted
                prefs[Keys.MENU_THEME] = settings.menuTheme.name
                prefs[Keys.ACCENT_COLOR] = settings.accentColor.name
                prefs[Keys.FONT_PRESET] = settings.fontPreset.name
                prefs[Keys.CUSTOM_FONT_PATH] = settings.customFontPath
                prefs[Keys.FONT_SCALE] = settings.fontScale.coerceIn(0.85f, 1.25f)
                prefs[Keys.UI_SCALE] = settings.uiScale.coerceIn(0.85f, 1.15f)
                prefs[Keys.CROSSHAIR_JSON] = encodedCrosshair
                prefs[Keys.RADAR_JSON] = encodedRadar
                prefs[Keys.HUD_LAYOUT_JSON] = encodedHud
                prefs[Keys.SAVED_HUD_LAYOUTS_JSON] = encodedSavedHuds
                prefs[Keys.OPERATOR_SUIT] = settings.operatorSuitId
                prefs[Keys.OPERATOR_BADGE] = settings.operatorBadge
                prefs[Keys.AUDIO_MIX_JSON] = encodedAudioMix
                prefs[Keys.HAPTICS_CONFIG_JSON] = encodedHaptics
                prefs[Keys.POWER_SAVING] = settings.powerSavingMode
                prefs[Keys.HIGH_CONTRAST_HUD] = settings.highContrastHud
            }
        }.onFailure { err ->
            ArmaxLogger.e("DATASTORE", "Failed to persist settings", err)
        }
    }

    override suspend fun readActiveBuild(): BlasterBuild = runCatching {
        val raw = context.armaxDataStore.data.map { it[Keys.ACTIVE_BUILD_JSON] }.first()
        if (raw.isNullOrBlank()) BlasterBuild(WeaponCatalog.weapons.first().id)
        else json.decodeFromString<BlasterBuild>(raw)
    }.getOrDefault(BlasterBuild(WeaponCatalog.weapons.first().id))

    override suspend fun writeActiveBuild(build: BlasterBuild) {
        runCatching {
            val encoded = json.encodeToString(build)
            context.armaxDataStore.edit { prefs -> prefs[Keys.ACTIVE_BUILD_JSON] = encoded }
        }.onFailure { err ->
            ArmaxLogger.e("DATASTORE", "Failed to persist active blaster build", err)
        }
    }
}

class InMemoryArmaxSettingsStore(
    private var settings: ArmaxSettings = ArmaxSettings(),
    private var build: BlasterBuild = BlasterBuild(WeaponCatalog.weapons.first().id),
) : ArmaxSettingsStore {
    override suspend fun readSettings(): ArmaxSettings = settings
    override suspend fun writeSettings(settings: ArmaxSettings) { this.settings = settings }
    override suspend fun readActiveBuild(): BlasterBuild = build
    override suspend fun writeActiveBuild(build: BlasterBuild) { this.build = build }
}
