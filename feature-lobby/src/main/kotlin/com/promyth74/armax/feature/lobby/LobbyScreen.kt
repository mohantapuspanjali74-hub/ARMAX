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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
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
import com.promyth74.armax.core.theme.ArmaxColors

@Composable
fun LobbyScreen(
    selectedMode: GameMode,
    onSelectMode: (GameMode) -> Unit,
    activeWeaponName: String,
    deviceProfile: DeviceProfile,
    onOpenBlaster: () -> Unit,
    onDeployPreview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Left: Numbered Mode Selector (inspired by tactical dark/crimson layout)
        Column(
            modifier = Modifier
                .weight(0.32f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "MULTIPLAYER / SOLO",
                color = ArmaxColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp,
            )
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
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = mode.code,
                        color = if (active) Color.White else ArmaxColors.TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(24.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mode.title,
                            color = ArmaxColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp,
                        )
                        Text(
                            text = mode.subtitle,
                            color = if (active) Color.White.copy(alpha = 0.85f) else ArmaxColors.TextSecondary,
                            fontSize = 10.sp,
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

        // Center: Hero Blaster & Device Telemetry Stage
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
                    text = "100% OFFLINE READY  •  ${deviceProfile.preferredTrackingSource().label.uppercase()}",
                    color = ArmaxColors.Cyan,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "ARMAX",
                color = ArmaxColors.TextPrimary,
                fontSize = 42.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 6.sp,
            )
            Text(
                text = "ACTIVE LOADOUT: $activeWeaponName",
                color = ArmaxColors.Amber,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "${deviceProfile.modelName} • API ${deviceProfile.sdkInt} • ${deviceProfile.refreshRateHz} Hz • ${deviceProfile.recommendedQuality().label}",
                color = ArmaxColors.TextSecondary,
                fontSize = 11.sp,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(ArmaxColors.Carbon)
                    .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                    .clickable { onOpenBlaster() }
                    .padding(horizontal = 18.dp, vertical = 8.dp),
            ) {
                Text(
                    text = "CUSTOMIZE BLASTER  →",
                    color = ArmaxColors.TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                )
            }
        }

        // Right: Squad Ready Slots, Offline Status & Primary Deploy CTA
        Column(
            modifier = Modifier
                .weight(0.30f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(ArmaxColors.Carbon.copy(alpha = 0.92f))
                        .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                        .padding(12.dp),
                ) {
                    Text("OFFLINE OPERATIONS", color = ArmaxColors.Crimson, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Phase 0 Foundation active", color = ArmaxColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("Phase 1 binds live CameraX + GLES 3.0 Kenney GLB blasters.", color = ArmaxColors.TextSecondary, fontSize = 10.sp)
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(ArmaxColors.Carbon.copy(alpha = 0.92f))
                        .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                        .padding(12.dp),
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("SQUAD", color = ArmaxColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("1 / ${selectedMode.maxPlayers}", color = ArmaxColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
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
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(ArmaxColors.SurfaceElevated)
                                    .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Open Slot", tint = ArmaxColors.TextMuted, modifier = Modifier.size(16.dp))
                            }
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
                    .height(54.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = selectedMode.title,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                    )
                    Text(
                        text = "OPEN HUD PREVIEW",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.5.sp,
                    )
                }
            }
        }
    }
}
