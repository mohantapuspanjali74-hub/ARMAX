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
import com.promyth74.armax.core.camera.ArmaxPermissionHelper
import com.promyth74.armax.core.common.AdaptiveQualityAdvisor
import com.promyth74.armax.core.common.ArmaxError
import com.promyth74.armax.core.common.ArmaxIdentity
import com.promyth74.armax.core.common.ArmaxLogger
import com.promyth74.armax.core.common.ArmaxRoute
import com.promyth74.armax.core.common.GameMode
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableImmersiveLandscape()
        container = (application as ArmaxApplication).container
        ArmaxLogger.i("LIFECYCLE", "MainActivity onCreate")

        setContent {
            ArmaxTheme {
                ArmaxAppShell(
                    container = container,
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
    }

    override fun onResume() {
        super.onResume()
        enableImmersiveLandscape()
        container.hardwareMonitor.startMonitoring()
        ArmaxLogger.d("LIFECYCLE", "MainActivity onResume (hardware monitor active)")
    }

    override fun onPause() {
        container.hardwareMonitor.stopMonitoring()
        ArmaxLogger.d("LIFECYCLE", "MainActivity onPause (hardware monitor paused)")
        super.onPause()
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
    onExitApp: () -> Unit,
    onOpenAppSettings: () -> Unit,
    registerBackHandler: (() -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val deviceProfile by container.hardwareMonitor.profile.collectAsState()

    val backStack = remember { mutableStateListOf<ArmaxRoute>(ArmaxRoute.Splash) }
    val currentRoute = backStack.lastOrNull() ?: ArmaxRoute.MainMenu

    var selectedMode by remember { mutableStateOf(GameMode.SOLO_OPS) }
    var selectedMatchRules by remember { mutableStateOf(com.promyth74.armax.core.game.CustomMatchRules.defaultsFor(GameMode.SOLO_OPS)) }
    var settings by remember { mutableStateOf(ArmaxSettings()) }
    var activeBuild by remember { mutableStateOf(BlasterBuild(WeaponCatalog.weapons.first().id)) }
    var savedLoadouts by remember { mutableStateOf<List<SavedBuildEntry>>(emptyList()) }
    var playerProfile by remember { mutableStateOf(PlayerProfileRecord()) }
    var recentMatches by remember { mutableStateOf<List<MatchHistoryRecord>>(emptyList()) }
    var bundledAssetCount by remember { mutableIntStateOf(0) }
    var customAssetCount by remember { mutableIntStateOf(0) }
    var customAssetsKb by remember { mutableLongStateOf(0L) }
    var catalogueCounts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }

    fun loadSavedBuildsSync(): List<SavedBuildEntry> =
        container.database.listLoadoutPresets().map { rec ->
            SavedBuildEntry(rec.id, rec.name, rec.frameId, rec.build, rec.isActive)
        }

    var loadingProgress by remember { mutableFloatStateOf(0f) }
    var loadingStatus by remember { mutableStateOf("Starting...") }
    var showExitDialog by remember { mutableStateOf(false) }
    var activeError by remember { mutableStateOf<ArmaxError?>(null) }
    var hasLanPermission by remember { mutableStateOf(ArmaxPermissionHelper.hasLanPermissions(context)) }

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
                    }
                }
                is AssetImportResult.Failure -> activeError = res.error
            }
        }
    }

    fun openHudWithOptionalCamera() {
        if (ArmaxPermissionHelper.hasCameraPermission(context)) {
            navigate(ArmaxRoute.HudPreview)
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
                playerProfile = container.database.getOrCreateProfile()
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

    val effectiveQuality = AdaptiveQualityAdvisor.recommend(
        device = deviceProfile,
        requestedOverride = if (settings.autoQualityEnabled) null else settings.qualityProfile,
        thermalGuardEnabled = settings.thermalGuardEnabled,
    ).profile

    val (effectiveStats, activeScope) = WeaponCatalog.computeEffectiveStats(activeBuild)
    val weaponName = WeaponCatalog.weaponById(activeBuild.frameId).name

    when (currentRoute) {
        ArmaxRoute.Splash -> SplashScreen(onFinished = { navigate(ArmaxRoute.Loading, replaceTop = true) })
        ArmaxRoute.Loading -> LoadingScreen(
            progress = loadingProgress,
            statusMessage = loadingStatus,
            warnings = deviceProfile.capabilityWarnings(),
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
            onMatchCompleted = { outcome, scoreVal, killsVal, deathsVal, durationSec, xp ->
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
                    playerProfile = container.database.getOrCreateProfile()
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
                                    val fresh = ArmaxSettings(callsign = playerProfile.callsign)
                                    settings = fresh
                                    scope.launch(Dispatchers.IO) { container.settingsStore.writeSettings(fresh) }
                                },
                                onImportCustomAsset = {
                                    runCatching { safPicker.launch(arrayOf("*/*")) }
                                        .onFailure { activeError = ArmaxError.StorageAccessDenied }
                                },
                                catalogueCounts = catalogueCounts,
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
}
