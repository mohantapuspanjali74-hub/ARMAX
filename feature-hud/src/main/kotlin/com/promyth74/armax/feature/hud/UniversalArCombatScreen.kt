package com.promyth74.armax.feature.hud

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.promyth74.armax.core.audio.ArmaxHapticsController
import com.promyth74.armax.core.audio.ProceduralSoundPoolEngine
import com.promyth74.armax.core.audio.SfxCue
import com.promyth74.armax.core.camera.ArmaxPermissionHelper
import com.promyth74.armax.core.camera.CameraStreamConfig
import com.promyth74.armax.core.camera.CameraXArmaxController
import com.promyth74.armax.core.common.ArMode
import com.promyth74.armax.core.common.DeviceProfile
import com.promyth74.armax.core.common.QualityProfile
import com.promyth74.armax.core.game.AdsControlMode
import com.promyth74.armax.core.game.BlasterBuild
import com.promyth74.armax.core.game.CombatHitZone
import com.promyth74.armax.core.game.CombatSessionEngine
import com.promyth74.armax.core.game.EliminationNotification
import com.promyth74.armax.core.game.FireAttemptResult
import com.promyth74.armax.core.game.FireAttemptStatus
import com.promyth74.armax.core.game.HitboxConfig
import com.promyth74.armax.core.game.LifeState
import com.promyth74.armax.core.game.LocalMatchAuthority
import com.promyth74.armax.core.game.ScopeCatalog
import com.promyth74.armax.core.game.ScopeCustomization
import com.promyth74.armax.core.game.ScopeMath
import com.promyth74.armax.core.game.ScopeTier
import com.promyth74.armax.core.game.TeamSide
import com.promyth74.armax.core.game.WeaponCatalog
import com.promyth74.armax.core.game.WeaponSfxId
import com.promyth74.armax.core.game.WeaponStats
import com.promyth74.armax.core.render.ArmaxCameraGlSurfaceView
import com.promyth74.armax.core.render.ParticleKind
import com.promyth74.armax.core.render.ParticleSystemEngine
import com.promyth74.armax.core.theme.ArmaxColors
import com.promyth74.armax.core.theme.DepthGridFloor
import com.promyth74.armax.core.theme.HolographicPanel
import com.promyth74.armax.core.theme.TacticalParallaxLayer
import com.promyth74.armax.core.tracking.AngularTarget
import com.promyth74.armax.core.tracking.AngularTargetProjector
import com.promyth74.armax.core.tracking.ArBackendManager
import com.promyth74.armax.core.tracking.ImuTrackingProvider
import com.promyth74.armax.core.tracking.PoseState
import com.promyth74.armax.core.vision.CombatHitResolver
import com.promyth74.armax.core.vision.InferenceDelegatePreference
import com.promyth74.armax.core.vision.MediaPipePoseLandmarkerEngine
import com.promyth74.armax.core.vision.PoseLandmarkIndex
import com.promyth74.armax.core.vision.ScreenSpaceLuminanceTracker
import com.promyth74.armax.core.vision.ScreenSpaceVisionFrame
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class DamagePopup(val id: Long, val text: String, val color: Color, val createdAtMs: Long)

/**
 * Full-screen Landscape CameraX + GLES 3.0 + Offline MediaPipe Pose Combat Screen.
 * Explicitly labels pose detection as SCREEN_SPACE_2D estimation (never claims real-world metric depth).
 */
