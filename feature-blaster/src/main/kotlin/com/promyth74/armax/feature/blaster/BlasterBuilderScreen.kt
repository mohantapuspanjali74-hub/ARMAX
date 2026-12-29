package com.promyth74.armax.feature.blaster

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.promyth74.armax.core.common.QualityProfile
import com.promyth74.armax.core.game.AttachmentSlot
import com.promyth74.armax.core.game.BlasterBuild
import com.promyth74.armax.core.game.WeaponCatalog
import com.promyth74.armax.core.render.ArmaxBlaster3dSurfaceView
import com.promyth74.armax.core.render.ModelTelemetry
import com.promyth74.armax.core.theme.ArmaxColors
import com.promyth74.armax.core.theme.HolographicPanel

@Composable
fun BlasterBuilderScreen(
    build: BlasterBuild,
    onUpdateBuild: (BlasterBuild) -> Unit,
    qualityProfile: QualityProfile = QualityProfile.BALANCED,
    modifier: Modifier = Modifier,
) {
    val activeWeapon = WeaponCatalog.weaponById(build.frameId)
    val (stats, scope) = WeaponCatalog.computeEffectiveStats(build)
    var telemetry by remember { mutableStateOf<ModelTelemetry?>(null) }
    var glViewRef by remember { mutableStateOf<ArmaxBlaster3dSurfaceView?>(null) }

    LaunchedEffect(build) {
        glViewRef?.setBuild(build)
    }
    LaunchedEffect(qualityProfile) {
        glViewRef?.setQualityProfile(qualityProfile)
    }
    DisposableEffect(Unit) {
        onDispose { glViewRef?.releaseRenderer() }
    }

    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Left: Blaster frame picker
        LazyColumn(
            modifier = Modifier
                .weight(0.24f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            item {
                Text("BLASTER FRAMES (CC0)", color = ArmaxColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            }
            items(WeaponCatalog.weapons) { weapon ->
                val selected = weapon.id == build.frameId
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (selected) ArmaxColors.Crimson else ArmaxColors.Carbon)
                        .border(1.dp, if (selected) ArmaxColors.Crimson else ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                        .clickable { onUpdateBuild(build.copy(frameId = weapon.id)) }
                        .padding(9.dp),
                ) {
                    Text(weapon.name, color = ArmaxColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Black)
                    Text("${weapon.category.label} • ${weapon.glbAssetPath.substringAfterLast('/')}", color = ArmaxColors.TextPrimary.copy(alpha = 0.78f), fontSize = 9.sp)
                }
            }
        }

        // Center: Live Interactive 3D OpenGL ES 3.0 Turntable + Modular Attachment Strip
        Column(
            modifier = Modifier
                .weight(0.48f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Interactive GLES 3.0 preview box
            HolographicPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.54f),
                accentColor = ArmaxColors.Cyan,
                lowEndMode = qualityProfile == QualityProfile.LOW,
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        ArmaxBlaster3dSurfaceView(ctx) { info ->
                            telemetry = info
                        }.also {
                            it.setQualityProfile(qualityProfile)
                            it.setBuild(build)
                            glViewRef = it
                        }
                    },
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "GLES 3.0 • ${telemetry?.format ?: "GLB"} • DRAG TO ORBIT",
                        color = ArmaxColors.Cyan,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(ArmaxColors.Obsidian.copy(alpha = 0.78f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                    telemetry?.let { info ->
                        Text(
                            text = "${info.lodLabel} • ${info.triangleCount} TRIS • +${info.attachedCount} MODS",
                            color = ArmaxColors.Amber,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(ArmaxColors.Obsidian.copy(alpha = 0.78f))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                telemetry?.warning?.let { warn ->
                    Text(
                        text = warn,
                        color = ArmaxColors.Crimson,
                        fontSize = 9.sp,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                            .background(ArmaxColors.Obsidian.copy(alpha = 0.85f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }

            // Attachment slot controls
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.46f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(AttachmentSlot.entries) { slot ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                            .background(ArmaxColors.Carbon)
                            .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(slot.label, color = ArmaxColors.Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            val equippedId = build.attachments[slot]
                            WeaponCatalog.attachmentsForSlot(slot).take(3).forEach { att ->
                                val isOn = att.id == equippedId
                                Text(
                                    text = att.name,
                                    color = if (isOn) ArmaxColors.Obsidian else ArmaxColors.TextPrimary,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(if (isOn) ArmaxColors.Amber else ArmaxColors.SurfaceElevated)
                                        .clickable {
                                            val next = build.attachments.toMutableMap()
                                            if (isOn) next.remove(slot) else next[slot] = att.id
                                            onUpdateBuild(build.copy(attachments = next))
                                        }
                                        .padding(horizontal = 7.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Right: Live Computed Stats inside HolographicPanel
        HolographicPanel(
            modifier = Modifier
                .weight(0.28f)
                .fillMaxHeight(),
            accentColor = ArmaxColors.Amber,
            lowEndMode = qualityProfile == QualityProfile.LOW,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Text(activeWeapon.name, color = ArmaxColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Black)
                Text("OPTIC: ${scope.label} (${scope.zoomFactor}x)", color = ArmaxColors.Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                StatBar("DAMAGE", stats.damage.toFloat() / 100f, "${stats.damage}")
                StatBar("FIRE RATE", stats.fireRateRpm.toFloat() / 1000f, "${stats.fireRateRpm} RPM")
                StatBar("CELL MAG", stats.magCapacity.toFloat() / 50f, "${stats.magCapacity}")
                StatBar("RANGE", stats.effectiveRangeMeters.toFloat() / 200f, "${stats.effectiveRangeMeters} m")
                StatBar("CONTROL", (1.2f - stats.recoilKick).coerceIn(0f, 1f), "${"%.2f".format(stats.recoilKick)}")
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "Reload ${"%.2f".format(stats.reloadSeconds)}s  •  ADS ${stats.adsSpeedMs}ms",
                    color = ArmaxColors.TextSecondary,
                    fontSize = 10.sp,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(3.dp))
                        .background(ArmaxColors.SurfaceElevated)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = "CC0 Kenney Blaster Kit + Quaternius OBJ mods • Meshy source-only pipeline",
                        color = ArmaxColors.TextMuted,
                        fontSize = 8.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatBar(label: String, progress: Float, valueText: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = ArmaxColors.TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Text(valueText, color = ArmaxColors.TextPrimary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(2.dp)),
            color = ArmaxColors.Amber,
            trackColor = ArmaxColors.SurfaceElevated,
        )
    }
}
