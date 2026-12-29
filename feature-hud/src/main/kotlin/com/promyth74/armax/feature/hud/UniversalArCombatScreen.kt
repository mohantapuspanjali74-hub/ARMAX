package com.promyth74.armax.feature.hud

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import com.promyth74.armax.core.camera.ArmaxPermissionHelper
import com.promyth74.armax.core.camera.CameraStreamConfig
import com.promyth74.armax.core.camera.CameraXArmaxController
import com.promyth74.armax.core.common.ArMode
import com.promyth74.armax.core.common.DeviceProfile
import com.promyth74.armax.core.common.QualityProfile
import com.promyth74.armax.core.game.BlasterBuild
import com.promyth74.armax.core.game.CombatHitZone
import com.promyth74.armax.core.game.EliminationNotification
import com.promyth74.armax.core.game.HitboxConfig
import com.promyth74.armax.core.game.LocalMatchAuthority
import com.promyth74.armax.core.game.ScopeTier
import com.promyth74.armax.core.game.TeamSide
import com.promyth74.armax.core.game.WeaponCatalog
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
    val particleEngine = remember { ParticleSystemEngine(qualityProfile.maxParticles) }
    var particleFrameTick by remember { mutableLongStateOf(0L) }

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
    var ammo by remember(weaponStats.magCapacity) { mutableIntStateOf(weaponStats.magCapacity) }
    var score by remember { mutableIntStateOf(0) }
    var adsActive by remember { mutableStateOf(false) }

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

    // Angular fallback targets when no human is detected in the camera feed
    val targets = remember {
        mutableStateListOf(
            AngularTarget("d1", "DRONE-A", bearingDeg = 0f, elevationDeg = 3f, hp = 100, maxHp = 100),
            AngularTarget("d2", "DRONE-B", bearingDeg = -48f, elevationDeg = 6f, hp = 100, maxHp = 100),
            AngularTarget("d3", "DRONE-C", bearingDeg = 55f, elevationDeg = -4f, hp = 100, maxHp = 100),
        )
    }

    var glViewRef by remember { mutableStateOf<ArmaxCameraGlSurfaceView?>(null) }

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

    LaunchedEffect(adsActive, scopeTier) {
        glViewRef?.arRenderer?.scopeZoom = if (adsActive) scopeTier.zoomFactor.coerceAtLeast(1.25f) else 1.0f
        glViewRef?.arRenderer?.dimFactor = if (adsActive && scopeTier != ScopeTier.IRON) 0.92f else 1.0f
        glViewRef?.arRenderer?.adsBlend = if (adsActive) 1.0f else 0.0f
    }

    LaunchedEffect(blasterBuild, qualityProfile) {
        particleEngine.applyQualityProfile(qualityProfile)
        glViewRef?.arRenderer?.setBlasterBuild(blasterBuild)
        glViewRef?.arRenderer?.setQualityProfile(qualityProfile)
    }

    DisposableEffect(Unit) {
        onDispose {
            cameraController.release()
            poseEngine.stop()
            backendManager.stop()
            glViewRef?.releaseRenderer()
            visionTracker.reset()
            particleEngine.clear()
        }
    }

    // 60 Hz UI animation, particle physics & IMU loop
    LaunchedEffect(Unit) {
        while (true) {
            poseState = imuProvider.currentPose()
            if (muzzleFlashAlpha > 0f) muzzleFlashAlpha = (muzzleFlashAlpha - 0.18f).coerceAtLeast(0f)
            if (hitMarkerAlpha > 0f) hitMarkerAlpha = (hitMarkerAlpha - 0.08f).coerceAtLeast(0f)
            if (damageVignetteAlpha > 0f) damageVignetteAlpha = (damageVignetteAlpha - 0.045f).coerceAtLeast(0f)
            if (recoilKick > 0f) recoilKick = (recoilKick - 0.12f).coerceAtLeast(0f)
            if (focusRingAlpha > 0f) focusRingAlpha = (focusRingAlpha - 0.04f).coerceAtLeast(0f)
            glViewRef?.arRenderer?.let { r ->
                r.recoilKick = recoilKick
                r.swayRollDeg = poseState.rollDeg
                r.swayPitchDeg = poseState.pitchDeg
            }
            if (particleEngine.activeCount > 0) {
                particleEngine.step(0.016f)
                particleFrameTick += 1L
            }
            val now = System.currentTimeMillis()
            damagePopups.removeAll { now - it.createdAtMs > 850L }
            if (lastElimination != null && now - lastEliminationAtMs > 2200L) {
                lastElimination = null
            }
            delay(16L)
        }
    }

    val effectiveFovH = (66f / if (adsActive) scopeTier.zoomFactor.coerceAtLeast(1.1f) else 1.0f)
    val effectiveFovV = (40f / if (adsActive) scopeTier.zoomFactor.coerceAtLeast(1.1f) else 1.0f)
    val projectedTargets = targets.map { t ->
        AngularTargetProjector.project(t, poseState.yawDeg, poseState.pitchDeg, effectiveFovH, effectiveFovV)
    }

    fun emitPopup(text: String, color: Color) {
        popupCounter += 1L
        damagePopups.add(DamagePopup(popupCounter, text, color, System.currentTimeMillis()))
    }

    fun fireShot() {
        if (ammo <= 0) return
        ammo -= 1
        muzzleFlashAlpha = if (reducedFlashEnabled) 0.35f else 0.9f
        recoilKick = 1.0f
        haptics.pulseFire(hapticsEnabled)
        val muzzleNx = if (adsActive) 0.50f else 0.70f
        val muzzleNy = if (adsActive) 0.72f else 0.75f
        particleEngine.spawnShot(
            muzzleX = muzzleNx,
            muzzleY = muzzleNy,
            targetX = 0.50f,
            targetY = 0.50f,
            reducedFlash = reducedFlashEnabled,
        )
        particleFrameTick += 1L
        val now = System.currentTimeMillis()

        // Priority 1: 9-step offline MediaPipe Pose hit registration against live humans
        if (poseSnapshot.trackedPeople.isNotEmpty()) {
            val hitEvent = hitResolver.resolveShot(
                crosshairX = 0.5f,
                crosshairY = 0.5f,
                trackedPeople = poseSnapshot.trackedPeople,
                weaponStats = weaponStats,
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
                    val elim = matchAuthority.submitHit(hitEvent)
                    hitMarkerColor = if (hitEvent.isCrit) ArmaxColors.Amber else Color.White
                    hitMarkerAlpha = 1.0f
                    haptics.pulseHit(hapticsEnabled, hitEvent.isCrit)
                    score += if (hitEvent.isCrit) 150 else 75
                    if (elim != null) {
                        particleEngine.spawnElimination(0.5f, 0.5f)
                        lastElimination = elim
                        lastEliminationAtMs = now
                    } else {
                        particleEngine.spawnHit(0.5f, 0.5f, isCrit = hitEvent.isCrit)
                    }
                    emitPopup(
                        text = if (hitEvent.isCrit) "HEADSHOT ${hitEvent.damage}" else "${hitEvent.hitZone.label} ${hitEvent.damage}",
                        color = hitMarkerColor,
                    )
                }
                return
            }
        }

        // Priority 2: Angular camera-relative training drone fallback
        val droneHit = projectedTargets.firstOrNull { AngularTargetProjector.isWithinHitReticle(it) }
        if (droneHit != null) {
            val isCrit = AngularTargetProjector.isWithinHitReticle(droneHit, radius = 0.045f)
            val dmg = if (isCrit) (weaponStats.damage * 2) else weaponStats.damage
            hitMarkerColor = if (isCrit) ArmaxColors.Amber else Color.White
            hitMarkerAlpha = 1.0f
            haptics.pulseHit(hapticsEnabled, isCrit)
            score += if (isCrit) 150 else 75
            emitPopup(if (isCrit) "CRIT $dmg" else "$dmg", hitMarkerColor)
            val idx = targets.indexOfFirst { it.id == droneHit.target.id }
            if (idx >= 0) {
                val nextHp = targets[idx].hp - dmg
                if (nextHp <= 0) {
                    particleEngine.spawnElimination(droneHit.screenX, droneHit.screenY)
                    val newBearing = ((targets[idx].bearingDeg + 115f) % 360f) - 180f
                    targets[idx] = targets[idx].copy(bearingDeg = newBearing, hp = targets[idx].maxHp)
                    lastElimination = EliminationNotification(idx + 1, TeamSide.NONE, if (isCrit) CombatHitZone.HEAD else CombatHitZone.TORSO, now, "DRONE ELIMINATED • +150")
                    lastEliminationAtMs = now
                } else {
                    particleEngine.spawnHit(droneHit.screenX, droneHit.screenY, isCrit = isCrit)
                    targets[idx] = targets[idx].copy(hp = nextHp)
                }
            }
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
            .pointerInput(Unit) {
                detectDragGestures { _, dragAmount ->
                    imuProvider.applyTouchDelta(
                        deltaYawDeg = -dragAmount.x * 0.14f,
                        deltaPitchDeg = dragAmount.y * 0.10f,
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
                                    downsample = if (qualityProfile == QualityProfile.LOW) 2 else 2,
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

        // 2) Full-screen AR Overlay Canvas: Pose Skeleton/Hitboxes + Angular Targets + Crosshair + FX
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val c = center

            // Live 33-landmark Pose Skeleton & Head/Torso/Limb Hitboxes (SCREEN_SPACE_2D)
            if (showPoseOverlay) {
                poseSnapshot.trackedPeople.forEach { person ->
                    val r = person.regions
                    val teamColor = when {
                        person.explicitTeam == TeamSide.BLUE || (person.explicitTeam == TeamSide.NONE && person.hsvTeamHint == TeamSide.BLUE) -> ArmaxColors.Cyan
                        person.explicitTeam == TeamSide.RED || (person.explicitTeam == TeamSide.NONE && person.hsvTeamHint == TeamSide.RED) -> ArmaxColors.Crimson
                        else -> ArmaxColors.Amber
                    }

                    // Bounding box
                    drawRect(
                        color = teamColor.copy(alpha = 0.45f),
                        topLeft = Offset(r.boundingBox.left * w, r.boundingBox.top * h),
                        size = Size(r.boundingBox.width * w, r.boundingBox.height * h),
                        style = Stroke(width = 2f),
                    )

                    // Torso polygon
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

                    // Skeleton edges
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

                    // Head hitbox circle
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

            // Projected angular training targets when no human tracked
            if (poseSnapshot.trackedPeople.isEmpty()) {
                projectedTargets.forEach { proj ->
                    val tx = proj.screenX * w
                    val ty = proj.screenY * h
                    if (proj.isVisible) {
                        val locked = AngularTargetProjector.isWithinHitReticle(proj)
                        val boxColor = if (locked) ArmaxColors.Amber else ArmaxColors.Crimson
                        val half = if (locked) 34f else 28f
                        drawRect(boxColor.copy(alpha = 0.14f), Offset(tx - half, ty - half), Size(half * 2f, half * 2f))
                        drawRect(boxColor, Offset(tx - half, ty - half), Size(half * 2f, half * 2f), style = Stroke(if (locked) 3f else 2f))
                        val hpFrac = (proj.target.hp.toFloat() / proj.target.maxHp.toFloat()).coerceIn(0f, 1f)
                        drawRect(Color.Black.copy(alpha = 0.65f), Offset(tx - half, ty - half - 10f), Size(half * 2f, 5f))
                        drawRect(ArmaxColors.Cyan, Offset(tx - half, ty - half - 10f), Size(half * 2f * hpFrac, 5f))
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
                            drawPath(arrow, ArmaxColors.Crimson.copy(alpha = 0.9f))
                        }
                    }
                }
            }

            // Camera-relative fallback silhouette (only when camera/GLES 3D blaster pass is unavailable)
            val swayX = (-poseState.rollDeg * 1.4f).coerceIn(-28f, 28f)
            val swayY = (recoilKick * 28f) + (poseState.pitchDeg * 0.4f).coerceIn(-18f, 18f)
            val baseX = if (adsActive) w * 0.5f + swayX * 0.3f else w * 0.70f + swayX
            val baseY = if (adsActive) h * 0.80f + swayY else h * 0.84f + swayY
            if (!hasCameraPermission) {
                val gunBody = Path().apply {
                    moveTo(baseX - 38f, baseY + 120f)
                    lineTo(baseX - 18f, baseY - 40f)
                    lineTo(baseX + 20f, baseY - 40f)
                    lineTo(baseX + 46f, baseY + 120f)
                    close()
                }
                drawPath(gunBody, Color(0xFF1A1E26).copy(alpha = if (adsActive) 0.55f else 0.92f))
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

            // Pooled 2.5D Particle System (sparks, energy projectiles, trails, smoke, shockwaves)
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

            // Dynamic Crosshair & Scope Ring
            val gap = (if (adsActive) 8f else 18f) + (recoilKick * 16f)
            val len = if (adsActive) 22f else 15f
            val crossColor = if (adsActive) ArmaxColors.Amber else ArmaxColors.Cyan
            drawLine(crossColor, Offset(c.x - gap - len, c.y), Offset(c.x - gap, c.y), 3f)
            drawLine(crossColor, Offset(c.x + gap, c.y), Offset(c.x + gap + len, c.y), 3f)
            drawLine(crossColor, Offset(c.x, c.y - gap - len), Offset(c.x, c.y - gap), 3f)
            drawLine(crossColor, Offset(c.x, c.y + gap), Offset(c.x, c.y + gap + len), 3f)
            drawCircle(ArmaxColors.Crimson, radius = 3f, center = c)
            if (adsActive && scopeTier != ScopeTier.IRON) {
                drawCircle(crossColor.copy(alpha = 0.55f), radius = size.minDimension * 0.34f, center = c, style = Stroke(3f))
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
                }
                Text(
                    text = "Tracked=${poseSnapshot.trackedPeople.size} • 2D screen-space estimate (not metric depth) • FF=${if (friendlyFireEnabled) "ON" else "OFF"} • CV ${"%.0f".format(cameraState.processedFps)} FPS",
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
                HudControlPill("EXIT", false, onExit)
            }
        }

        // 5) Bottom-Left Vitals & Weapon Info
        HolographicPanel(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(18.dp),
            accentColor = ArmaxColors.Cyan,
            lowEndMode = qualityProfile == QualityProfile.LOW,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text("HP 100  •  ARMOR 50  •  ELIM ${matchAuthority.totalEliminations}", color = ArmaxColors.Cyan, fontSize = 11.sp, fontWeight = FontWeight.Black)
                Text("$weaponName • ${scopeTier.label} (${scopeTier.zoomFactor}x) • FX ${particleEngine.activeCount}/${particleEngine.capacity}", color = ArmaxColors.TextSecondary, fontSize = 10.sp)
            }
        }

        // 6) Bottom-Right Fire / ADS / Reload
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HudControlPill("RELOAD", ammo == 0) { ammo = weaponStats.magCapacity }
            HudControlPill(if (adsActive) "ADS ON" else "ADS", adsActive) { adsActive = !adsActive }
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
                    Text("FIRE", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
                    Text("$ammo/${weaponStats.magCapacity}", color = Color.White.copy(alpha = 0.92f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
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
