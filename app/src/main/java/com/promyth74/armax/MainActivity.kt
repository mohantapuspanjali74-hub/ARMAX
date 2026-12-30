package com.promyth74.armax

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.promyth74.armax.core.audio.ArmaxAudioRouterAndFocus
import com.promyth74.armax.core.audio.ArmaxHapticsController
import com.promyth74.armax.core.audio.ArmaxMusicPlayer
import com.promyth74.armax.core.audio.ProceduralSoundPoolEngine
import com.promyth74.armax.core.camera.ArmaxPermissionHelper
import com.promyth74.armax.core.common.AdaptiveQualityAdvisor
import com.promyth74.armax.core.common.ArmaxError
import com.promyth74.armax.core.common.ArmaxIdentity
import com.promyth74.armax.core.common.ArmaxLogger
import com.promyth74.armax.core.common.ArmaxRoute
import com.promyth74.armax.core.common.AssetCategory
import com.promyth74.armax.core.common.AudioEventSlot
import com.promyth74.armax.core.common.CustomMusicSlotConfig
import com.promyth74.armax.core.common.CustomSfxSlotConfig
import com.promyth74.armax.core.common.GameMode
import com.promyth74.armax.core.common.HapticEvent
import com.promyth74.armax.core.common.MusicSlot
import com.promyth74.armax.core.data.ArmaxSettings
import com.promyth74.armax.core.data.AssetImportResult
import com.promyth74.armax.core.data.MatchHistoryRecord
import com.promyth74.armax.core.data.PlayerProfileRecord
import com.promyth74.armax.core.game.BlasterBuild
import com.promyth74.armax.core.game.WeaponCatalog
import com.promyth74.armax.core.theme.ArmaxColors
import com.promyth74.armax.core.theme.ArmaxTheme
import com.promyth74.armax.core.theme.TacticalTopoBackground
import com.promyth74.armax.feature.blaster.BlasterBuilderScreen
import com.promyth74.armax.feature.blaster.SavedBuildEntry
import com.promyth74.armax.feature.hud.TacticalHudPreviewScreen
import com.promyth74.armax.feature.lobby.GameModesScreen
import com.promyth74.armax.feature.lobby.LanLobbyPlaceholderScreen
import com.promyth74.armax.feature.lobby.LoadingScreen
import com.promyth74.armax.feature.lobby.LobbyScreen
import com.promyth74.armax.feature.lobby.ProfileScreen
import com.promyth74.armax.feature.lobby.SplashScreen
import com.promyth74.armax.feature.settings.SettingsScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private lateinit var container: ArmaxAppContainer
    private lateinit var musicPlayer: ArmaxMusicPlayer
    private lateinit var audioRouter: ArmaxAudioRouterAndFocus
    private lateinit var appSfxEngine: ProceduralSoundPoolEngine
    private lateinit var appHaptics: ArmaxHapticsController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableImmersiveLandscape()
        container = (application as ArmaxApplication).container
        appSfxEngine = ProceduralSoundPoolEngine()
        appHaptics = ArmaxHapticsController(this)
        musicPlayer = ArmaxMusicPlayer { msg ->
            ArmaxLogger.w("MUSIC", msg)
        }
        audioRouter = ArmaxAudioRouterAndFocus(this) { hasFocus, ducked ->
            musicPlayer.onAudioFocusChanged(hasFocus, ducked)
        }
        audioRouter.requestFocus()
        ArmaxLogger.i("LIFECYCLE", "MainActivity onCreate")

        setContent {
            ArmaxAppShell(
                container = container,
                musicPlayer = musicPlayer,
                audioRouter = audioRouter,
                appSfxEngine = appSfxEngine,
                appHaptics = appHaptics,
                onExitApp = { finishAffinity() },
                onOpenAppSettings = {
                    runCatching {
                        startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", packageName, null)
                            },
                        )
                    }
                },
                registerBackHandler = { handler ->
                    onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
                        override fun handleOnBackPressed() {
                            handler()
                        }
                    })
                },
            )
        }
    }

    override fun onResume() {
        super.onResume()
        enableImmersiveLandscape()
        container.hardwareMonitor.startMonitoring()
        audioRouter.requestFocus()
        musicPlayer.onHostResume()
        ArmaxLogger.d("LIFECYCLE", "MainActivity onResume (hardware monitor + audio active)")
    }

    override fun onPause() {
        container.hardwareMonitor.stopMonitoring()
        musicPlayer.onHostPause()
        ArmaxLogger.d("LIFECYCLE", "MainActivity onPause (hardware monitor + music paused)")
        super.onPause()
    }

    override fun onDestroy() {
        musicPlayer.release()
        audioRouter.release()
        appSfxEngine.release()
        super.onDestroy()
    }

    private fun enableImmersiveLandscape() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}

