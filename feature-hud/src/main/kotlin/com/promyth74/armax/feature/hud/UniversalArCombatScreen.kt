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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import com.promyth74.armax.core.game.ScopeTier
import com.promyth74.armax.core.render.ArmaxCameraGlSurfaceView
import com.promyth74.armax.core.theme.ArmaxColors
import com.promyth74.armax.core.tracking.AngularTarget
import com.promyth74.armax.core.tracking.AngularTargetProjector
import com.promyth74.armax.core.tracking.ArBackendManager
import com.promyth74.armax.core.tracking.ImuTrackingProvider
import com.promyth74.armax.core.tracking.PoseState
import com.promyth74.armax.core.vision.ScreenSpaceLuminanceTracker
import com.promyth74.armax.core.vision.ScreenSpaceVisionFrame
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class DamagePopup(val id: Long, val value: Int, val isCrit: Boolean, val createdAtMs: Long)

/**
 * Full-screen Landscape CameraX + OpenGL ES 3.0 Universal AR Combat Screen.
 * Explicitly separates 2D/3DoF Universal AR from optional 6DoF ARCore world space.
 */
@Composable
fun UniversalArCombatScreen(
    weaponName: String,
    damagePerShot: Int,
    maxAmmo: Int,
    scopeTier: ScopeTier,
    arMode: ArMode,
    qualityProfile: QualityProfile,
    deviceProfile: DeviceProfile,
    reducedFlashEnabled: Boolean,
    hapticsEnabled: Boolean,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val hasCameraPermission = ArmaxPermissionHelper.hasCameraPermission(context)

    val cameraController = remember { CameraXArmaxController(context) }
    val visionTracker = remember { ScreenSpaceLuminanceTracker() }
    val imuProvider = remember { ImuTrackingProvider(context) }
    val backendManager = remember(deviceProfile) { ArBackendManager(deviceProfile, imuProvider) }
    val haptics = remember { ArmaxHapticsController(context) }

    val cameraState by cameraController.runtimeState.collectAsState()
    val resolvedBackend = remember(arMode, deviceProfile) { backendManager.activate(arMode) }

    var poseState by remember { mutableStateOf(PoseState(source = imuProvider.activeSource)) }
    var visionFrame by remember { mutableStateOf(ScreenSpaceVisionFrame()) }
    var ammo by remember(maxAmmo) { mutableIntStateOf(maxAmmo) }
    var score by remember { mutableIntStateOf(0) }
    var adsActive by remember { mutableStateOf(false) }

    // Screen-space VFX state
    var muzzleFlashAlpha by remember { mutableFloatStateOf(0f) }
    var hitMarkerAlpha by remember { mutableFloatStateOf(0f) }
    var hitMarkerIsCrit by remember { mutableStateOf(false) }
    var damageVignetteAlpha by remember { mutableFloatStateOf(0f) }
    var recoilKick by remember { mutableFloatStateOf(0f) }
    var focusRingNorm by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var focusRingAlpha by remember { mutableFloatStateOf(0f) }
    var popupCounter by remember { mutableLongStateOf(0L) }
    val damagePopups = remember { mutableStateListOf<DamagePopup>() }

    // Camera-relative 2D/2.5D angular training targets (Universal AR)
    val targets = remember {
        mutableStateListOf(
            AngularTarget("d1", "DRONE-A", bearingDeg = 0f, elevationDeg = 3f, hp = 100, maxHp = 100),
            AngularTarget("d2", "DRONE-B", bearingDeg = -48f, elevationDeg = 6f, hp = 100, maxHp = 100),
            AngularTarget("d3", "DRONE-C", bearingDeg = 55f, elevationDeg = -4f, hp = 100, maxHp = 100),
        )
    }

    var glViewRef by remember { mutableStateOf<ArmaxCameraGlSurfaceView?>(null) }

    // Configure CameraX resolution cap from active adaptive profile
    LaunchedEffect(qualityProfile) {
        cameraController.configure(CameraStreamConfig.fromQuality(qualityProfile))
    }

    // Update GL shader zoom when toggling ADS
    LaunchedEffect(adsActive, scopeTier, visionFrame.isLowLight) {
        glViewRef?.arRenderer?.scopeZoom = if (adsActive) scopeTier.zoomFactor.coerceAtLeast(1.25f) else 1.0f
        glViewRef?.arRenderer?.dimFactor = if (adsActive && scopeTier != ScopeTier.IRON) 0.92f else 1.0f
    }

    // Lifecycle cleanup
    DisposableEffect(Unit) {
        onDispose {
            cameraController.release()
            backendManager.stop()
            glViewRef?.releaseRenderer()
            visionTracker.reset()
        }
    }

    // 60 Hz animation & IMU polling loop (decoupled from CameraX analysis thread)
    LaunchedEffect(Unit) {
        while (true) {
            poseState = imuProvider.currentPose()
            if (muzzleFlashAlpha > 0f) muzzleFlashAlpha = (muzzleFlashAlpha - 0.18f).coerceAtLeast(0f)
            if (hitMarkerAlpha > 0f) hitMarkerAlpha = (hitMarkerAlpha - 0.08f).coerceAtLeast(0f)
            if (damageVignetteAlpha > 0f) damageVignetteAlpha = (damageVignetteAlpha - 0.045f).coerceAtLeast(0f)
            if (recoilKick > 0f) recoilKick = (recoilKick - 0.12f).coerceAtLeast(0f)
            if (focusRingAlpha > 0f) focusRingAlpha = (focusRingAlpha - 0.04f).coerceAtLeast(0f)
            val now = System.currentTimeMillis()
            damagePopups.removeAll { now - it.createdAtMs > 700L }
            delay(16L)
        }
    }

    val effectiveFovH = (66f / if (adsActive) scopeTier.zoomFactor.coerceAtLeast(1.1f) else 1.0f)
    val effectiveFovV = (40f / if (adsActive) scopeTier.zoomFactor.coerceAtLeast(1.1f) else 1.0f)
    val projectedTargets = targets.map { t ->
        AngularTargetProjector.project(t, poseState.yawDeg, poseState.pitchDeg, effectiveFovH, effectiveFovV)
    }

    fun fireShot() {
        if (ammo <= 0) return
        ammo -= 1
        muzzleFlashAlpha = if (reducedFlashEnabled) 0.35f else 0.9f
        recoilKick = 1.0f
        haptics.pulseFire(hapticsEnabled)

        val hit = projectedTargets.firstOrNull { AngularTargetProjector.isWithinHitReticle(it) }
        if (hit != null) {
            val isCrit = AngularTargetProjector.isWithinHitReticle(hit, radius = 0.045f)
            val dmg = if (isCrit) (damagePerShot * 2) else damagePerShot
            hitMarkerIsCrit = isCrit
            hitMarkerAlpha = 1.0f
            haptics.pulseHit(hapticsEnabled, isCrit)
            score += if (isCrit) 150 else 75
            popupCounter += 1L
            damagePopups.add(DamagePopup(popupCounter, dmg, isCrit, System.currentTimeMillis()))

            val idx = targets.indexOfFirst { it.id == hit.target.id }
            if (idx >= 0) {
                val nextHp = targets[idx].hp - dmg
                if (nextHp <= 0) {
                    // Respawn target at a new camera-relative bearing angle
                    val newBearing = ((targets[idx].bearingDeg + 115f) % 360f) - 180f
                    targets[idx] = targets[idx].copy(bearingDeg = newBearing, hp = targets[idx].maxHp)
                } else {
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
                    if (hasCameraPermission) {
                        cameraController.tapToFocus(nx, ny)
                    }
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { _, dragAmount ->
                    // Universal touch-aim fallback works alongside or without gyro/IMU.
                    imuProvider.applyTouchDelta(
                        deltaYawDeg = -dragAmount.x * 0.14f,
                        deltaPitchDeg = dragAmount.y * 0.10f,
                    )
                }
            },
    ) {
        // 1) Zero-copy OpenGL ES 3.0 CameraX background pass (or tactical fallback backdrop)
        if (hasCameraPermission) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    ArmaxCameraGlSurfaceView(ctx) { surfaceTexture ->
                        cameraController.bindToSurfaceTexture(
                            lifecycleOwner = lifecycleOwner,
                            surfaceTexture = surfaceTexture,
                        ) { proxy, _ ->
                            val plane = proxy.planes.firstOrNull() ?: return@bindToSurfaceTexture
                            visionFrame = visionTracker.analyzeYPlane(
                                yPlane = plane.buffer,
                                width = proxy.width,
                                height = proxy.height,
                                rowStride = plane.rowStride,
                                pixelStride = plane.pixelStride,
                            )
                        }
                    }.also { glViewRef = it }
                },
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = 64f
                var gx = 0f
                while (gx < size.width) {
                    drawLine(Color.White.copy(alpha = 0.04f), Offset(gx, 0f), Offset(gx, size.height), 1f)
                    gx += step
                }
                var gy = 0f
                while (gy < size.height) {
                    drawLine(Color.White.copy(alpha = 0.04f), Offset(0f, gy), Offset(size.width, gy), 1f)
                    gy += step
                }
            }
        }

        // 2) Full-screen AR Overlay Canvas: Targets, Edge Arrows, Crosshair, Weapon Silhouette, Muzzle Flash, FX
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val c = center

            // Saliency hint reticle (2D screen-space CV)
            if (hasCameraPermission && visionFrame.peakSaliencyScore > 0.22f) {
                val sx = visionFrame.peakSaliencyNormX * w
                val sy = visionFrame.peakSaliencyNormY * h
                drawCircle(
                    color = ArmaxColors.Cyan.copy(alpha = 0.32f),
                    radius = 24f,
                    center = Offset(sx, sy),
                    style = Stroke(width = 2f),
                )
            }

            // Projected angular targets + off-screen directional edge arrows
            projectedTargets.forEach { proj ->
                val tx = proj.screenX * w
                val ty = proj.screenY * h
                if (proj.isVisible) {
                    val locked = AngularTargetProjector.isWithinHitReticle(proj)
                    val boxColor = if (locked) ArmaxColors.Amber else ArmaxColors.Crimson
                    val half = if (locked) 34f else 28f
                    drawRect(
                        color = boxColor.copy(alpha = 0.14f),
                        topLeft = Offset(tx - half, ty - half),
                        size = Size(half * 2f, half * 2f),
                    )
                    drawRect(
                        color = boxColor,
                        topLeft = Offset(tx - half, ty - half),
                        size = Size(half * 2f, half * 2f),
                        style = Stroke(width = if (locked) 3f else 2f),
                    )
                    // HP bar above bracket
                    val hpFrac = (proj.target.hp.toFloat() / proj.target.maxHp.toFloat()).coerceIn(0f, 1f)
                    drawRect(Color.Black.copy(alpha = 0.65f), Offset(tx - half, ty - half - 10f), Size(half * 2f, 5f))
                    drawRect(ArmaxColors.Cyan, Offset(tx - half, ty - half - 10f), Size(half * 2f * hpFrac, 5f))
                } else {
                    // Directional edge chevron arrow
                    val radius = (minOf(w, h) * 0.42f)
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

            // Camera-relative procedural blaster silhouette (sway + recoil + ADS slide)
            val swayX = (-poseState.rollDeg * 1.4f).coerceIn(-28f, 28f)
            val swayY = (recoilKick * 28f) + (poseState.pitchDeg * 0.4f).coerceIn(-18f, 18f)
            val baseX = if (adsActive) w * 0.5f + swayX * 0.3f else w * 0.70f + swayX
            val baseY = if (adsActive) h * 0.80f + swayY else h * 0.84f + swayY
            val gunBody = Path().apply {
                moveTo(baseX - 38f, baseY + 120f)
                lineTo(baseX - 18f, baseY - 40f)
                lineTo(baseX + 20f, baseY - 40f)
                lineTo(baseX + 46f, baseY + 120f)
                close()
            }
            drawPath(gunBody, Color(0xFF1A1E26).copy(alpha = if (adsActive) 0.55f else 0.92f))
            drawPath(gunBody, ArmaxColors.SurfaceBorder, style = Stroke(width = 2f))
            // Accent rail
            drawLine(ArmaxColors.Cyan.copy(alpha = 0.8f), Offset(baseX - 4f, baseY - 36f), Offset(baseX - 4f, baseY + 30f), 4f)

            // Muzzle flash (respects Reduced Flash setting)
            if (muzzleFlashAlpha > 0f) {
                val muzzleCenter = Offset(baseX, baseY - 46f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = muzzleFlashAlpha),
                            ArmaxColors.Amber.copy(alpha = muzzleFlashAlpha * 0.7f),
                            Color.Transparent,
                        ),
                        center = muzzleCenter,
                        radius = 75f,
                    ),
                    radius = 75f,
                    center = muzzleCenter,
                )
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
                drawCircle(crossColor.copy(alpha = 0.55f), radius = size.minDimension * 0.34f, center = c, style = Stroke(width = 3f))
            }

            // Hit marker X
            if (hitMarkerAlpha > 0f) {
                val hmCol = (if (hitMarkerIsCrit) ArmaxColors.Amber else Color.White).copy(alpha = hitMarkerAlpha)
                val inner = 10f
                val outer = 24f
                drawLine(hmCol, Offset(c.x - outer, c.y - outer), Offset(c.x - inner, c.y - inner), 4f)
                drawLine(hmCol, Offset(c.x + outer, c.y - outer), Offset(c.x + inner, c.y - inner), 4f)
                drawLine(hmCol, Offset(c.x - outer, c.y + outer), Offset(c.x - inner, c.y + inner), 4f)
                drawLine(hmCol, Offset(c.x + outer, c.y + outer), Offset(c.x + inner, c.y + inner), 4f)
            }

            // Tap-to-focus ring
            val focusPt = focusRingNorm
            if (focusPt != null && focusRingAlpha > 0f) {
                drawCircle(
                    color = ArmaxColors.Amber.copy(alpha = focusRingAlpha),
                    radius = 30f,
                    center = Offset(focusPt.first * w, focusPt.second * h),
                    style = Stroke(width = 2.5f),
                )
            }

            // Damage indicator edge vignette pulse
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

        // 3) Floating damage popup badges
        damagePopups.lastOrNull()?.let { pop ->
            Text(
                text = if (pop.isCrit) "CRIT ${pop.value}" else "${pop.value}",
                color = if (pop.isCrit) ArmaxColors.Amber else Color.White,
                fontSize = if (pop.isCrit) 16.sp else 13.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 86.dp),
            )
        }

        // 4) Top AR Telemetry & Controls Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HudBadge(
                        text = "${resolvedBackend.capabilities.backendName.uppercase()} • ${resolvedBackend.capabilities.trackingSpace.badge}",
                        color = if (resolvedBackend.capabilities.trackingSpace.isMetricWorldSpace) ArmaxColors.Cyan else ArmaxColors.Amber,
                    )
                    HudBadge(
                        text = "SCORE $score",
                        color = ArmaxColors.TextPrimary,
                    )
                }
                if (resolvedBackend.fellBackToUniversal) {
                    Text(resolvedBackend.reason, color = ArmaxColors.Amber, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
                if (!hasCameraPermission) {
                    Text("Camera permission denied — running tactical fallback grid (drag to aim).", color = ArmaxColors.Crimson, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                } else if (visionFrame.isLowLight) {
                    Text("Low light detected — toggle TORCH or adjust exposure (+).", color = ArmaxColors.Amber, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = "${poseState.source.label}  •  Yaw ${poseState.yawDeg.toInt()}° Pitch ${poseState.pitchDeg.toInt()}°  •  CV ${"%.0f".format(cameraState.processedFps)} FPS",
                    color = ArmaxColors.TextSecondary,
                    fontSize = 9.sp,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (cameraState.hasTorch) {
                    HudControlPill(
                        text = if (cameraState.torchEnabled) "TORCH ON" else "TORCH",
                        active = cameraState.torchEnabled,
                        onClick = { cameraController.setTorchEnabled(!cameraState.torchEnabled) },
                    )
                }
                if (cameraState.supportsExposureCompensation) {
                    HudControlPill(text = "EV-", active = false, onClick = { cameraController.setExposureDelta(-1) })
                    HudControlPill(text = "EV+", active = false, onClick = { cameraController.setExposureDelta(+1) })
                }
                HudControlPill(
                    text = "TEST HIT FX",
                    active = false,
                    onClick = { damageVignetteAlpha = 0.85f },
                )
                HudControlPill(text = "EXIT", active = false, onClick = onExit)
            }
        }

        // 5) Bottom-Left Vitals & Weapon Status
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(18.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(ArmaxColors.Carbon.copy(alpha = 0.84f))
                .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text("HP 100  •  ARMOR 50", color = ArmaxColors.Cyan, fontSize = 11.sp, fontWeight = FontWeight.Black)
            Text("$weaponName  •  ${scopeTier.label} (${scopeTier.zoomFactor}x)", color = ArmaxColors.TextSecondary, fontSize = 10.sp)
            Text("Drag screen to aim (fallback) • Tap to focus", color = ArmaxColors.TextMuted, fontSize = 9.sp)
        }

        // 6) Bottom-Right Fire / ADS / Reload
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HudControlPill(text = "RELOAD", active = ammo == 0, onClick = { ammo = maxAmmo })
            HudControlPill(text = if (adsActive) "ADS ON" else "ADS", active = adsActive, onClick = { adsActive = !adsActive })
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
                    Text("$ammo/$maxAmmo", color = Color.White.copy(alpha = 0.92f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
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
        fontSize = 10.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = 0.8.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(ArmaxColors.Carbon.copy(alpha = 0.86f))
            .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(3.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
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