@Composable
fun UniversalArCombatScreen(
    weaponName: String,
    weaponStats: WeaponStats,
    scopeTier: ScopeTier,
    arMode: ArMode,
    qualityProfile: QualityProfile,
    deviceProfile: DeviceProfile,
    playerTeam: TeamSide,
    friendlyFireEnabled: Boolean,
    useColorTeamHeuristic: Boolean,
    hitboxScale: Float,
    poseMinConfidence: Float,
    showPoseOverlay: Boolean,
    poseDelegatePreference: String,
    reducedFlashEnabled: Boolean,
    hapticsEnabled: Boolean,
    onExit: () -> Unit,
    blasterBuild: BlasterBuild = BlasterBuild(WeaponCatalog.weapons.first().id),
    sfxVolume: Float = 0.85f,
    adsControlMode: AdsControlMode = AdsControlMode.TAP,
    scopeCustomization: ScopeCustomization = ScopeCustomization(),
    adsSensitivity: Float = 0.75f,
    gyroSensitivity: Float = 1.0f,
    scopeSensitivities: Map<String, Float> = ScopeCatalog.defaultSensitivities(),
    gameMode: com.promyth74.armax.core.common.GameMode = com.promyth74.armax.core.common.GameMode.SOLO_OPS,
    matchRules: com.promyth74.armax.core.game.CustomMatchRules = com.promyth74.armax.core.game.CustomMatchRules.defaultsFor(gameMode),
    playerCallsign: String = "MYTH_OP",
    onMatchCompleted: ((outcome: String, score: Int, kills: Int, deaths: Int, durationSec: Int, xp: Int) -> Unit)? = null,
    onSurvivalStatsRecorded: ((medsUsed: Int, revives: Int, recalls: Int, cratesLooted: Int) -> Unit)? = null,
    crosshairConfig: com.promyth74.armax.core.common.CrosshairConfig = com.promyth74.armax.core.common.CrosshairConfig(),
    radarSettings: com.promyth74.armax.core.common.RadarSettings = com.promyth74.armax.core.common.RadarSettings(),
    hudLayout: com.promyth74.armax.core.common.HudLayoutConfig = com.promyth74.armax.core.common.HudLayoutConfig.forPreset(com.promyth74.armax.core.common.HudLayoutPreset.TACTICAL_2_FINGER),
    onOpenHudEditor: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    audioMixConfig: com.promyth74.armax.core.common.AudioMixConfig = com.promyth74.armax.core.common.AudioMixConfig(masterVolume = 1f, sfxVolume = sfxVolume),
    hapticsConfig: com.promyth74.armax.core.common.HapticsConfig = com.promyth74.armax.core.common.HapticsConfig(masterEnabled = hapticsEnabled),
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val hasCameraPermission = ArmaxPermissionHelper.hasCameraPermission(context)

    val cameraController = remember { CameraXArmaxController(context) }
    val visionTracker = remember { ScreenSpaceLuminanceTracker() }
    val poseEngine = remember { MediaPipePoseLandmarkerEngine(context) }
    val hitResolver = remember { CombatHitResolver() }
    val matchAuthority = remember { LocalMatchAuthority(maxHp = 100) }
    val imuProvider = remember { ImuTrackingProvider(context) }
    val backendManager = remember(deviceProfile) { ArBackendManager(deviceProfile, imuProvider) }
    val haptics = remember { ArmaxHapticsController(context) }
    val audioEngine = remember { ProceduralSoundPoolEngine() }
    val combatEngine = remember {
        CombatSessionEngine(
            initialPrimary = blasterBuild,
            initialSecondary = BlasterBuild(if (blasterBuild.frameId == "pis_tactical") "smg_mp5" else "pis_tactical"),
        )
    }
    var matchNonce by remember { mutableIntStateOf(0) }
    val modeEngine = remember(gameMode, matchRules, matchNonce) {
        com.promyth74.armax.core.game.GameModeMatchEngine(
            selectedMode = gameMode,
            rules = matchRules,
            playerCallsign = playerCallsign,
            playerWeaponId = blasterBuild.frameId,
        ).apply { startFromLobby(skipCountdown = false) }
    }
    var showScoreboard by remember { mutableStateOf(false) }
    var showInventory by remember { mutableStateOf(false) }
    var showTacticalMap by remember { mutableStateOf(false) }
    var isPaused by remember { mutableStateOf(false) }
    var showStatsOverlay by remember { mutableStateOf(false) }
    var showResultsScreen by remember { mutableStateOf(false) }
    var isCrouched by remember { mutableStateOf(false) }
    var isSprinting by remember { mutableStateOf(false) }
    var jumpArc by remember { mutableFloatStateOf(0f) }
    var inventoryFeedback by remember { mutableStateOf<String?>(null) }
    var completionReported by remember(matchNonce) { mutableStateOf(false) }
    val particleEngine = remember { ParticleSystemEngine(qualityProfile.maxParticles) }
    var particleFrameTick by remember { mutableLongStateOf(0L) }
    var combatUiTick by remember { mutableLongStateOf(0L) }

    val cameraState by cameraController.runtimeState.collectAsState()
    val poseSnapshot by poseEngine.snapshot.collectAsState()
    val resolvedBackend = remember(arMode, deviceProfile) { backendManager.activate(arMode) }

    val hitboxConfig = remember(hitboxScale, poseMinConfidence, useColorTeamHeuristic) {
        HitboxConfig(
            headRadiusScale = hitboxScale,
            torsoPadding = 0.015f * hitboxScale,
            limbRadius = 0.032f * hitboxScale,
            minConfidence = poseMinConfidence,
            includeLimbs = true,
            useColorHeuristicFallback = useColorTeamHeuristic,
        )
    }

    var poseState by remember { mutableStateOf(PoseState(source = imuProvider.activeSource)) }
    var visionFrame by remember { mutableStateOf(ScreenSpaceVisionFrame()) }
    var score by remember { mutableIntStateOf(0) }
    var adsActive by remember { mutableStateOf(false) }
    var adsBlend by remember { mutableFloatStateOf(0f) }
    var zoomStepIdx by remember { mutableIntStateOf(0) }

    // FX & Authority Feedback
    var muzzleFlashAlpha by remember { mutableFloatStateOf(0f) }
    var hitMarkerAlpha by remember { mutableFloatStateOf(0f) }
    var hitMarkerColor by remember { mutableStateOf(Color.White) }
    var damageVignetteAlpha by remember { mutableFloatStateOf(0f) }
    var recoilKick by remember { mutableFloatStateOf(0f) }
    var focusRingNorm by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var focusRingAlpha by remember { mutableFloatStateOf(0f) }
    var popupCounter by remember { mutableLongStateOf(0L) }
    val damagePopups = remember { mutableStateListOf<DamagePopup>() }
    var lastElimination by remember { mutableStateOf<EliminationNotification?>(null) }
    var lastEliminationAtMs by remember { mutableLongStateOf(0L) }

    // Angular fallback targets synced cleanly with active GameModeMatchEngine entities
    val targets = remember {
        mutableStateListOf(
            AngularTarget("d1", "DRONE-A", bearingDeg = 0f, elevationDeg = 3f, hp = 100, maxHp = 100),
            AngularTarget("d2", "DRONE-B", bearingDeg = -48f, elevationDeg = 6f, hp = 100, maxHp = 100),
            AngularTarget("d3", "DRONE-C", bearingDeg = 55f, elevationDeg = -4f, hp = 100, maxHp = 100),
        )
    }

    var glViewRef by remember { mutableStateOf<ArmaxCameraGlSurfaceView?>(null) }

    // Reactive read of combat engine state keyed on tick
    val _tick = combatUiTick
    val activeWeapon = combatEngine.activeWeapon
    val activeSkin = combatEngine.activeSkin
    val (activeStats, activeScope) = combatEngine.activeStatsAndScope
    val scopeDef = ScopeCatalog.forTier(activeScope)
    val safeZoomIdx = zoomStepIdx.coerceIn(0, (scopeDef.zoomSteps.size - 1).coerceAtLeast(0))
    val targetZoom = scopeDef.zoomSteps.getOrElse(safeZoomIdx) { scopeDef.maxZoom }
    val currentZoom = ScopeMath.effectiveZoom(targetZoom, adsBlend)
    val perScopeSens = scopeSensitivities[activeScope.name] ?: scopeDef.defaultSensitivityScale
    val activeTouchScale = ScopeMath.effectiveTouchSensitivity(adsSensitivity, perScopeSens, currentZoom, adsBlend)
    val activeGyroScale = ScopeMath.effectiveGyroSensitivity(gyroSensitivity, perScopeSens, currentZoom, adsBlend)
    val activeSlot = combatEngine.activeSlot
    val secondaryWeapon = WeaponCatalog.weaponById(combatEngine.secondarySlot.build.frameId)
    val playerVitals = combatEngine.vitals

    // Magnified pose landmarks matching the exact GLES optical crop `centered = (uv - 0.5) / uZoom + 0.5`
    val magnifiedPeople = poseSnapshot.trackedPeople.map { it.magnifiedForZoom(currentZoom) }

    fun playSlot(
        slot: com.promyth74.armax.core.common.AudioEventSlot,
        fallbackCue: SfxCue? = null,
        pitchScale: Float = 1.0f,
    ) {
        audioEngine.playEvent(slot, audioMixConfig, gameMode, fallbackCue, pitchScale)
    }

    fun pulse(event: com.promyth74.armax.core.common.HapticEvent, strength: Float = 1.0f) {
        haptics.pulseEvent(event, hapticsConfig, strength)
    }

    fun setAdsTarget(enabled: Boolean) {
        if (enabled == adsActive) return
        adsActive = enabled
        playSlot(com.promyth74.armax.core.common.AudioEventSlot.UI_INTERACTION, if (enabled) SfxCue.SCOPE_IN else SfxCue.SCOPE_OUT)
        pulse(com.promyth74.armax.core.common.HapticEvent.UI_BUTTON, 0.7f)
    }

    fun cycleVariableZoom() {
        if (!scopeDef.isVariableZoom) return
        zoomStepIdx = (safeZoomIdx + 1) % scopeDef.zoomSteps.size
        playSlot(com.promyth74.armax.core.common.AudioEventSlot.UI_INTERACTION, SfxCue.SCOPE_ZOOM_TICK)
        pulse(com.promyth74.armax.core.common.HapticEvent.UI_BUTTON, 0.6f)
    }

    // Reset zoom step when switching weapons/optics
    LaunchedEffect(activeScope) {
        zoomStepIdx = 0
    }

    fun mapSfx(id: WeaponSfxId): SfxCue = when (id) {
        WeaponSfxId.FIRE_RIFLE -> SfxCue.FIRE_RIFLE
        WeaponSfxId.FIRE_SMG -> SfxCue.FIRE_SMG
        WeaponSfxId.FIRE_PISTOL -> SfxCue.FIRE_PISTOL
        WeaponSfxId.FIRE_SHOTGUN -> SfxCue.FIRE_SHOTGUN
        WeaponSfxId.FIRE_SNIPER -> SfxCue.FIRE_SNIPER
        WeaponSfxId.FIRE_LAUNCHER -> SfxCue.FIRE_LAUNCHER
        WeaponSfxId.FIRE_ENERGY -> SfxCue.FIRE_ENERGY
        WeaponSfxId.FIRE_PLASMA -> SfxCue.FIRE_PLASMA
        WeaponSfxId.FIRE_LASER -> SfxCue.FIRE_LASER
        WeaponSfxId.FIRE_RAIL -> SfxCue.FIRE_RAIL
        WeaponSfxId.FIRE_HEAVY -> SfxCue.FIRE_HEAVY
    }

    fun emitPopup(text: String, color: Color) {
        popupCounter += 1L
        damagePopups.add(DamagePopup(popupCounter, text, color, System.currentTimeMillis()))
    }

    val effectiveFovH = ScopeMath.effectiveFovDeg(66f, currentZoom)
    val effectiveFovV = ScopeMath.effectiveFovDeg(40f, currentZoom)
    val projectedTargets = targets.map { t ->
        AngularTargetProjector.project(t, poseState.yawDeg, poseState.pitchDeg, effectiveFovH, effectiveFovV)
    }
    val projectedModeEnemies = modeEngine.enemies.filter { it.alive }.map { enemy ->
        enemy to AngularTargetProjector.project(
            AngularTarget(enemy.id, enemy.name, enemy.bearingDeg, enemy.elevationDeg, enemy.hp, enemy.maxHp),
            poseState.yawDeg,
            poseState.pitchDeg,
            effectiveFovH,
            effectiveFovV,
        )
    }

    fun handleFiredShot(shot: FireAttemptResult, now: Long) {
        muzzleFlashAlpha = if (reducedFlashEnabled) 0.35f else (0.78f * shot.weapon.muzzle.flashScale).coerceAtMost(1.0f)
        recoilKick = (shot.recoilKick * 1.4f).coerceIn(0.45f, 1.35f)
        pulse(com.promyth74.armax.core.common.HapticEvent.WEAPON_FIRE, shot.recoilKick)
        playSlot(com.promyth74.armax.core.common.AudioEventSlot.WEAPON_FIRE, mapSfx(shot.weapon.sfxId), shot.weapon.sfxPitchScale)
        if (shot.splashRadiusNorm > 0f) {
            playSlot(com.promyth74.armax.core.common.AudioEventSlot.EXPLOSION, SfxCue.EXPLOSION)
            pulse(com.promyth74.armax.core.common.HapticEvent.EXPLOSION, 1.2f)
        }

        val muzzleNx = if (adsActive) 0.50f else 0.70f
        val muzzleNy = if (adsActive) 0.72f else 0.75f
        particleEngine.spawnShot(
            muzzleX = muzzleNx,
            muzzleY = muzzleNy,
            targetX = 0.50f,
            targetY = 0.50f,
            reducedFlash = reducedFlashEnabled,
            projectileColor = shot.skin.tracerTintArgb,
        )
        particleFrameTick += 1L

        val totalPelletMultiplier = shot.pelletCount.coerceAtLeast(1)
        val shotStats = if (totalPelletMultiplier > 1) {
            shot.stats.copy(damage = shot.stats.damage * totalPelletMultiplier)
        } else {
            shot.stats
        }

        // Priority 1: 9-step offline MediaPipe Pose hit registration in exact magnified screen space
        if (magnifiedPeople.isNotEmpty()) {
            val hitEvent = hitResolver.resolveShot(
                crosshairX = 0.5f,
                crosshairY = 0.5f,
                trackedPeople = magnifiedPeople,
                weaponStats = shotStats,
                shooterId = "local",
                shooterTeam = playerTeam,
                friendlyFireEnabled = friendlyFireEnabled,
                config = hitboxConfig,
                nowMs = now,
            )
            if (hitEvent.hitZone != CombatHitZone.MISS) {
                if (hitEvent.blockedByFriendlyFire) {
                    hitMarkerColor = ArmaxColors.Cyan
                    hitMarkerAlpha = 1.0f
                    emitPopup("FRIENDLY BLOCKED", ArmaxColors.Cyan)
                } else {
                    combatEngine.recordHitConfirmed()
                    val elim = matchAuthority.submitHit(hitEvent)
                    hitMarkerColor = if (hitEvent.isCrit) ArmaxColors.Amber else Color.White
                    hitMarkerAlpha = 1.0f
                    pulse(if (hitEvent.isCrit) com.promyth74.armax.core.common.HapticEvent.CRITICAL_HIT else com.promyth74.armax.core.common.HapticEvent.HIT_CONFIRM)
                    score += if (hitEvent.isCrit) 150 else 75
                    if (elim != null) {
                        playSlot(com.promyth74.armax.core.common.AudioEventSlot.KILL_NOTIFY, SfxCue.TAG_ELIMINATED)
                        particleEngine.spawnElimination(0.5f, 0.5f)
                        lastElimination = elim
                        lastEliminationAtMs = now
                    } else {
                        playSlot(
                            if (hitEvent.isCrit) com.promyth74.armax.core.common.AudioEventSlot.HEADSHOT else com.promyth74.armax.core.common.AudioEventSlot.HIT_MARKER,
                            if (hitEvent.isCrit) SfxCue.HEADSHOT_PING else SfxCue.HIT_MARKER,
                        )
                        particleEngine.spawnHit(0.5f, 0.5f, isCrit = hitEvent.isCrit)
                    }
                    emitPopup(
                        text = if (hitEvent.isCrit) "HEADSHOT ${hitEvent.damage}" else "${hitEvent.hitZone.label} ${hitEvent.damage}",
                        color = hitMarkerColor,
                    )
                    if (com.promyth74.armax.core.network.LanSessionHolder.isActive) {
                        val snap = com.promyth74.armax.core.network.LanSessionHolder.currentUiState?.value?.snapshot
                        val myId = com.promyth74.armax.core.network.LanSessionHolder.currentUiState?.value?.localPlayerId ?: 0
                        val targetPeer = snap?.players?.firstOrNull { it.connected && it.playerId != myId }
                        if (targetPeer != null) {
                            com.promyth74.armax.core.network.LanSessionHolder.sendHitReport(targetPeer.playerId, hitEvent.hitZone)
                        }
                    }
                }
                combatUiTick += 1L
                return
            }
        }

        // Priority 2: Active GameModeMatchEngine enemies (Bots / Zombies / Drones / Bosses)
        val hitRadius = if (shot.splashRadiusNorm > 0f) shot.splashRadiusNorm else 0.095f
        val modeHits = if (shot.splashRadiusNorm > 0f) {
            projectedModeEnemies.filter { AngularTargetProjector.isWithinHitReticle(it.second, radius = hitRadius) }
        } else {
            listOfNotNull(projectedModeEnemies.firstOrNull { AngularTargetProjector.isWithinHitReticle(it.second, radius = hitRadius) })
        }
        if (modeHits.isNotEmpty()) {
            modeHits.forEach { (enemy, proj) ->
                val isCrit = AngularTargetProjector.isWithinHitReticle(proj, radius = 0.048f)
                val killedEntry = modeEngine.applyPlayerShot(enemy.id, shot.weapon, isHeadshot = isCrit, nowMs = now)
                combatEngine.recordHitConfirmed()
                hitMarkerColor = if (isCrit) ArmaxColors.Amber else Color.White
                hitMarkerAlpha = 1.0f
                pulse(if (isCrit) com.promyth74.armax.core.common.HapticEvent.CRITICAL_HIT else com.promyth74.armax.core.common.HapticEvent.HIT_CONFIRM)
                if (killedEntry != null) {
                    playSlot(com.promyth74.armax.core.common.AudioEventSlot.KILL_NOTIFY, SfxCue.TAG_ELIMINATED)
                    particleEngine.spawnElimination(proj.screenX, proj.screenY)
                    emitPopup(if (enemy.kind.isBoss) "BOSS ELIMINATED!" else "ELIMINATED ${enemy.name}", ArmaxColors.Amber)
                    score = modeEngine.playerScore
                } else {
                    playSlot(
                        if (isCrit) com.promyth74.armax.core.common.AudioEventSlot.HEADSHOT else com.promyth74.armax.core.common.AudioEventSlot.HIT_MARKER,
                        if (isCrit) SfxCue.HEADSHOT_PING else SfxCue.HIT_MARKER,
                    )
                    particleEngine.spawnHit(proj.screenX, proj.screenY, isCrit = isCrit)
                    emitPopup(if (isCrit) "CRIT!" else "HIT", hitMarkerColor)
                }
            }
            combatUiTick += 1L
            return
        }

        // Priority 3: Fallback training drones when in empty wave / transition
        val droneHits = if (shot.splashRadiusNorm > 0f) {
            projectedTargets.filter { AngularTargetProjector.isWithinHitReticle(it, radius = hitRadius) }
        } else {
            listOfNotNull(projectedTargets.firstOrNull { AngularTargetProjector.isWithinHitReticle(it, radius = hitRadius) })
        }

        droneHits.forEach { droneHit ->
            combatEngine.recordHitConfirmed()
            val isCrit = AngularTargetProjector.isWithinHitReticle(droneHit, radius = 0.045f)
            val dmg = if (isCrit) (shotStats.damage * shot.stats.headshotMultiplier).toInt() else shotStats.damage
            hitMarkerColor = if (isCrit) ArmaxColors.Amber else Color.White
            hitMarkerAlpha = 1.0f
            pulse(if (isCrit) com.promyth74.armax.core.common.HapticEvent.CRITICAL_HIT else com.promyth74.armax.core.common.HapticEvent.HIT_CONFIRM)
            score += if (isCrit) 150 else 75
            emitPopup(if (isCrit) "CRIT $dmg" else "$dmg", hitMarkerColor)
            val idx = targets.indexOfFirst { it.id == droneHit.target.id }
            if (idx >= 0) {
                val nextHp = targets[idx].hp - dmg
                if (nextHp <= 0) {
                    playSlot(com.promyth74.armax.core.common.AudioEventSlot.KILL_NOTIFY, SfxCue.TAG_ELIMINATED)
                    particleEngine.spawnElimination(droneHit.screenX, droneHit.screenY)
                    val newBearing = ((targets[idx].bearingDeg + 115f) % 360f) - 180f
                    targets[idx] = targets[idx].copy(bearingDeg = newBearing, hp = targets[idx].maxHp)
                    lastElimination = EliminationNotification(idx + 1, TeamSide.NONE, if (isCrit) CombatHitZone.HEAD else CombatHitZone.TORSO, now, "DRONE ELIMINATED • +150")
                    lastEliminationAtMs = now
                } else {
                    playSlot(
                        if (isCrit) com.promyth74.armax.core.common.AudioEventSlot.HEADSHOT else com.promyth74.armax.core.common.AudioEventSlot.HIT_MARKER,
                        if (isCrit) SfxCue.HEADSHOT_PING else SfxCue.HIT_MARKER,
                    )
                    particleEngine.spawnHit(droneHit.screenX, droneHit.screenY, isCrit = isCrit)
                    targets[idx] = targets[idx].copy(hp = nextHp)
                }
            }
        }
        combatUiTick += 1L
    }

    fun fireShot() {
        val now = System.currentTimeMillis()
        if (!modeEngine.rules.weaponRestriction.isAllowed(combatEngine.activeWeapon)) {
            emitPopup("RESTRICTED (${modeEngine.rules.weaponRestriction.label})", ArmaxColors.Crimson)
            return
        }
        val attempt = combatEngine.tryFire(nowMs = now, isAds = adsActive)
        when (attempt.status) {
            FireAttemptStatus.FIRED -> {
                if (com.promyth74.armax.core.network.LanSessionHolder.isActive) {
                    com.promyth74.armax.core.network.LanSessionHolder.sendAction(com.promyth74.armax.core.network.LanActionType.FIRE)
                }
                handleFiredShot(attempt, now)
            }
            FireAttemptStatus.EMPTY_MAG -> {
                playSlot(com.promyth74.armax.core.common.AudioEventSlot.WEAPON_FIRE, SfxCue.DRY_FIRE)
                emitPopup("EMPTY — RELOAD", ArmaxColors.Amber)
                combatEngine.startReload()
                playSlot(com.promyth74.armax.core.common.AudioEventSlot.RELOAD, SfxCue.RELOAD)
                combatUiTick += 1L
            }
            FireAttemptStatus.RELOADING -> emitPopup("RELOADING...", ArmaxColors.Cyan)
            FireAttemptStatus.PLAYER_DOWN -> emitPopup("ELIMINATED — RESPAWN", ArmaxColors.Crimson)
            else -> Unit
        }
    }

    // Configure CameraX & start offline MediaPipe Pose Landmarker
    LaunchedEffect(qualityProfile, poseDelegatePreference, hasCameraPermission) {
        cameraController.configure(CameraStreamConfig.fromQuality(qualityProfile))
        if (hasCameraPermission) {
            val delegatePref = InferenceDelegatePreference.entries.firstOrNull {
                it.name == poseDelegatePreference
            } ?: InferenceDelegatePreference.AUTO
            poseEngine.start(qualityProfile, delegatePref, hitboxConfig)
        }
    }

    LaunchedEffect(hitboxConfig) {
        poseEngine.updateHitboxConfig(hitboxConfig)
    }

    LaunchedEffect(blasterBuild, qualityProfile) {
        combatEngine.updateLoadout(blasterBuild)
        particleEngine.applyQualityProfile(qualityProfile)
        glViewRef?.arRenderer?.setBlasterBuild(combatEngine.activeSlot.build)
        glViewRef?.arRenderer?.setQualityProfile(qualityProfile)
        combatUiTick += 1L
    }

    DisposableEffect(Unit) {
        onDispose {
            cameraController.release()
            poseEngine.stop()
            backendManager.stop()
            glViewRef?.releaseRenderer()
            visionTracker.reset()
            particleEngine.clear()
            audioEngine.release()
        }
    }

    // 60 Hz UI animation, smooth ADS easing, match mode simulation, weapon timers, burst queue, particle physics & IMU loop
    LaunchedEffect(modeEngine) {
        var lanInputDiv = 0
        var lastPhase = modeEngine.phase
        var lastCountdownSec = -1
        var wasReloading = false
        while (true) {
            val now = System.currentTimeMillis()
            val dt = 0.016f
            poseState = imuProvider.currentPose()
            if (jumpArc > 0f) jumpArc = (jumpArc - dt * 2.4f).coerceAtLeast(0f)
            if (!isPaused) {
                modeEngine.step(dt, now)
            }
            if (modeEngine.phase != lastPhase) {
                if (modeEngine.phase == com.promyth74.armax.core.game.MatchLifecyclePhase.ACTIVE) {
                    playSlot(com.promyth74.armax.core.common.AudioEventSlot.MATCH_START, SfxCue.MATCH_START)
                    pulse(com.promyth74.armax.core.common.HapticEvent.COUNTDOWN, 1.0f)
                }
                lastPhase = modeEngine.phase
            }
            if (modeEngine.phase == com.promyth74.armax.core.game.MatchLifecyclePhase.COUNTDOWN) {
                val secLeft = kotlin.math.ceil(modeEngine.countdownSec.toDouble()).toInt()
                if (secLeft > 0 && secLeft != lastCountdownSec) {
                    lastCountdownSec = secLeft
                    playSlot(com.promyth74.armax.core.common.AudioEventSlot.COUNTDOWN, SfxCue.COUNTDOWN_TICK)
                    pulse(com.promyth74.armax.core.common.HapticEvent.COUNTDOWN, 0.7f)
                }
            }
            if (modeEngine.phase == com.promyth74.armax.core.game.MatchLifecyclePhase.FINISHED && !completionReported) {
                completionReported = true
                val rw = modeEngine.rewards
                val outcomeLabel = rw?.outcomeLabel ?: "COMPLETE"
                val isVictory = outcomeLabel.contains("VICTORY", ignoreCase = true) || outcomeLabel.contains("WIN", ignoreCase = true) || outcomeLabel.contains("#1")
                playSlot(com.promyth74.armax.core.common.AudioEventSlot.MATCH_END, SfxCue.MATCH_END)
                pulse(if (isVictory) com.promyth74.armax.core.common.HapticEvent.VICTORY else com.promyth74.armax.core.common.HapticEvent.DEFEAT)
                onMatchCompleted?.invoke(
                    outcomeLabel,
                    modeEngine.playerScore,
                    modeEngine.playerKills,
                    modeEngine.playerDeaths,
                    modeEngine.elapsedSec.toInt(),
                    rw?.xpEarned ?: 25,
                )
                onSurvivalStatsRecorded?.invoke(
                    modeEngine.totalMedsUsed,
                    modeEngine.revivesCompleted,
                    modeEngine.recallsUsed,
                    modeEngine.totalCratesLooted,
                )
            }
            lanInputDiv = (lanInputDiv + 1) % 4
            if (lanInputDiv == 0 && com.promyth74.armax.core.network.LanSessionHolder.isActive) {
                com.promyth74.armax.core.network.LanSessionHolder.sendPoseInput(poseState.yawDeg, poseState.pitchDeg)
            }
            if (lanInputDiv == 0) {
                combatUiTick += 1L
            }
            val targetBlend = if (adsActive) 1.0f else 0.0f
            val adsStep = dt / (combatEngine.activeStatsAndScope.first.adsSpeedMs.coerceAtLeast(90) / 1000f)
            adsBlend = when {
                adsBlend < targetBlend -> (adsBlend + adsStep).coerceAtMost(1f)
                adsBlend > targetBlend -> (adsBlend - adsStep * 1.15f).coerceAtLeast(0f)
                else -> adsBlend
            }

            val isReloadingNow = combatEngine.reloadProgress > 0f
            val burstShot = combatEngine.tick(dtSec = dt, nowMs = now, isAds = adsActive)
            val isReloadingAfter = combatEngine.reloadProgress > 0f
            if (wasReloading && !isReloadingAfter && combatEngine.activeSlot.magAmmo > 0) {
                pulse(com.promyth74.armax.core.common.HapticEvent.RELOAD_COMPLETE)
            }
            wasReloading = isReloadingNow || isReloadingAfter
            if (burstShot != null && burstShot.status == FireAttemptStatus.FIRED) {
                handleFiredShot(burstShot, now)
            }
            if (combatEngine.animPhase != com.promyth74.armax.core.game.WeaponAnimPhase.IDLE) {
                combatUiTick += 1L
            }
            if (muzzleFlashAlpha > 0f) muzzleFlashAlpha = (muzzleFlashAlpha - 0.18f).coerceAtLeast(0f)
            if (hitMarkerAlpha > 0f) hitMarkerAlpha = (hitMarkerAlpha - 0.08f).coerceAtLeast(0f)
            if (damageVignetteAlpha > 0f) damageVignetteAlpha = (damageVignetteAlpha - 0.045f).coerceAtLeast(0f)
            if (recoilKick > 0f) recoilKick = (recoilKick - 0.12f).coerceAtLeast(0f)
            if (focusRingAlpha > 0f) focusRingAlpha = (focusRingAlpha - 0.04f).coerceAtLeast(0f)

            val curScope = combatEngine.activeStatsAndScope.second
            val curDef = ScopeCatalog.forTier(curScope)
            val curZoomTarget = curDef.zoomSteps.getOrElse(zoomStepIdx.coerceIn(0, (curDef.zoomSteps.size - 1).coerceAtLeast(0))) { curDef.maxZoom }
            val liveZoom = ScopeMath.effectiveZoom(curZoomTarget, adsBlend)
            val gyroScale = ScopeMath.effectiveGyroSensitivity(
                gyroSensitivity,
                scopeSensitivities[curScope.name] ?: curDef.defaultSensitivityScale,
                liveZoom,
                adsBlend,
            )

            // Adaptive GPU blur: 0=OFF (LOW/OPPO F11 or user disabled), 1=4-tap (BALANCED), 2=8-tap (HIGH/iQOO Z10x)
            val blurTier = when {
                !scopeCustomization.blurEnabled || qualityProfile == QualityProfile.LOW -> 0
                qualityProfile == QualityProfile.BALANCED -> 1
                else -> 2
            }
            val skinTintColor = Color(scopeCustomization.scopeSkin.glassTintArgb)

            glViewRef?.arRenderer?.let { r ->
                r.scopeZoom = liveZoom
                r.adsBlend = adsBlend
                r.dimFactor = 1.0f - (if (curScope != ScopeTier.IRON) 0.08f * adsBlend else 0f)
                r.blurQuality = blurTier
                r.vignetteStrength = curDef.baseVignetteStrength
                r.scopeTintR = (curDef.glassTintRgb.first + skinTintColor.red * skinTintColor.alpha * 0.45f).coerceIn(0f, 0.35f)
                r.scopeTintG = (curDef.glassTintRgb.second + skinTintColor.green * skinTintColor.alpha * 0.45f).coerceIn(0f, 0.35f)
                r.scopeTintB = (curDef.glassTintRgb.third + skinTintColor.blue * skinTintColor.alpha * 0.45f).coerceIn(0f, 0.35f)
                r.recoilKick = recoilKick
                r.swayRollDeg = poseState.rollDeg * gyroScale
                r.swayPitchDeg = poseState.pitchDeg * gyroScale
                r.reloadProgress = combatEngine.reloadProgress
                r.switchProgress = combatEngine.switchProgress
            }
            if (particleEngine.activeCount > 0) {
                particleEngine.step(dt)
                particleFrameTick += 1L
            }
            damagePopups.removeAll { now - it.createdAtMs > 850L }
            if (lastElimination != null && now - lastEliminationAtMs > 2200L) {
                lastElimination = null
            }
            delay(16L)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0C0F))
            .pointerInput(hasCameraPermission) {
                detectTapGestures { offset ->
                    val nx = (offset.x / size.width).coerceIn(0f, 1f)
                    val ny = (offset.y / size.height).coerceIn(0f, 1f)
                    focusRingNorm = nx to ny
                    focusRingAlpha = 1.0f
                    if (hasCameraPermission) cameraController.tapToFocus(nx, ny)
                }
            }
            .pointerInput(activeTouchScale) {
                detectDragGestures { _, dragAmount ->
                    imuProvider.applyTouchDelta(
                        deltaYawDeg = -dragAmount.x * 0.14f * activeTouchScale,
                        deltaPitchDeg = dragAmount.y * 0.10f * activeTouchScale,
                    )
                }
            },
    ) {
        // 1) Zero-copy OpenGL ES 3.0 CameraX background pass
        if (hasCameraPermission) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    ArmaxCameraGlSurfaceView(ctx) { surfaceTexture ->
                        cameraController.bindToSurfaceTexture(
                            lifecycleOwner = lifecycleOwner,
                            surfaceTexture = surfaceTexture,
                        ) { proxy, rotDeg ->
                            val yPlane = proxy.planes.getOrNull(0) ?: return@bindToSurfaceTexture
                            visionFrame = visionTracker.analyzeYPlane(
                                yPlane = yPlane.buffer,
                                width = proxy.width,
                                height = proxy.height,
                                rowStride = yPlane.rowStride,
                                pixelStride = yPlane.pixelStride,
                            )
                            val uPlane = proxy.planes.getOrNull(1)
                            val vPlane = proxy.planes.getOrNull(2)
                            if (uPlane != null && vPlane != null) {
                                val bmp = MediaPipePoseLandmarkerEngine.yuvPlanesToBitmap(
                                    yBuf = yPlane.buffer,
                                    uBuf = uPlane.buffer,
                                    vBuf = vPlane.buffer,
                                    width = proxy.width,
                                    height = proxy.height,
                                    yRowStride = yPlane.rowStride,
                                    uvRowStride = uPlane.rowStride,
                                    uvPixelStride = uPlane.pixelStride,
                                    rotationDegrees = rotDeg,
                                    downsample = 2,
                                )
                                poseEngine.processAsync(bmp)
                            }
                        }
                    }.also { view ->
                        view.arRenderer.setQualityProfile(qualityProfile)
                        view.arRenderer.setBlasterBuild(blasterBuild)
                        glViewRef = view
                    }
                },
            )
        } else {
            TacticalParallaxLayer(
                normX = (poseState.yawDeg / 60f).coerceIn(-1f, 1f),
                normY = (poseState.pitchDeg / 40f).coerceIn(-1f, 1f),
                depthPx = if (qualityProfile == QualityProfile.LOW) 0f else 18f,
                modifier = Modifier.fillMaxSize(),
            ) {
                DepthGridFloor(lineColor = ArmaxColors.Cyan.copy(alpha = 0.16f))
            }
        }

        // 2) Full-screen AR Overlay Canvas: Magnified Pose Skeleton/Hitboxes + Live Mode Enemies + Scope Overlay + FX
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val c = center

            // Live 33-landmark Pose Skeleton & Hitboxes (transformed by active optical zoom!)
            if (showPoseOverlay) {
                magnifiedPeople.forEach { person ->
                    val r = person.regions
                    val teamColor = when {
                        person.explicitTeam == TeamSide.BLUE || (person.explicitTeam == TeamSide.NONE && person.hsvTeamHint == TeamSide.BLUE) -> ArmaxColors.Cyan
                        person.explicitTeam == TeamSide.RED || (person.explicitTeam == TeamSide.NONE && person.hsvTeamHint == TeamSide.RED) -> ArmaxColors.Crimson
                        else -> ArmaxColors.Amber
                    }

                    drawRect(
                        color = teamColor.copy(alpha = 0.45f),
                        topLeft = Offset(r.boundingBox.left * w, r.boundingBox.top * h),
                        size = Size(r.boundingBox.width * w, r.boundingBox.height * h),
                        style = Stroke(width = 2f),
                    )

                    if (r.torsoPolygon.size >= 3) {
                        val poly = Path().apply {
                            moveTo(r.torsoPolygon[0].x * w, r.torsoPolygon[0].y * h)
                            for (i in 1 until r.torsoPolygon.size) {
                                lineTo(r.torsoPolygon[i].x * w, r.torsoPolygon[i].y * h)
                            }
                            close()
                        }
                        drawPath(poly, teamColor.copy(alpha = 0.16f))
                        drawPath(poly, teamColor.copy(alpha = 0.85f), style = Stroke(width = 2.5f))
                    }

                    PoseLandmarkIndex.SKELETON_EDGES.forEach { (a, b) ->
                        val la = person.landmarks.getOrNull(a) ?: return@forEach
                        val lb = person.landmarks.getOrNull(b) ?: return@forEach
                        if (la.confidence >= poseMinConfidence && lb.confidence >= poseMinConfidence) {
                            drawLine(
                                color = Color.White.copy(alpha = 0.7f),
                                start = Offset(la.x * w, la.y * h),
                                end = Offset(lb.x * w, lb.y * h),
                                strokeWidth = 2f,
                            )
                        }
                    }

                    r.head?.let { head ->
                        drawCircle(
                            color = ArmaxColors.Amber.copy(alpha = 0.22f),
                            radius = head.radius * w,
                            center = Offset(head.centerX * w, head.centerY * h),
                        )
                        drawCircle(
                            color = ArmaxColors.Amber,
                            radius = head.radius * w,
                            center = Offset(head.centerX * w, head.centerY * h),
                            style = Stroke(width = 2.5f),
                        )
                    }
                }
            }

            // Live GameModeMatchEngine enemies (Bots, Zombies w/ walk/run/attack/boss, Drones w/ patterns/boss)
            if (magnifiedPeople.isEmpty() && !com.promyth74.armax.core.network.LanSessionHolder.isActive) {
                projectedModeEnemies.forEach { (enemy, proj) ->
                    val tx = proj.screenX * w
                    val ty = proj.screenY * h
                    if (proj.isVisible) {
                        val locked = AngularTargetProjector.isWithinHitReticle(proj, radius = 0.095f)
                        val isZombie = enemy.kind.name.startsWith("ZOMBIE")
                        val isDrone = enemy.kind.name.startsWith("DRONE")
                        val baseCol = when {
                            enemy.kind.isBoss -> Color(0xFFFF006E)
                            enemy.animState == com.promyth74.armax.core.game.EnemyAnimState.ATTACK -> ArmaxColors.Amber
                            isZombie -> Color(0xFF7AE582)
                            isDrone -> ArmaxColors.Cyan
                            enemy.team == TeamSide.RED -> ArmaxColors.Amber
                            else -> ArmaxColors.Crimson
                        }
                        val scaleMult = if (enemy.kind.isBoss) 1.55f else if (enemy.kind == com.promyth74.armax.core.game.EnemyKind.ZOMBIE_BRUTE) 1.25f else 1.0f
                        val half = (if (locked) 34f else 28f) * scaleMult * currentZoom.coerceIn(1f, 2.0f)
                        val spawnAlpha = if (enemy.animState == com.promyth74.armax.core.game.EnemyAnimState.SPAWNING) 0.45f else 0.92f
                        if (isDrone) {
                            // Flying diamond drone silhouette
                            val dPath = Path().apply {
                                moveTo(tx, ty - half * 0.7f)
                                lineTo(tx + half, ty)
                                lineTo(tx, ty + half * 0.7f)
                                lineTo(tx - half, ty)
                                close()
                            }
                            drawPath(dPath, baseCol.copy(alpha = 0.18f * spawnAlpha))
                            drawPath(dPath, baseCol.copy(alpha = spawnAlpha), style = Stroke(if (locked) 3.5f else 2.2f))
                            drawCircle(baseCol.copy(alpha = spawnAlpha), radius = half * 0.25f, center = Offset(tx, ty))
                        } else if (isZombie) {
                            // Zombie head + shoulders silhouette
                            drawCircle(baseCol.copy(alpha = 0.25f * spawnAlpha), radius = half * 0.42f, center = Offset(tx, ty - half * 0.45f))
                            drawCircle(baseCol.copy(alpha = spawnAlpha), radius = half * 0.42f, center = Offset(tx, ty - half * 0.45f), style = Stroke(2.5f))
                            drawRect(baseCol.copy(alpha = 0.20f * spawnAlpha), Offset(tx - half * 0.65f, ty - half * 0.05f), Size(half * 1.3f, half * 1.1f))
                            drawRect(baseCol.copy(alpha = spawnAlpha), Offset(tx - half * 0.65f, ty - half * 0.05f), Size(half * 1.3f, half * 1.1f), style = Stroke(if (locked) 3.5f else 2.2f))
                        } else {
                            // AI Bot tactical frame
                            drawRect(baseCol.copy(alpha = 0.16f * spawnAlpha), Offset(tx - half * 0.7f, ty - half), Size(half * 1.4f, half * 2f))
                            drawRect(baseCol.copy(alpha = spawnAlpha), Offset(tx - half * 0.7f, ty - half), Size(half * 1.4f, half * 2f), style = Stroke(if (locked) 3.5f else 2.2f))
                        }
                        // HP bar above enemy
                        val hpFrac = (enemy.hp.toFloat() / enemy.maxHp.toFloat()).coerceIn(0f, 1f)
                        drawRect(Color.Black.copy(alpha = 0.7f), Offset(tx - half, ty - half - 12f), Size(half * 2f, 5f))
                        drawRect(baseCol, Offset(tx - half, ty - half - 12f), Size(half * 2f * hpFrac, 5f))
                    } else {
                        val radius = minOf(w, h) * 0.42f
                        val ax = c.x + cos(proj.edgeArrowAngleRad.toDouble()).toFloat() * radius
                        val ay = c.y + sin(proj.edgeArrowAngleRad.toDouble()).toFloat() * radius
                        val deg = (proj.edgeArrowAngleRad * 180f / PI.toFloat()) + 90f
                        rotate(degrees = deg, pivot = Offset(ax, ay)) {
                            val arrow = Path().apply {
                                moveTo(ax, ay - 14f)
                                lineTo(ax - 10f, ay + 8f)
                                lineTo(ax + 10f, ay + 8f)
                                close()
                            }
                            drawPath(arrow, (if (enemy.kind.isBoss) ArmaxColors.Amber else ArmaxColors.Crimson).copy(alpha = 0.9f))
                        }
                    }
                }
            }

            // Camera-relative fallback silhouette (only when camera/GLES 3D blaster pass is unavailable)
            val swayX = (-poseState.rollDeg * 1.4f * activeGyroScale).coerceIn(-28f, 28f)
            val swayY = (recoilKick * 28f) + (poseState.pitchDeg * 0.4f * activeGyroScale).coerceIn(-18f, 18f)
            val baseX = if (adsActive) w * 0.5f + swayX * 0.3f else w * 0.70f + swayX
            val baseY = if (adsActive) h * 0.80f + swayY else h * 0.84f + swayY
            if (!hasCameraPermission && adsBlend < 0.7f) {
                val gunBody = Path().apply {
                    moveTo(baseX - 38f, baseY + 120f)
                    lineTo(baseX - 18f, baseY - 40f)
                    lineTo(baseX + 20f, baseY - 40f)
                    lineTo(baseX + 46f, baseY + 120f)
                    close()
                }
                drawPath(gunBody, Color(0xFF1A1E26).copy(alpha = (1f - adsBlend * 0.85f).coerceIn(0.15f, 0.92f)))
                drawPath(gunBody, ArmaxColors.SurfaceBorder, style = Stroke(2f))
                drawLine(ArmaxColors.Cyan.copy(alpha = 0.8f), Offset(baseX - 4f, baseY - 36f), Offset(baseX - 4f, baseY + 30f), 4f)
            }

            // Muzzle flash
            if (muzzleFlashAlpha > 0f) {
                val muzzleCenter = Offset(baseX, baseY - 46f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = muzzleFlashAlpha), ArmaxColors.Amber.copy(alpha = muzzleFlashAlpha * 0.7f), Color.Transparent),
                        center = muzzleCenter,
                        radius = 75f,
                    ),
                    radius = 75f,
                    center = muzzleCenter,
                )
            }

            // Pooled 2.5D Particle System
            if (particleFrameTick >= 0L) {
                particleEngine.activeParticles().forEach { p ->
                    val px = p.x * w
                    val py = p.y * h
                    val prevPx = p.prevX * w
                    val prevPy = p.prevY * h
                    val col = Color(p.argbColor).copy(alpha = p.alpha)
                    when (p.kind) {
                        ParticleKind.ENERGY_PROJECTILE -> {
                            drawLine(col, Offset(prevPx, prevPy), Offset(px, py), strokeWidth = p.currentSizePx)
                            drawCircle(Color.White.copy(alpha = p.alpha), radius = p.currentSizePx * 0.65f, center = Offset(px, py))
                        }
                        ParticleKind.MOTION_TRAIL -> {
                            drawLine(col.copy(alpha = p.alpha * 0.55f), Offset(prevPx, prevPy), Offset(px, py), strokeWidth = p.currentSizePx)
                        }
                        ParticleKind.EXPLOSION -> {
                            drawCircle(col, radius = p.currentSizePx, center = Offset(px, py), style = Stroke(width = 4f * p.alpha + 1f))
                        }
                        ParticleKind.SMOKE -> {
                            drawCircle(col.copy(alpha = p.alpha * 0.35f), radius = p.currentSizePx, center = Offset(px, py))
                        }
                        ParticleKind.MUZZLE_SPARK, ParticleKind.IMPACT_SPARK -> {
                            drawCircle(col, radius = p.currentSizePx, center = Offset(px, py))
                        }
                    }
                }
            }

            // Real optical scope overlay (all 11 scopes, skins, reticles) vs hip-fire crosshair
            if (adsBlend > 0.04f && activeScope != ScopeTier.IRON) {
                with(ScopeOverlayRenderer) {
                    drawScopeOverlay(
                        scopeTier = activeScope,
                        customization = scopeCustomization,
                        adsBlend = adsBlend,
                        activeZoom = currentZoom,
                        recoilKick = recoilKick,
                        qualityProfile = qualityProfile,
                    )
                }
            } else {
                val stanceSpread = (if (isCrouched) -5f else 0f) + (if (isSprinting) 9f else 0f) + (jumpArc * 10f)
                val gap = (crosshairConfig.gapPx + stanceSpread + (if (adsActive) -4f else 6f) + (recoilKick * 16f)).coerceAtLeast(3f)
                val len = (if (adsActive) 18f else 13f) * crosshairConfig.sizeScale
                val crossColor = Color(crosshairConfig.colorHex).copy(alpha = crosshairConfig.opacity)
                val thick = crosshairConfig.thicknessPx
                when (crosshairConfig.style) {
                    com.promyth74.armax.core.common.CrosshairStyle.TACTICAL_CROSS -> {
                        drawLine(crossColor, Offset(c.x - gap - len, c.y), Offset(c.x - gap, c.y), thick)
                        drawLine(crossColor, Offset(c.x + gap, c.y), Offset(c.x + gap + len, c.y), thick)
                        drawLine(crossColor, Offset(c.x, c.y - gap - len), Offset(c.x, c.y - gap), thick)
                        drawLine(crossColor, Offset(c.x, c.y + gap), Offset(c.x, c.y + gap + len), thick)
                    }
                    com.promyth74.armax.core.common.CrosshairStyle.PRECISION_DOT -> {
                        drawCircle(crossColor, radius = 4.5f * crosshairConfig.sizeScale, center = c)
                    }
                    com.promyth74.armax.core.common.CrosshairStyle.CIRCLE_DOT -> {
                        drawCircle(crossColor, radius = gap + len * 0.45f, center = c, style = Stroke(thick))
                    }
                    com.promyth74.armax.core.common.CrosshairStyle.CHEVRON -> {
                        drawLine(crossColor, Offset(c.x - len, c.y + len * 0.55f), c, thick)
                        drawLine(crossColor, c, Offset(c.x + len, c.y + len * 0.55f), thick)
                    }
                    com.promyth74.armax.core.common.CrosshairStyle.DYNAMIC_BRACKET -> {
                        drawLine(crossColor, Offset(c.x - gap, c.y - len), Offset(c.x - gap, c.y + len), thick)
                        drawLine(crossColor, Offset(c.x + gap, c.y - len), Offset(c.x + gap, c.y + len), thick)
                    }
                }
                if (crosshairConfig.showCenterDot) {
                    drawCircle(ArmaxColors.Crimson.copy(alpha = crosshairConfig.opacity), radius = 3f, center = c)
                }
            }

            // Hit marker X
            if (hitMarkerAlpha > 0f) {
                val hmCol = hitMarkerColor.copy(alpha = hitMarkerAlpha)
                drawLine(hmCol, Offset(c.x - 24f, c.y - 24f), Offset(c.x - 10f, c.y - 10f), 4f)
                drawLine(hmCol, Offset(c.x + 24f, c.y - 24f), Offset(c.x + 10f, c.y - 10f), 4f)
                drawLine(hmCol, Offset(c.x - 24f, c.y + 24f), Offset(c.x - 10f, c.y + 10f), 4f)
                drawLine(hmCol, Offset(c.x + 24f, c.y + 24f), Offset(c.x + 10f, c.y + 10f), 4f)
            }

            // Focus ring & damage vignette
            focusRingNorm?.takeIf { focusRingAlpha > 0f }?.let { pt ->
                drawCircle(ArmaxColors.Amber.copy(alpha = focusRingAlpha), radius = 30f, center = Offset(pt.first * w, pt.second * h), style = Stroke(2.5f))
            }
            if (damageVignetteAlpha > 0f) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, ArmaxColors.Crimson.copy(alpha = damageVignetteAlpha * 0.55f)),
                        center = c,
                        radius = size.maxDimension * 0.65f,
                    ),
                )
            }
        }

        // 2.5) Live Offline LAN Overlay OR 7-Mode Match HUD Overlay
        if (com.promyth74.armax.core.network.LanSessionHolder.isActive) {
            LanCombatOverlay(modifier = Modifier.fillMaxSize())
        } else {
            GameModeHudOverlay(
                engine = modeEngine,
                showScoreboard = showScoreboard,
                onToggleScoreboard = { showScoreboard = !showScoreboard },
                onCollectLoot = { lootId ->
                    if (modeEngine.collectLoot(lootId)) {
                        playSlot(com.promyth74.armax.core.common.AudioEventSlot.ITEM_PICKUP, SfxCue.ITEM_PICKUP)
                        pulse(com.promyth74.armax.core.common.HapticEvent.UI_BUTTON, 0.7f)
                        combatUiTick += 1L
                    }
                },
                onHeal = { item ->
                    if (modeEngine.useHealItem(item)) {
                        playSlot(com.promyth74.armax.core.common.AudioEventSlot.HEALING, SfxCue.HEAL_COMPLETE)
                        pulse(com.promyth74.armax.core.common.HapticEvent.UI_BUTTON, 0.8f)
                        emitPopup("USING ${item.label.uppercase()} (${item.channelSeconds}s)", ArmaxColors.Cyan)
                        combatUiTick += 1L
                    }
                },
                onPlayAgain = {
                    showScoreboard = false
                    showInventory = false
                    matchNonce += 1
                },
                onExit = onExit,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // 3) Popups & Elimination Banner
        damagePopups.lastOrNull()?.let { pop ->
            Text(
                text = pop.text,
                color = pop.color,
                fontSize = 14.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 86.dp),
            )
        }
        lastElimination?.let { elim ->
            Text(
                text = elim.message,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.4.sp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 54.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(ArmaxColors.Crimson.copy(alpha = 0.92f))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }

        // 4) Top Telemetry & Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HudBadge("${resolvedBackend.capabilities.backendName.uppercase()} • ${resolvedBackend.capabilities.trackingSpace.badge}", ArmaxColors.Amber)
                    HudBadge("POSE ${poseSnapshot.status.label} (${poseSnapshot.inferenceTimeMs}ms)", ArmaxColors.Cyan)
                    HudBadge("SCORE $score • T-${playerTeam.label}", ArmaxColors.TextPrimary)
                    if (adsBlend > 0.1f) {
                        HudBadge("${"%.1f".format(currentZoom)}X • FOV ${"%.0f".format(effectiveFovH)}°", Color(scopeCustomization.reticleColor.argb))
                    }
                }
                Text(
                    text = "Tracked=${magnifiedPeople.size} • 2D screen-space estimate (not metric depth) • ADS=${adsControlMode.label} • SENS ${"%.2f".format(activeTouchScale)}x • CV ${"%.0f".format(cameraState.processedFps)} FPS",
                    color = ArmaxColors.TextSecondary,
                    fontSize = 9.sp,
                )
                if (!hasCameraPermission) {
                    Text("Camera permission denied — fallback arena active (drag to aim).", color = ArmaxColors.Crimson, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (cameraState.hasTorch) {
                    HudControlPill(if (cameraState.torchEnabled) "TORCH ON" else "TORCH", cameraState.torchEnabled) {
                        cameraController.setTorchEnabled(!cameraState.torchEnabled)
                    }
                }
                if (cameraState.supportsExposureCompensation) {
                    HudControlPill("EV-", false) { cameraController.setExposureDelta(-1) }
                    HudControlPill("EV+", false) { cameraController.setExposureDelta(+1) }
                }
                HudControlPill(
                    text = "MAP",
                    active = showTacticalMap,
                ) {
                    showTacticalMap = !showTacticalMap
                }
                HudControlPill(
                    text = "BAG ${modeEngine.inventory.usedWeight}/${modeEngine.inventory.maxCapacity}",
                    active = showInventory,
                ) {
                    showInventory = !showInventory
                    inventoryFeedback = null
                    combatUiTick += 1L
                }
                HudControlPill("PAUSE", isPaused) { isPaused = !isPaused }
                HudControlPill("EXIT", false, onExit)
            }
        }

        // 4.5) Active Medical Channel Bar (visible during gameplay when drawer closed)
        modeEngine.inventory.activeChannel?.takeIf { !showInventory }?.let { ch ->
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 54.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(ArmaxColors.Carbon.copy(alpha = 0.92f))
                    .border(1.dp, ArmaxColors.Cyan, RoundedCornerShape(4.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "${ch.healItem.label.uppercase()} ${(ch.progress * 100).toInt()}%",
                    color = ArmaxColors.Cyan,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                )
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { ch.progress },
                    modifier = Modifier.width(120.dp).height(5.dp).clip(RoundedCornerShape(2.dp)),
                    color = ArmaxColors.Cyan,
                    trackColor = ArmaxColors.SurfaceElevated,
                )
                Text(
                    text = "CANCEL",
                    color = ArmaxColors.Crimson,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.clickable {
                        modeEngine.cancelMedical()
                        emitPopup("HEAL CANCELLED", ArmaxColors.Amber)
                        combatUiTick += 1L
                    },
                )
            }
        }

        // 5) Bottom-Left Vitals, Active Weapon & Optic Telemetry
        HolographicPanel(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(18.dp),
            accentColor = if (modeEngine.playerLifeState == LifeState.ELIMINATED || playerVitals.lifeState == LifeState.ELIMINATED) ArmaxColors.Crimson else Color(activeSkin.accentArgb),
            lowEndMode = qualityProfile == QualityProfile.LOW,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "HP ${modeEngine.playerHp}  •  SHD ${modeEngine.playerShield}  •  ARM ${modeEngine.playerArmor}  •  BST ${modeEngine.playerBoost}",
                    color = when {
                        modeEngine.playerLifeState == LifeState.ELIMINATED -> ArmaxColors.Crimson
                        modeEngine.playerDowned -> ArmaxColors.Amber
                        else -> ArmaxColors.Cyan
                    },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                )
                Text(
                    text = "${activeWeapon.code} ${activeWeapon.name} (${activeWeapon.fireMode.label}) • ${activeSkin.displayName}",
                    color = ArmaxColors.TextPrimary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                )
                val blurLabel = if (!scopeCustomization.blurEnabled || qualityProfile == QualityProfile.LOW) "BLUR OFF" else if (qualityProfile == QualityProfile.BALANCED) "BLUR 4-TAP" else "BLUR 8-TAP"
                Text(
                    text = "OPTIC ${scopeDef.displayName} (${"%.1f".format(targetZoom)}x) • $blurLabel • FX ${particleEngine.activeCount}/${particleEngine.capacity}",
                    color = ArmaxColors.TextSecondary,
                    fontSize = 9.sp,
                )
            }
        }

        // 6) Bottom-Right Fire / ADS (Tap/Hold/Hybrid) / Variable Zoom / Reload / Switch / Respawn
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (playerVitals.lifeState == LifeState.ELIMINATED) {
                HudControlPill("RESPAWN", true) {
                    combatEngine.respawn()
                    glViewRef?.arRenderer?.setBlasterBuild(combatEngine.activeSlot.build)
                    playSlot(com.promyth74.armax.core.common.AudioEventSlot.REVIVING, SfxCue.REVIVE_TICK)
                    pulse(com.promyth74.armax.core.common.HapticEvent.UI_BUTTON, 0.9f)
                    emitPopup("RESPAWNED", ArmaxColors.Cyan)
                    combatUiTick += 1L
                }
            } else {
                if (scopeDef.isVariableZoom && adsActive) {
                    HudControlPill("ZOOM ${"%.1f".format(targetZoom)}X", true) {
                        cycleVariableZoom()
                    }
                }
                HudControlPill("HIT -35", false) {
                    val state = combatEngine.applyIncomingDamage(35)
                    modeEngine.applyDamageToPlayer(35)
                    damageVignetteAlpha = 0.9f
                    pulse(com.promyth74.armax.core.common.HapticEvent.TAKE_DAMAGE)
                    if (state == LifeState.ELIMINATED || modeEngine.playerLifeState == LifeState.ELIMINATED) {
                        playSlot(com.promyth74.armax.core.common.AudioEventSlot.KILL_NOTIFY, SfxCue.TAG_ELIMINATED)
                        emitPopup("ELIMINATED!", ArmaxColors.Crimson)
                    } else if (modeEngine.playerDowned) {
                        playSlot(com.promyth74.armax.core.common.AudioEventSlot.ENEMY_SOUND, SfxCue.ENEMY_ALERT)
                        emitPopup("KNOCKED (DBNO)!", ArmaxColors.Amber)
                    }
                    combatUiTick += 1L
                }
                HudControlPill("SWAP ${secondaryWeapon.code}", false) {
                    if (combatEngine.switchWeapon()) {
                        playSlot(com.promyth74.armax.core.common.AudioEventSlot.WEAPON_SWITCH, SfxCue.WEAPON_SWITCH)
                        pulse(com.promyth74.armax.core.common.HapticEvent.UI_BUTTON, 0.6f)
                        glViewRef?.arRenderer?.setBlasterBuild(combatEngine.activeSlot.build)
                        combatUiTick += 1L
                    }
                }
                val reloadLabel = if (combatEngine.reloadProgress > 0f) {
                    "RLD ${(combatEngine.reloadProgress * 100).toInt()}%"
                } else {
                    "RELOAD"
                }
                HudControlPill(reloadLabel, activeSlot.isEmpty || combatEngine.reloadProgress > 0f) {
                    if (combatEngine.startReload()) {
                        playSlot(com.promyth74.armax.core.common.AudioEventSlot.RELOAD, SfxCue.RELOAD)
                        combatUiTick += 1L
                    }
                }

                // ADS button honoring TAP / HOLD / HYBRID control modes
                Text(
                    text = if (adsActive) "ADS ${"%.1f".format(targetZoom)}X" else "ADS (${adsControlMode.label})",
                    color = if (adsActive) ArmaxColors.Obsidian else ArmaxColors.TextPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (adsActive) ArmaxColors.Amber else ArmaxColors.Carbon.copy(alpha = 0.86f))
                        .border(1.dp, if (adsActive) ArmaxColors.Amber else ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                        .pointerInput(adsControlMode, adsActive) {
                            when (adsControlMode) {
                                AdsControlMode.TAP -> {
                                    detectTapGestures { setAdsTarget(!adsActive) }
                                }
                                AdsControlMode.HOLD -> {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false)
                                        setAdsTarget(true)
                                        waitForUpOrCancellation()
                                        setAdsTarget(false)
                                    }
                                }
                                AdsControlMode.HYBRID -> {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false)
                                        val downAt = System.currentTimeMillis()
                                        val wasActive = adsActive
                                        setAdsTarget(true)
                                        waitForUpOrCancellation()
                                        val heldMs = System.currentTimeMillis() - downAt
                                        if (heldMs >= 260L) {
                                            setAdsTarget(false)
                                        } else {
                                            setAdsTarget(!wasActive)
                                        }
                                    }
                                }
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                )

                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(ArmaxColors.Crimson.copy(alpha = 0.9f))
                        .border(2.dp, Color.White.copy(alpha = 0.78f), CircleShape)
                        .clickable { fireShot() },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("FIRE", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
                        Text("${activeSlot.magAmmo}/${activeSlot.magCapacity}", color = Color.White.copy(alpha = 0.95f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text("RES ${activeSlot.reserveAmmo}", color = Color.White.copy(alpha = 0.75f), fontSize = 7.sp)
                    }
                }
            }
        }

        // 7) Interactive Survival Pack / Inventory / Crates / Revive & Recall Drawer
        if (showInventory) {
            InventoryDrawerOverlay(
                engine = modeEngine,
                statusMessage = inventoryFeedback,
                onActionFeedback = { msg, color ->
                    inventoryFeedback = msg
                    emitPopup(msg, color)
                },
                onMutated = { combatUiTick += 1L },
                onClose = {
                    showInventory = false
                    combatUiTick += 1L
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // 7.5) Live Compass Strip (honors RadarSettings)
        if (radarSettings.compassEnabled && hudLayout.placementOf(com.promyth74.armax.core.common.HudControlId.COMPASS).visible) {
            CompassStrip(
                yawDeg = poseState.yawDeg,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 2.dp),
            )
        }

        // 7.6) Live Tactical Radar Mini-Map (honors RadarSettings & HudLayoutConfig)
        if (radarSettings.radarEnabled && hudLayout.placementOf(com.promyth74.armax.core.common.HudControlId.RADAR).visible) {
            TacticalRadarMiniMap(
                engine = modeEngine,
                yawDeg = poseState.yawDeg,
                radarSettings = radarSettings,
                onClick = { showTacticalMap = true },
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 14.dp, bottom = 56.dp),
            )
        }

        // 7.7) Real Stance & Mobility Controls (JUMP / CROUCH / SPRINT — affect crosshair spread, recoil & HUD feedback)
        if (!showInventory && !isPaused && modeEngine.phase == com.promyth74.armax.core.game.MatchLifecyclePhase.ACTIVE) {
            Row(
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 16.dp, top = 80.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                HudControlPill(if (isSprinting) "SPRINT ON" else "SPRINT", isSprinting) {
                    isSprinting = !isSprinting
                    if (isSprinting) isCrouched = false
                    emitPopup(if (isSprinting) "SPRINTING" else "WALKING", ArmaxColors.Cyan)
                }
                HudControlPill(if (isCrouched) "CROUCHED" else "CROUCH", isCrouched) {
                    isCrouched = !isCrouched
                    if (isCrouched) isSprinting = false
                    emitPopup(if (isCrouched) "CROUCH (TIGHT SPREAD)" else "STANDING", ArmaxColors.Amber)
                }
                HudControlPill("JUMP", jumpArc > 0.1f) {
                    jumpArc = 1.0f
                    isCrouched = false
                    emitPopup("JUMP", ArmaxColors.Cyan)
                }
            }
        }

        // 8) Tactical Map Overlay
        if (showTacticalMap) {
            TacticalMapOverlay(
                engine = modeEngine,
                radarSettings = radarSettings,
                onClose = { showTacticalMap = false },
            )
        }

        // 9) Pause Menu Overlay (actually freezes modeEngine.step())
        if (isPaused) {
            PauseMenuOverlay(
                modeTitle = "${modeEngine.effectiveMode.title} • ${modeEngine.map.name}",
                onResume = { isPaused = false },
                onOpenInventory = {
                    isPaused = false
                    showInventory = true
                },
                onOpenHudEditor = {
                    isPaused = false
                    onOpenHudEditor()
                },
                onOpenSettings = {
                    isPaused = false
                    onOpenSettings()
                },
                onRestart = {
                    isPaused = false
                    showStatsOverlay = false
                    showResultsScreen = false
                    matchNonce += 1
                },
                onExit = onExit,
            )
        }

        // 10) Victory / Defeat, Stats & Results Overlays
        if (modeEngine.phase == com.promyth74.armax.core.game.MatchLifecyclePhase.FINISHED) {
            val outcome = modeEngine.rewards?.outcomeLabel ?: ""
            val isVictory = outcome.contains("VICTORY", ignoreCase = true) || outcome.contains("WIN", ignoreCase = true) || outcome.contains("#1")
            when {
                showResultsScreen -> MatchResultsScreen(
                    engine = modeEngine,
                    onContinue = onExit,
                    onPlayAgain = {
                        showResultsScreen = false
                        showStatsOverlay = false
                        matchNonce += 1
                    },
                )
                showStatsOverlay -> MatchStatsOverlay(
                    engine = modeEngine,
                    onClose = { showStatsOverlay = false },
                )
                else -> MatchOutcomeOverlay(
                    engine = modeEngine,
                    isVictory = isVictory,
                    onOpenStats = { showStatsOverlay = true },
                    onOpenResults = { showResultsScreen = true },
                    onPlayAgain = { matchNonce += 1 },
                    onExit = onExit,
                )
            }
        }
    }
}

@Composable
private fun HudBadge(text: String, color: Color) {
    Text(
        text = text,
        color = color,
        fontSize = 9.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = 0.6.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(ArmaxColors.Carbon.copy(alpha = 0.86f))
            .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(3.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp),
    )
}

@Composable
private fun HudControlPill(text: String, active: Boolean, onClick: () -> Unit) {
    Text(
        text = text,
        color = if (active) ArmaxColors.Obsidian else ArmaxColors.TextPrimary,
        fontSize = 10.sp,
        fontWeight = FontWeight.Black,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (active) ArmaxColors.Amber else ArmaxColors.Carbon.copy(alpha = 0.86f))
            .border(1.dp, if (active) ArmaxColors.Amber else ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 7.dp),
    )
}