@Composable
private fun ArmaxAppShell(
    container: ArmaxAppContainer,
    musicPlayer: ArmaxMusicPlayer,
    audioRouter: ArmaxAudioRouterAndFocus,
    appSfxEngine: ProceduralSoundPoolEngine,
    appHaptics: ArmaxHapticsController,
    onExitApp: () -> Unit,
    onOpenAppSettings: () -> Unit,
    registerBackHandler: (() -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val deviceProfile by container.hardwareMonitor.profile.collectAsState()
    val audioRouteLabel by audioRouter.outputRouteLabel.collectAsState()

    val backStack = remember { mutableStateListOf<ArmaxRoute>(ArmaxRoute.Splash) }
    val currentRoute = backStack.lastOrNull() ?: ArmaxRoute.MainMenu

    var selectedMode by remember { mutableStateOf(GameMode.SOLO_OPS) }
    var selectedMatchRules by remember { mutableStateOf(com.promyth74.armax.core.game.CustomMatchRules.defaultsFor(GameMode.SOLO_OPS)) }
    var settings by remember { mutableStateOf(ArmaxSettings()) }
    var activeBuild by remember { mutableStateOf(BlasterBuild(WeaponCatalog.weapons.first().id)) }
    var savedLoadouts by remember { mutableStateOf<List<SavedBuildEntry>>(emptyList()) }
    var playerProfile by remember { mutableStateOf(PlayerProfileRecord()) }
    var recentMatches by remember { mutableStateOf<List<MatchHistoryRecord>>(emptyList()) }
    var survivalStats by remember { mutableStateOf(com.promyth74.armax.core.data.SurvivalStatsRecord()) }
    var wallet by remember { mutableStateOf(com.promyth74.armax.core.data.WalletBalanceRecord()) }
    var transactions by remember { mutableStateOf<List<com.promyth74.armax.core.data.WalletTransactionRecord>>(emptyList()) }
    var ownedUnlocks by remember { mutableStateOf<Set<String>>(emptySet()) }
    var claimedRewards by remember { mutableStateOf<Set<String>>(emptySet()) }
    var friends by remember { mutableStateOf<List<com.promyth74.armax.core.data.FriendRecord>>(emptyList()) }
    var economyMeta by remember { mutableStateOf(com.promyth74.armax.core.data.EconomyMetaRecord()) }
    var crateBalances by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var weaponMastery by remember { mutableStateOf<List<com.promyth74.armax.core.data.WeaponMasteryRecord>>(emptyList()) }
    var bundledAssetCount by remember { mutableIntStateOf(0) }
    var customAssetCount by remember { mutableIntStateOf(0) }
    var customAssetsKb by remember { mutableLongStateOf(0L) }
    var catalogueCounts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var pendingMusicSlot by remember { mutableStateOf<MusicSlot?>(null) }
    var pendingSfxSlot by remember { mutableStateOf<AudioEventSlot?>(null) }
    var backupStatus by remember { mutableStateOf("") }

    fun loadSavedBuildsSync(): List<SavedBuildEntry> =
        container.database.listLoadoutPresets().map { rec ->
            SavedBuildEntry(rec.id, rec.name, rec.frameId, rec.build, rec.isActive)
        }

    fun refreshEconomySync() {
        playerProfile = container.database.getOrCreateProfile()
        survivalStats = container.database.getSurvivalStats()
        wallet = container.database.getWalletBalance()
        transactions = container.database.recentTransactions(25)
        ownedUnlocks = container.database.listOwnedUnlocks()
        claimedRewards = container.database.listClaimedRewards()
        friends = container.database.listFriends()
        economyMeta = container.database.getEconomyMeta()
        crateBalances = container.database.listCrateBalances()
        weaponMastery = container.database.listWeaponMastery()
    }

    var loadingProgress by remember { mutableFloatStateOf(0f) }
    var loadingStatus by remember { mutableStateOf("Starting...") }
    var showExitDialog by remember { mutableStateOf(false) }
    var activeError by remember { mutableStateOf<ArmaxError?>(null) }
    var hasLanPermission by remember { mutableStateOf(ArmaxPermissionHelper.hasLanPermissions(context)) }

    // Route-driven offline custom music switching & live volume syncing
    LaunchedEffect(currentRoute, settings.audioMixConfig, selectedMode) {
        val targetSlot = when (currentRoute) {
            ArmaxRoute.MainMenu -> MusicSlot.MAIN_MENU
            is ArmaxRoute.LanLobby, ArmaxRoute.PreMatchWaiting, ArmaxRoute.MatchLoading -> MusicSlot.LOBBY
            ArmaxRoute.HudPreview -> MusicSlot.MATCH_BGM
            else -> null
        }
        if (targetSlot != null) {
            musicPlayer.playSlot(targetSlot, settings.audioMixConfig, selectedMode)
        } else if (musicPlayer.activeSlot != null) {
            musicPlayer.updateVolume(musicPlayer.activeSlot!!, settings.audioMixConfig, selectedMode)
        }
    }

    fun navigate(route: ArmaxRoute, replaceTop: Boolean = false) {
        if (replaceTop && backStack.isNotEmpty()) {
            backStack[backStack.lastIndex] = route
        } else if (backStack.lastOrNull() != route) {
            backStack.add(route)
        }
    }

    fun navigateBack() {
        when (currentRoute) {
            ArmaxRoute.Splash, ArmaxRoute.Loading, ArmaxRoute.MainMenu -> showExitDialog = true
            else -> if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) else showExitDialog = true
        }
    }

    LaunchedEffect(Unit) {
        registerBackHandler { navigateBack() }
    }

    // On-demand Camera permission (requested ONLY when user opens HUD preview)
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val granted = result.values.all { it }
        if (granted) {
            ArmaxLogger.i("PERM", "Camera permission granted on demand")
        } else {
            ArmaxLogger.w("PERM", "Camera permission denied by user")
            activeError = ArmaxError.CameraPermissionDenied
        }
        navigate(ArmaxRoute.HudPreview)
    }

    // On-demand Nearby LAN permission (requested ONLY inside LAN Lobby screen)
    val lanPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        hasLanPermission = result.values.all { it }
        ArmaxLogger.i("PERM", "Nearby LAN permission granted=$hasLanPermission")
    }

    // Dedicated SAF audio picker for Custom Music (5 slots) and Custom SFX (18 slots)
    val safAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val musicTarget = pendingMusicSlot
        val sfxTarget = pendingSfxSlot
        pendingMusicSlot = null
        pendingSfxSlot = null
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) { container.assetManager.importFromSafUri(uri, "audio") }
            when (res) {
                is AssetImportResult.Success -> {
                    if (res.category != AssetCategory.AUDIO) {
                        activeError = ArmaxError.AssetLoadFailed(res.displayName, "Please select an MP3, WAV, OGG, or FLAC audio file.")
                        return@launch
                    }
                    withContext(Dispatchers.IO) {
                        container.database.recordCustomAsset(res.category.name, res.displayName, res.localFile.absolutePath, res.sizeBytes)
                        customAssetCount = container.database.customAssetCount()
                        customAssetsKb = container.assetManager.customAssetsBytes() / 1024L
                        catalogueCounts = container.assetManager.buildCatalogue().countsByCategory
                    }
                    if (musicTarget != null) {
                        val cur = settings.audioMixConfig.musicConfig(musicTarget)
                        val updatedMap = settings.audioMixConfig.customMusicSlots.toMutableMap().apply {
                            put(
                                musicTarget.name,
                                CustomMusicSlotConfig(
                                    localPath = res.localFile.absolutePath,
                                    displayName = res.displayName,
                                    volume = cur.volume,
                                    loop = cur.loop,
                                ),
                            )
                        }
                        val next = settings.copy(audioMixConfig = settings.audioMixConfig.copy(customMusicSlots = updatedMap))
                        settings = next
                        withContext(Dispatchers.IO) { container.settingsStore.writeSettings(next) }
                        musicPlayer.playSlot(musicTarget, next.audioMixConfig, selectedMode, isPreview = true)
                    } else if (sfxTarget != null) {
                        val cur = settings.audioMixConfig.sfxConfig(sfxTarget)
                        val updatedMap = settings.audioMixConfig.customSfxSlots.toMutableMap().apply {
                            put(
                                sfxTarget.name,
                                CustomSfxSlotConfig(
                                    localPath = res.localFile.absolutePath,
                                    displayName = res.displayName,
                                    volume = cur.volume,
                                ),
                            )
                        }
                        val next = settings.copy(audioMixConfig = settings.audioMixConfig.copy(customSfxSlots = updatedMap))
                        settings = next
                        appSfxEngine.clearFailedCache(res.localFile.absolutePath)
                        withContext(Dispatchers.IO) { container.settingsStore.writeSettings(next) }
                        appSfxEngine.playEvent(sfxTarget, next.audioMixConfig, selectedMode)
                    }
                }
                is AssetImportResult.Failure -> activeError = res.error
            }
        }
    }

    // Modern SAF document picker (zero legacy storage permission)
    val safPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) {
            activeError = ArmaxError.StorageAccessDenied
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            when (val res = withContext(Dispatchers.IO) { container.assetManager.importFromSafUri(uri, "imported") }) {
                is AssetImportResult.Success -> {
                    withContext(Dispatchers.IO) {
                        container.database.recordCustomAsset(res.category.name, res.displayName, res.localFile.absolutePath, res.sizeBytes)
                        customAssetCount = container.database.customAssetCount()
                        customAssetsKb = container.assetManager.customAssetsBytes() / 1024L
                        catalogueCounts = container.assetManager.buildCatalogue().countsByCategory
                        if (res.category == AssetCategory.FONT &&
                            com.promyth74.armax.core.data.EconomyValidator.isSafeFontPath(res.localFile.absolutePath)
                        ) {
                            val updated = settings.copy(
                                fontPreset = com.promyth74.armax.core.common.ArmaxFontPreset.CUSTOM_IMPORTED,
                                customFontPath = res.localFile.absolutePath,
                            )
                            settings = updated
                            container.settingsStore.writeSettings(updated)
                        }
                    }
                }
                is AssetImportResult.Failure -> activeError = res.error
            }
        }
    }

    fun openHudWithOptionalCamera() {
        if (ArmaxPermissionHelper.hasCameraPermission(context)) {
            navigate(ArmaxRoute.MatchLoading)
        } else {
            cameraPermissionLauncher.launch(ArmaxPermissionHelper.cameraPermissions())
        }
    }

    // Real asynchronous initialization inside LoadingScreen
    if (currentRoute == ArmaxRoute.Loading) {
        LaunchedEffect(Unit) {
            loadingStatus = "Loading offline settings..."
            loadingProgress = 0.2f
            settings = withContext(Dispatchers.IO) { container.settingsStore.readSettings() }
            activeBuild = withContext(Dispatchers.IO) { container.settingsStore.readActiveBuild() }
            delay(160)

            loadingStatus = "Opening local SQLite database..."
            loadingProgress = 0.45f
            withContext(Dispatchers.IO) {
                refreshEconomySync()
                recentMatches = container.database.recentMatches(8)
                customAssetCount = container.database.customAssetCount()
                savedLoadouts = loadSavedBuildsSync()
            }
            delay(160)

            loadingStatus = "Cataloguing CC0 models, attachments & shaders..."
            loadingProgress = 0.72f
            withContext(Dispatchers.IO) {
                val cat = container.assetManager.buildCatalogue()
                bundledAssetCount = cat.bundledCount
                catalogueCounts = cat.countsByCategory
                customAssetsKb = container.assetManager.customAssetsBytes() / 1024L
            }
            delay(160)

            loadingStatus = "Probing hardware, sensors & thermal guard..."
            loadingProgress = 0.94f
            val hw = container.hardwareMonitor.refresh()
            val rec = AdaptiveQualityAdvisor.recommend(
                hw,
                requestedOverride = if (settings.autoQualityEnabled) null else settings.qualityProfile,
                thermalGuardEnabled = settings.thermalGuardEnabled,
            )
            ArmaxLogger.i("BOOT", "Adaptive profile=${rec.profile.label} (${rec.reason})")
            if (!hw.gpu.supportsGles30) activeError = ArmaxError.UnsupportedGraphics
            loadingProgress = 1.0f
            loadingStatus = "Ready."
            delay(260)
            navigate(ArmaxRoute.MainMenu, replaceTop = true)
        }
    }

    val effectiveQuality = if (settings.powerSavingMode) {
        com.promyth74.armax.core.common.QualityProfile.LOW
    } else {
        AdaptiveQualityAdvisor.recommend(
            device = deviceProfile,
            requestedOverride = if (settings.autoQualityEnabled) null else settings.qualityProfile,
            thermalGuardEnabled = settings.thermalGuardEnabled,
        ).profile
    }

    val (effectiveStats, activeScope) = WeaponCatalog.computeEffectiveStats(activeBuild)
    val weaponName = WeaponCatalog.weaponById(activeBuild.frameId).name

    ArmaxTheme(
        menuTheme = settings.menuTheme,
        accentColor = settings.accentColor,
        fontPreset = settings.fontPreset,
        customFontPath = settings.customFontPath,
        fontScale = settings.fontScale,
        uiScale = settings.uiScale,
    ) {

    when (currentRoute) {
        ArmaxRoute.Splash -> SplashScreen(onFinished = { navigate(ArmaxRoute.Loading, replaceTop = true) })
        ArmaxRoute.Loading -> LoadingScreen(
            progress = loadingProgress,
            statusMessage = loadingStatus,
            warnings = deviceProfile.capabilityWarnings(),
        )
        ArmaxRoute.MatchLoading -> com.promyth74.armax.feature.hud.MatchLoadingScreen(
            mode = selectedMode,
            rules = selectedMatchRules,
            weaponName = weaponName,
            onLoaded = { navigate(ArmaxRoute.PreMatchWaiting, replaceTop = true) },
        )
        ArmaxRoute.PreMatchWaiting -> com.promyth74.armax.feature.hud.PreMatchWaitingScreen(
            mode = selectedMode,
            rules = selectedMatchRules,
            callsign = playerProfile.callsign,
            weaponName = weaponName,
            onDeployNow = { navigate(ArmaxRoute.HudPreview, replaceTop = true) },
            onEditHud = { navigate(ArmaxRoute.HudEditor) },
            onCancel = { navigateBack() },
        )
        ArmaxRoute.HudEditor -> com.promyth74.armax.feature.hud.HudEditorScreen(
            initialLayout = settings.hudLayoutConfig,
            savedLayouts = settings.savedHudLayouts,
            onApplyLayout = { nextLayout ->
                val updated = settings.copy(hudLayoutConfig = nextLayout)
                settings = updated
                scope.launch(Dispatchers.IO) { container.settingsStore.writeSettings(updated) }
            },
            onSaveNamedLayout = { named ->
                val updatedList = (listOf(named) + settings.savedHudLayouts.filterNot { it.name.equals(named.name, ignoreCase = true) }).take(6)
                val updated = settings.copy(hudLayoutConfig = named, savedHudLayouts = updatedList)
                settings = updated
                scope.launch(Dispatchers.IO) { container.settingsStore.writeSettings(updated) }
            },
            onBack = { navigateBack() },
        )
        ArmaxRoute.HudPreview -> com.promyth74.armax.feature.hud.UniversalArCombatScreen(
            weaponName = weaponName,
            weaponStats = effectiveStats,
            scopeTier = activeScope,
            arMode = settings.arMode,
            qualityProfile = effectiveQuality,
            deviceProfile = deviceProfile,
            playerTeam = settings.playerTeam,
            friendlyFireEnabled = settings.friendlyFireEnabled,
            useColorTeamHeuristic = settings.useColorTeamHeuristic,
            hitboxScale = settings.hitboxScale,
            poseMinConfidence = settings.poseMinConfidence,
            showPoseOverlay = settings.showPoseOverlay,
            poseDelegatePreference = settings.poseDelegatePreference,
            reducedFlashEnabled = settings.reducedFlashEnabled,
            hapticsEnabled = settings.hapticsEnabled,
            onExit = { navigateBack() },
            blasterBuild = activeBuild,
            sfxVolume = (settings.sfxVolume * settings.masterVolume).coerceIn(0f, 1f),
            adsControlMode = settings.adsControlMode,
            scopeCustomization = settings.toScopeCustomization(),
            adsSensitivity = settings.adsSensitivity,
            gyroSensitivity = settings.gyroSensitivity,
            scopeSensitivities = settings.scopeSensitivities,
            gameMode = selectedMode,
            matchRules = selectedMatchRules,
            playerCallsign = playerProfile.callsign,
            crosshairConfig = settings.crosshairConfig,
            radarSettings = settings.radarSettings,
            hudLayout = settings.hudLayoutConfig,
            onOpenHudEditor = { navigate(ArmaxRoute.HudEditor) },
            onOpenSettings = { navigate(ArmaxRoute.Settings) },
            audioMixConfig = settings.audioMixConfig,
            hapticsConfig = settings.hapticsConfig,
            onMatchCompleted = { outcome, scoreVal, killsVal, deathsVal, durationSec, xp ->
                val isWin = outcome.contains("VICTORY", ignoreCase = true) || outcome.contains("WIN", ignoreCase = true) || outcome.contains("#1")
                musicPlayer.playSlot(if (isWin) MusicSlot.VICTORY else MusicSlot.DEFEAT, settings.audioMixConfig, selectedMode)
                scope.launch(Dispatchers.IO) {
                    container.database.recordMatch(
                        MatchHistoryRecord(
                            modeCode = selectedMode.code,
                            outcome = outcome,
                            score = scoreVal,
                            kills = killsVal,
                            deaths = deathsVal,
                            durationSec = durationSec,
                        ),
                        xpEarned = xp.toLong(),
                    )
                    val coinsEarned = (scoreVal / 4 + 35 + if (isWin) 80 else 0).coerceAtLeast(25)
                    val diamondsEarned = if (isWin) 15 else 5
                    val tokensEarned = (killsVal * 2 + if (isWin) 10 else 4).coerceAtLeast(4)
                    container.database.applyWalletDelta3("Match: ${selectedMode.title}", coinsEarned, diamondsEarned, tokensEarned)
                    container.database.recordWeaponMatchMastery(
                        weaponId = activeBuild.frameId,
                        killsDelta = killsVal,
                        xpDelta = (xp.toLong() / 2L + killsVal * 20L).coerceAtLeast(25L),
                    )
                    refreshEconomySync()
                    recentMatches = container.database.recentMatches(8)
                }
            },
            onSurvivalStatsRecorded = { medsUsed, revives, recalls, cratesLooted ->
                scope.launch(Dispatchers.IO) {
                    container.database.recordSurvivalStats(
                        medsUsedDelta = medsUsed,
                        revivesDelta = revives,
                        recallsDelta = recalls,
                        cratesLootedDelta = cratesLooted,
                    )
                    survivalStats = container.database.getSurvivalStats()
                }
            },
        )
        else -> {
            TacticalTopoBackground {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Shared Tactical Top Navigation Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ArmaxColors.Carbon.copy(alpha = 0.92f))
                            .padding(horizontal = 20.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = ArmaxIdentity.APP_NAME,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 2.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(ArmaxColors.Crimson)
                                    .clickable { navigate(ArmaxRoute.MainMenu, replaceTop = true) }
                                    .padding(horizontal = 9.dp, vertical = 3.dp),
                            )
                            listOf(
                                ArmaxRoute.MainMenu,
                                ArmaxRoute.GameModes,
                                ArmaxRoute.Blaster,
                                ArmaxRoute.Profile,
                                ArmaxRoute.Settings,
                            ).forEach { nav ->
                                val active = nav == currentRoute
                                Text(
                                    text = nav.label,
                                    color = if (active) ArmaxColors.Amber else ArmaxColors.TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(if (active) ArmaxColors.SurfaceElevated else Color.Transparent)
                                        .border(
                                            width = 1.dp,
                                            color = if (active) ArmaxColors.Amber.copy(alpha = 0.45f) else Color.Transparent,
                                            shape = RoundedCornerShape(3.dp),
                                        )
                                        .clickable { navigate(nav) }
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                        Text(
                            text = "${ArmaxIdentity.DEVELOPER}  •  ${playerProfile.callsign}  •  ${effectiveQuality.label}",
                            color = ArmaxColors.TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        when (val route = currentRoute) {
                            ArmaxRoute.MainMenu -> LobbyScreen(
                                selectedMode = selectedMode,
                                onSelectMode = {
                                    selectedMode = it
                                    selectedMatchRules = com.promyth74.armax.core.game.CustomMatchRules.defaultsFor(it)
                                },
                                activeWeaponName = weaponName,
                                activeQuality = effectiveQuality,
                                playerProfile = playerProfile,
                                deviceProfile = deviceProfile,
                                bundledAssetCount = bundledAssetCount,
                                onOpenModes = { navigate(ArmaxRoute.GameModes) },
                                onOpenBlaster = { navigate(ArmaxRoute.Blaster) },
                                onOpenProfile = { navigate(ArmaxRoute.Profile) },
                                onDeployPreview = { openHudWithOptionalCamera() },
                                onRequestExit = { showExitDialog = true },
                                wallet = wallet,
                                onOpenFriends = { navigate(ArmaxRoute.Friends) },
                                onOpenInventory = { navigate(ArmaxRoute.InventoryVault) },
                                onOpenWeaponCollection = { navigate(ArmaxRoute.WeaponCollection) },
                                onOpenSkins = { navigate(ArmaxRoute.SkinCollection) },
                                onOpenScopes = { navigate(ArmaxRoute.ScopeCustom) },
                                onOpenOperator = { navigate(ArmaxRoute.CharacterCustom) },
                                onOpenStore = { navigate(ArmaxRoute.Store) },
                                onOpenWallet = { navigate(ArmaxRoute.Wallet) },
                                onOpenMissions = { navigate(ArmaxRoute.Missions) },
                                onOpenRewards = { navigate(ArmaxRoute.Rewards) },
                                onOpenBattlePass = { navigate(ArmaxRoute.BattlePass) },
                                onOpenHudEditor = { navigate(ArmaxRoute.HudEditor) },
                            )
                            ArmaxRoute.GameModes -> GameModesScreen(
                                selectedMode = selectedMode,
                                onSelectMode = {
                                    selectedMode = it
                                    selectedMatchRules = com.promyth74.armax.core.game.CustomMatchRules.defaultsFor(it)
                                },
                                onLaunchSoloPreview = {
                                    selectedMode = it
                                    selectedMatchRules = com.promyth74.armax.core.game.CustomMatchRules.defaultsFor(it)
                                    openHudWithOptionalCamera()
                                },
                                onOpenLanLobby = {
                                    selectedMode = it
                                    navigate(ArmaxRoute.LanLobby(it))
                                },
                                onBack = { navigateBack() },
                                onLaunchWithRules = { mode, customRules ->
                                    selectedMode = mode
                                    selectedMatchRules = customRules
                                    openHudWithOptionalCamera()
                                },
                            )
                            ArmaxRoute.Blaster -> BlasterBuilderScreen(
                                build = activeBuild,
                                qualityProfile = effectiveQuality,
                                savedBuilds = savedLoadouts,
                                onUpdateBuild = { next ->
                                    activeBuild = next
                                    scope.launch(Dispatchers.IO) { container.settingsStore.writeActiveBuild(next) }
                                },
                                onSaveNewBuild = { name, buildToSave ->
                                    activeBuild = buildToSave
                                    scope.launch(Dispatchers.IO) {
                                        container.database.saveLoadoutPreset(name, buildToSave, setActive = true)
                                        container.settingsStore.writeActiveBuild(buildToSave)
                                        savedLoadouts = loadSavedBuildsSync()
                                    }
                                },
                                onRenameBuild = { id, newName ->
                                    scope.launch(Dispatchers.IO) {
                                        container.database.renameLoadoutPreset(id, newName)
                                        savedLoadouts = loadSavedBuildsSync()
                                    }
                                },
                                onDeleteBuild = { id ->
                                    scope.launch(Dispatchers.IO) {
                                        container.database.deleteLoadoutPreset(id)
                                        savedLoadouts = loadSavedBuildsSync()
                                    }
                                },
                                onDuplicateBuild = { id ->
                                    scope.launch(Dispatchers.IO) {
                                        container.database.duplicateLoadoutPreset(id)
                                        savedLoadouts = loadSavedBuildsSync()
                                    }
                                },
                                onEquipSavedBuild = { entry ->
                                    activeBuild = entry.build
                                    scope.launch(Dispatchers.IO) {
                                        container.database.setActiveLoadoutPreset(entry.id)
                                        container.settingsStore.writeActiveBuild(entry.build)
                                        savedLoadouts = loadSavedBuildsSync()
                                    }
                                },
                                onShareBuildCode = { title, code ->
                                    runCatching {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("ARMAX Build", code))
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, "ARMAX Blaster Build: $title")
                                            putExtra(Intent.EXTRA_TEXT, code)
                                        }
                                        context.startActivity(Intent.createChooser(share, "Share ARMAX Build"))
                                    }.onFailure { err ->
                                        ArmaxLogger.w("SHARE", "Build share intent unavailable: ${err.message}")
                                    }
                                },
                                onLaunchArPreview = { openHudWithOptionalCamera() },
                            )
                            ArmaxRoute.Profile -> ProfileScreen(
                                profile = playerProfile,
                                recentMatches = recentMatches,
                                deviceProfile = deviceProfile,
                                logs = ArmaxLogger.recentEntries(30),
                                customAssetCount = customAssetCount,
                                onSaveCallsign = { name ->
                                    scope.launch {
                                        playerProfile = withContext(Dispatchers.IO) { container.database.updateCallsign(name) }
                                        settings = settings.copy(callsign = playerProfile.callsign)
                                        withContext(Dispatchers.IO) { container.settingsStore.writeSettings(settings) }
                                    }
                                },
                                onBack = { navigateBack() },
                            )
                            ArmaxRoute.Settings -> SettingsScreen(
                                settings = settings,
                                deviceProfile = deviceProfile,
                                bundledAssetCount = bundledAssetCount,
                                customAssetCount = customAssetCount,
                                customAssetsKb = customAssetsKb,
                                onUpdateSettings = { next ->
                                    settings = next
                                    scope.launch(Dispatchers.IO) { container.settingsStore.writeSettings(next) }
                                },
                                onResetDefaults = {
                                    musicPlayer.stop()
                                    val fresh = ArmaxSettings(callsign = playerProfile.callsign)
                                    settings = fresh
                                    scope.launch(Dispatchers.IO) { container.settingsStore.writeSettings(fresh) }
                                },
                                onImportCustomAsset = {
                                    runCatching { safPicker.launch(arrayOf("*/*")) }
                                        .onFailure { activeError = ArmaxError.StorageAccessDenied }
                                },
                                catalogueCounts = catalogueCounts,
                                onOpenHudEditor = { navigate(ArmaxRoute.HudEditor) },
                                onOpenScopeCustom = { navigate(ArmaxRoute.ScopeCustom) },
                                onImportCustomFont = {
                                    runCatching { safPicker.launch(arrayOf("*/*")) }
                                        .onFailure { activeError = ArmaxError.StorageAccessDenied }
                                },
                                audioOutputRouteLabel = audioRouteLabel,
                                hasVibrator = appHaptics.hasVibrator,
                                hasAmplitudeControl = appHaptics.hasAmplitudeControl,
                                onImportMusicSlot = { slot ->
                                    pendingMusicSlot = slot
                                    pendingSfxSlot = null
                                    runCatching { safAudioPicker.launch(arrayOf("audio/*", "*/*")) }
                                        .onFailure { activeError = ArmaxError.StorageAccessDenied }
                                },
                                onPreviewMusic = { slot ->
                                    musicPlayer.playSlot(slot, settings.audioMixConfig, selectedMode, isPreview = true)
                                },
                                onPauseMusic = { musicPlayer.pause(manual = true) },
                                onImportSfxSlot = { slot ->
                                    pendingSfxSlot = slot
                                    pendingMusicSlot = null
                                    runCatching { safAudioPicker.launch(arrayOf("audio/*", "*/*")) }
                                        .onFailure { activeError = ArmaxError.StorageAccessDenied }
                                },
                                onPreviewSfx = { slot ->
                                    appSfxEngine.playEvent(slot, settings.audioMixConfig, selectedMode)
                                },
                                onTestHaptic = { ev ->
                                    appHaptics.pulseEvent(ev, settings.hapticsConfig)
                                },
                                backupStatus = backupStatus,
                                onExportBackup = {
                                    scope.launch(Dispatchers.IO) {
                                        runCatching {
                                            val dir = java.io.File(context.filesDir, "backups").apply { mkdirs() }
                                            val out = java.io.File(dir, "armax_backup.json")
                                            val payload = container.database.exportBackupJson()
                                            out.writeText(payload)
                                            backupStatus = "Saved verified backup (${payload.length} B) to ${out.name}"
                                        }.onFailure { err ->
                                            backupStatus = "Backup failed: ${err.message}"
                                        }
                                    }
                                },
                                onRestoreBackup = {
                                    scope.launch(Dispatchers.IO) {
                                        val src = java.io.File(context.filesDir, "backups/armax_backup.json")
                                        if (!src.exists()) {
                                            backupStatus = "No local backup found yet. Export first."
                                        } else {
                                            val ok = container.database.restoreBackupJson(src.readText())
                                            if (ok) {
                                                refreshEconomySync()
                                                backupStatus = "Restored verified backup successfully!"
                                            } else {
                                                backupStatus = "Restore rejected: checksum mismatch or corrupt backup."
                                            }
                                        }
                                    }
                                },
                            )
                            is ArmaxRoute.SettingsSection -> SettingsScreen(
                                settings = settings,
                                deviceProfile = deviceProfile,
                                bundledAssetCount = bundledAssetCount,
                                customAssetCount = customAssetCount,
                                customAssetsKb = customAssetsKb,
                                onUpdateSettings = { next ->
                                    settings = next
                                    scope.launch(Dispatchers.IO) { container.settingsStore.writeSettings(next) }
                                },
                                onResetDefaults = {
                                    musicPlayer.stop()
                                    val fresh = ArmaxSettings(callsign = playerProfile.callsign)
                                    settings = fresh
                                    scope.launch(Dispatchers.IO) { container.settingsStore.writeSettings(fresh) }
                                },
                                onImportCustomAsset = {
                                    runCatching { safPicker.launch(arrayOf("*/*")) }
                                        .onFailure { activeError = ArmaxError.StorageAccessDenied }
                                },
                                catalogueCounts = catalogueCounts,
                                initialTabName = route.sectionName,
                                onOpenHudEditor = { navigate(ArmaxRoute.HudEditor) },
                                onOpenScopeCustom = { navigate(ArmaxRoute.ScopeCustom) },
                                onImportCustomFont = {
                                    runCatching { safPicker.launch(arrayOf("*/*")) }
                                        .onFailure { activeError = ArmaxError.StorageAccessDenied }
                                },
                                audioOutputRouteLabel = audioRouteLabel,
                                hasVibrator = appHaptics.hasVibrator,
                                hasAmplitudeControl = appHaptics.hasAmplitudeControl,
                                onImportMusicSlot = { slot ->
                                    pendingMusicSlot = slot
                                    pendingSfxSlot = null
                                    runCatching { safAudioPicker.launch(arrayOf("audio/*", "*/*")) }
                                        .onFailure { activeError = ArmaxError.StorageAccessDenied }
                                },
                                onPreviewMusic = { slot ->
                                    musicPlayer.playSlot(slot, settings.audioMixConfig, selectedMode, isPreview = true)
                                },
                                onPauseMusic = { musicPlayer.pause(manual = true) },
                                onImportSfxSlot = { slot ->
                                    pendingSfxSlot = slot
                                    pendingMusicSlot = null
                                    runCatching { safAudioPicker.launch(arrayOf("audio/*", "*/*")) }
                                        .onFailure { activeError = ArmaxError.StorageAccessDenied }
                                },
                                onPreviewSfx = { slot ->
                                    appSfxEngine.playEvent(slot, settings.audioMixConfig, selectedMode)
                                },
                                onTestHaptic = { ev ->
                                    appHaptics.pulseEvent(ev, settings.hapticsConfig)
                                },
                                backupStatus = backupStatus,
                                onExportBackup = {
                                    scope.launch(Dispatchers.IO) {
                                        runCatching {
                                            val dir = java.io.File(context.filesDir, "backups").apply { mkdirs() }
                                            val out = java.io.File(dir, "armax_backup.json")
                                            val payload = container.database.exportBackupJson()
                                            out.writeText(payload)
                                            backupStatus = "Saved verified backup (${payload.length} B) to ${out.name}"
                                        }.onFailure { err ->
                                            backupStatus = "Backup failed: ${err.message}"
                                        }
                                    }
                                },
                                onRestoreBackup = {
                                    scope.launch(Dispatchers.IO) {
                                        val src = java.io.File(context.filesDir, "backups/armax_backup.json")
                                        if (!src.exists()) {
                                            backupStatus = "No local backup found yet. Export first."
                                        } else {
                                            val ok = container.database.restoreBackupJson(src.readText())
                                            if (ok) {
                                                refreshEconomySync()
                                                backupStatus = "Restored verified backup successfully!"
                                            } else {
                                                backupStatus = "Restore rejected: checksum mismatch or corrupt backup."
                                            }
                                        }
                                    }
                                },
                            )
                            ArmaxRoute.Friends -> com.promyth74.armax.feature.lobby.FriendsSquadScreen(
                                playerCallsign = playerProfile.callsign,
                                friends = friends,
                                onAddFriend = { cs, role ->
                                    scope.launch(Dispatchers.IO) {
                                        container.database.addFriend(cs, role)
                                        friends = container.database.listFriends()
                                    }
                                },
                                onToggleSquad = { id, inSquad ->
                                    scope.launch(Dispatchers.IO) {
                                        container.database.toggleSquadMember(id, inSquad)
                                        friends = container.database.listFriends()
                                    }
                                },
                                onRemoveFriend = { id ->
                                    scope.launch(Dispatchers.IO) {
                                        container.database.removeFriend(id)
                                        friends = container.database.listFriends()
                                    }
                                },
                                onOpenLanLobby = { navigate(ArmaxRoute.LanLobby(selectedMode)) },
                            )
                            ArmaxRoute.InventoryVault -> com.promyth74.armax.feature.lobby.InventoryVaultScreen(
                                survivalStats = survivalStats,
                                ownedUnlocksCount = ownedUnlocks.size,
                                onOpenBlaster = { navigate(ArmaxRoute.Blaster) },
                                onOpenSkins = { navigate(ArmaxRoute.SkinCollection) },
                            )
                            ArmaxRoute.WeaponCollection -> com.promyth74.armax.feature.blaster.WeaponCollectionScreen(
                                activeWeaponId = activeBuild.frameId,
                                onEquipWeapon = { wid ->
                                    val next = BlasterBuild(wid)
                                    activeBuild = next
                                    scope.launch(Dispatchers.IO) { container.settingsStore.writeActiveBuild(next) }
                                },
                                onInspectWeapon = { wid -> navigate(ArmaxRoute.WeaponInspect(wid)) },
                                onOpenWorkbench = { navigate(ArmaxRoute.Blaster) },
                            )
                            is ArmaxRoute.WeaponInspect -> com.promyth74.armax.feature.blaster.WeaponInspectionScreen(
                                weaponId = route.weaponId,
                                activeBuild = activeBuild,
                                qualityProfile = effectiveQuality,
                                onEquipBuild = { next ->
                                    activeBuild = next
                                    scope.launch(Dispatchers.IO) { container.settingsStore.writeActiveBuild(next) }
                                },
                                onOpenWorkbench = { navigate(ArmaxRoute.Blaster) },
                                onBack = { navigateBack() },
                            )
                            ArmaxRoute.ScopeCustom -> com.promyth74.armax.feature.hud.ScopeCustomizationScreen(
                                customization = settings.toScopeCustomization(),
                                scopeSensitivities = settings.scopeSensitivities,
                                qualityProfile = effectiveQuality,
                                onUpdateCustomization = { cust ->
                                    val next = settings.copy(
                                        reticleStyle = cust.reticleStyle,
                                        reticleColor = cust.reticleColor,
                                        reticleSize = cust.reticleSize,
                                        scopeSkin = cust.scopeSkin,
                                        scopeBrightness = cust.brightness,
                                        scopeBlurEnabled = cust.blurEnabled,
                                    )
                                    settings = next
                                    scope.launch(Dispatchers.IO) { container.settingsStore.writeSettings(next) }
                                },
                                onUpdateScopeSensitivities = { sens ->
                                    val next = settings.copy(scopeSensitivities = sens)
                                    settings = next
                                    scope.launch(Dispatchers.IO) { container.settingsStore.writeSettings(next) }
                                },
                                onBack = { navigateBack() },
                            )
                            ArmaxRoute.SkinCollection -> com.promyth74.armax.feature.blaster.SkinCollectionScreen(
                                activeBuild = activeBuild,
                                onEquipSkin = { wid, sid ->
                                    val next = BlasterBuild(wid, skinId = sid)
                                    activeBuild = next
                                    scope.launch(Dispatchers.IO) { container.settingsStore.writeActiveBuild(next) }
                                },
                            )
                            ArmaxRoute.CharacterCustom -> com.promyth74.armax.feature.lobby.CharacterCustomizationScreen(
                                equippedSuitId = settings.operatorSuitId,
                                equippedBadge = settings.operatorBadge,
                                ownedUnlocks = ownedUnlocks,
                                onEquipSuit = { sid ->
                                    val next = settings.copy(operatorSuitId = sid)
                                    settings = next
                                    scope.launch(Dispatchers.IO) { container.settingsStore.writeSettings(next) }
                                },
                                onEquipBadge = { b ->
                                    val next = settings.copy(operatorBadge = b)
                                    settings = next
                                    scope.launch(Dispatchers.IO) { container.settingsStore.writeSettings(next) }
                                },
                                onOpenStore = { navigate(ArmaxRoute.Store) },
                            )
                            ArmaxRoute.Store -> com.promyth74.armax.feature.lobby.StoreScreen(
                                wallet = wallet,
                                ownedUnlocks = ownedUnlocks,
                                onPurchase = { itemId, category, label, creditsCost, shardsCost ->
                                    val ok = container.database.purchaseUnlock(itemId, category, label, creditsCost, shardsCost)
                                    if (ok) refreshEconomySync()
                                    ok
                                },
                                onOpenWallet = { navigate(ArmaxRoute.Wallet) },
                                onPurchaseItem = { item ->
                                    val ok = container.database.purchaseUnlock3(
                                        itemId = item.id,
                                        category = item.category.name,
                                        label = item.label,
                                        arCoinsCost = item.arCoinsCost,
                                        diamondsCost = item.diamondsCost,
                                        blasterTokensCost = item.blasterTokensCost,
                                        grantsCrate = item.grantsCrate,
                                    )
                                    if (ok) refreshEconomySync()
                                    ok
                                },
                                crateBalances = crateBalances,
                            )
                            ArmaxRoute.Wallet -> com.promyth74.armax.feature.lobby.WalletScreen(
                                wallet = wallet,
                                transactions = transactions,
                                onOpenStore = { navigate(ArmaxRoute.Store) },
                                onOpenMissions = { navigate(ArmaxRoute.Missions) },
                            )
                            ArmaxRoute.Missions -> com.promyth74.armax.feature.lobby.MissionsScreen(
                                profile = playerProfile,
                                survivalStats = survivalStats,
                                claimedKeys = claimedRewards,
                                onClaimMission = { key, title, cr, sh, xp ->
                                    scope.launch(Dispatchers.IO) {
                                        if (container.database.claimRewardOnce(key, title, cr, sh, xp)) {
                                            refreshEconomySync()
                                        }
                                    }
                                },
                                onClaimBundle = { key, title, bundle ->
                                    scope.launch(Dispatchers.IO) {
                                        if (container.database.claimRewardBundleOnce(key, title, bundle)) {
                                            refreshEconomySync()
                                        }
                                    }
                                },
                                weaponMastery = weaponMastery,
                            )
                            ArmaxRoute.Rewards -> com.promyth74.armax.feature.lobby.RewardsScreen(
                                profile = playerProfile,
                                claimedKeys = claimedRewards,
                                onClaimReward = { key, title, cr, sh, xp ->
                                    scope.launch(Dispatchers.IO) {
                                        if (container.database.claimRewardOnce(key, title, cr, sh, xp)) {
                                            refreshEconomySync()
                                        }
                                    }
                                },
                                survivalStats = survivalStats,
                                economyMeta = economyMeta,
                                crateBalances = crateBalances,
                                onClaimDailyLogin = {
                                    val claimed = container.database.claimDailyLoginReward()
                                    if (claimed != null) refreshEconomySync()
                                    claimed
                                },
                                onClaimBundle = { key, title, bundle ->
                                    scope.launch(Dispatchers.IO) {
                                        if (container.database.claimRewardBundleOnce(key, title, bundle)) {
                                            refreshEconomySync()
                                        }
                                    }
                                },
                                onOpenCrate = { crateType ->
                                    val drop = container.database.openCrateTransaction(crateType)
                                    if (drop != null) refreshEconomySync()
                                    drop
                                },
                            )
                            ArmaxRoute.BattlePass -> com.promyth74.armax.feature.lobby.BattlePassScreen(
                                profile = playerProfile,
                                claimedKeys = claimedRewards,
                                onClaimTier = { key, title, cr, sh ->
                                    scope.launch(Dispatchers.IO) {
                                        if (container.database.claimRewardOnce(key, title, cr, sh)) {
                                            refreshEconomySync()
                                        }
                                    }
                                },
                                economyMeta = economyMeta,
                                onClaimPassBundle = { key, title, bundle, unlockId ->
                                    scope.launch(Dispatchers.IO) {
                                        if (container.database.claimRewardBundleOnce(key, title, bundle, unlockId)) {
                                            refreshEconomySync()
                                        }
                                    }
                                },
                            )
                            is ArmaxRoute.LanLobby -> com.promyth74.armax.feature.lobby.LanLobbyScreen(
                                initialMode = route.mode,
                                callsign = playerProfile.callsign,
                                activeWeaponId = activeBuild.frameId,
                                hasLanPermission = hasLanPermission,
                                onRequestLanPermission = {
                                    lanPermissionLauncher.launch(ArmaxPermissionHelper.lanDiscoveryPermissions())
                                },
                                onEnterMatch = { mode ->
                                    selectedMode = mode
                                    openHudWithOptionalCamera()
                                },
                                onBack = { navigateBack() },
                            )
                            else -> Unit
                        }
                    }
                }
            }
        }
    }

    // Graceful recoverable error dialog
    activeError?.let { err ->
        AlertDialog(
            onDismissRequest = { activeError = null },
            title = { Text("${err.title} (${err.code})", color = ArmaxColors.Amber, fontWeight = FontWeight.Black, fontSize = 15.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(err.message, color = ArmaxColors.TextPrimary, fontSize = 12.sp)
                    Text(err.recoveryHint, color = ArmaxColors.TextSecondary, fontSize = 11.sp)
                }
            },
            containerColor = ArmaxColors.Carbon,
            confirmButton = {
                if (err is ArmaxError.CameraPermissionDenied || err is ArmaxError.CameraPermissionPermanentlyDenied) {
                    TextButton(onClick = { activeError = null; onOpenAppSettings() }) {
                        Text("APP SETTINGS", color = ArmaxColors.Cyan, fontWeight = FontWeight.Bold)
                    }
                }
                TextButton(onClick = { activeError = null }) {
                    Text("CONTINUE", color = ArmaxColors.Amber, fontWeight = FontWeight.Bold)
                }
            },
        )
    }

    // Exit confirmation dialog
    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text("EXIT ARMAX?", color = ArmaxColors.TextPrimary, fontWeight = FontWeight.Black) },
            text = { Text("All settings, loadouts, and local stats are saved offline.", color = ArmaxColors.TextSecondary, fontSize = 12.sp) },
            containerColor = ArmaxColors.Carbon,
            confirmButton = {
                TextButton(onClick = { showExitDialog = false; onExitApp() }) {
                    Text("EXIT", color = ArmaxColors.Crimson, fontWeight = FontWeight.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitDialog = false }) {
                    Text("CANCEL", color = ArmaxColors.Cyan, fontWeight = FontWeight.Bold)
                }
            },
        )
    }
    } // end ArmaxTheme
}
