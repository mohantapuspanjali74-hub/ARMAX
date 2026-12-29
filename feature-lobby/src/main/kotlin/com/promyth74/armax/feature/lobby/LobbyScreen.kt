package com.promyth74.armax.feature.lobby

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promyth74.armax.core.common.DeviceProfile
import com.promyth74.armax.core.common.GameMode
import com.promyth74.armax.core.common.QualityProfile
import com.promyth74.armax.core.data.PlayerProfileRecord
import com.promyth74.armax.core.theme.ArmaxColors

@Composable
fun LobbyScreen(
    selectedMode: GameMode,
    onSelectMode: (GameMode) -> Unit,
    activeWeaponName: String,
    activeQuality: QualityProfile,
    playerProfile: PlayerProfileRecord,
    deviceProfile: DeviceProfile,
    bundledAssetCount: Int,
    onOpenModes: () -> Unit,
    onOpenBlaster: () -> Unit,
    onOpenProfile: () -> Unit,
    onDeployPreview: () -> Unit,
    onRequestExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Left: Numbered Mode Selector + Modes Entry
        Column(
            modifier = Modifier
                .weight(0.32f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "PLAY MODES",
                    color = ArmaxColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp,
                )
                Text(
                    text = "VIEW ALL →",
                    color = ArmaxColors.Cyan,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { onOpenModes() },
                )
            }
            androidx.compose.foundation.layout.Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                GameMode.entries.forEach { mode ->
                    val active = mode == selectedMode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (active) ArmaxColors.Crimson else ArmaxColors.Carbon.copy(alpha = 0.9f))
                            .border(
                                width = 1.dp,
                                color = if (active) ArmaxColors.Crimson else ArmaxColors.SurfaceBorder,
                                shape = RoundedCornerShape(4.dp),
                            )
                            .clickable { onSelectMode(mode) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = mode.code,
                            color = if (active) Color.White else ArmaxColors.TextMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(22.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mode.title,
                                color = ArmaxColors.TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.6.sp,
                            )
                            Text(
                                text = mode.subtitle,
                                color = if (active) Color.White.copy(alpha = 0.85f) else ArmaxColors.TextSecondary,
                                fontSize = 9.sp,
                                maxLines = 1,
                            )
                        }
                        Text(
                            text = if (mode.maxPlayers == 1) "1P" else "${mode.maxPlayers}P",
                            color = if (active) Color.White else ArmaxColors.Cyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        // Center: Hero Blaster & Adaptive Hardware Stage
        Column(
            modifier = Modifier
                .weight(0.38f)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(ArmaxColors.SurfaceElevated)
                    .border(1.dp, ArmaxColors.Cyan.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Icon(Icons.Default.WifiOff, contentDescription = null, tint = ArmaxColors.Cyan, modifier = Modifier.size(14.dp))
                Text(
                    text = "OFFLINE READY  •  ${activeQuality.label} ${activeQuality.targetFps} FPS",
                    color = ArmaxColors.Cyan,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "ARMAX",
                color = ArmaxColors.TextPrimary,
                fontSize = 42.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 6.sp,
            )
            Text(
                text = "LOADOUT: $activeWeaponName",
                color = ArmaxColors.Amber,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${deviceProfile.modelName} • API ${deviceProfile.sdkInt} • ${deviceProfile.gpu.glesLabel} • ${deviceProfile.thermalState.label}",
                color = ArmaxColors.TextSecondary,
                fontSize = 10.sp,
            )
            Text(
                text = "${deviceProfile.preferredTrackingSource().label} • $bundledAssetCount bundled assets verified",
                color = ArmaxColors.TextMuted,
                fontSize = 10.sp,
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionChip("BLASTER STUDIO", onOpenBlaster)
                ActionChip("PROFILE LV.${playerProfile.level}", onOpenProfile)
            }
        }

        // Right: Squad Slots, Diagnostics & Deploy CTA
        Column(
            modifier = Modifier
                .weight(0.30f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(ArmaxColors.Carbon.copy(alpha = 0.92f))
                        .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                        .padding(11.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(playerProfile.callsign, color = ArmaxColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Black)
                        Text("LV ${playerProfile.level}", color = ArmaxColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "RAM ${deviceProfile.memory.availableRamMb}/${deviceProfile.memory.totalRamMb} MB • Camera ${deviceProfile.camera.hardwareLevelLabel}",
                        color = ArmaxColors.TextSecondary,
                        fontSize = 10.sp,
                    )
                    Text(
                        text = if (deviceProfile.arCoreAvailable) "ARCore optional: detected" else "ARCore optional: absent (3DoF active)",
                        color = ArmaxColors.Cyan,
                        fontSize = 10.sp,
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(ArmaxColors.Carbon.copy(alpha = 0.92f))
                        .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                        .padding(11.dp),
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("SQUAD", color = ArmaxColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("1 / ${selectedMode.maxPlayers}", color = ArmaxColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(7.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(ArmaxColors.CrimsonDark)
                                    .border(1.dp, ArmaxColors.Crimson, RoundedCornerShape(4.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("P1", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
                            }
                            repeat(3) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(ArmaxColors.SurfaceElevated)
                                        .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Open Slot", tint = ArmaxColors.TextMuted, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(ArmaxColors.SurfaceElevated)
                                .clickable { onRequestExit() }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Default.ExitToApp, contentDescription = "Exit", tint = ArmaxColors.TextSecondary, modifier = Modifier.size(14.dp))
                            Text("EXIT", color = ArmaxColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Button(
                onClick = onDeployPreview,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ArmaxColors.Amber,
                    contentColor = ArmaxColors.Obsidian,
                ),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(selectedMode.title, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text("LAUNCH HUD PREVIEW", fontSize = 13.sp, fontWeight = FontWeight.Black, letterSpacing = 1.4.sp)
                }
            }
        }
    }
}

@Composable
private fun ActionChip(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        color = ArmaxColors.TextPrimary,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(ArmaxColors.Carbon)
            .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp),
    )
}
