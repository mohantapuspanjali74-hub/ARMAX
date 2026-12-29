package com.promyth74.armax.feature.lobby

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promyth74.armax.core.common.DeviceProfile
import com.promyth74.armax.core.common.GameMode
import com.promyth74.armax.core.common.LogEntry
import com.promyth74.armax.core.data.MatchHistoryRecord
import com.promyth74.armax.core.data.PlayerProfileRecord
import com.promyth74.armax.core.theme.ArmaxColors

@Composable
fun GameModesScreen(
    selectedMode: GameMode,
    onSelectMode: (GameMode) -> Unit,
    onLaunchSoloPreview: (GameMode) -> Unit,
    onOpenLanLobby: (GameMode) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("GAME MODES", color = ArmaxColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text("Choose offline Solo Ops or local LAN multiplayer (zero internet required).", color = ArmaxColors.TextSecondary, fontSize = 11.sp)
            }
            Text(
                text = "← BACK",
                color = ArmaxColors.Cyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(ArmaxColors.Carbon)
                    .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                    .clickable { onBack() }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GameMode.entries.forEach { mode ->
                val active = mode == selectedMode
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (active) ArmaxColors.CrimsonDark.copy(alpha = 0.65f) else ArmaxColors.Carbon)
                        .border(1.dp, if (active) ArmaxColors.Crimson else ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                        .clickable { onSelectMode(mode) }
                        .padding(12.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(mode.code, color = ArmaxColors.Amber, fontSize = 12.sp, fontWeight = FontWeight.Black)
                        Text(mode.title, color = ArmaxColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Black)
                        Text(mode.subtitle, color = ArmaxColors.TextSecondary, fontSize = 10.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (mode.supportsTeams) "TEAM SUPPORT • ${mode.maxPlayers}P" else "SOLO/FFA • ${mode.maxPlayers}P",
                            color = ArmaxColors.Cyan,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (mode.offlineSoloAvailable) {
                            Button(
                                onClick = { onLaunchSoloPreview(mode) },
                                colors = ButtonDefaults.buttonColors(containerColor = ArmaxColors.Amber, contentColor = ArmaxColors.Obsidian),
                                shape = RoundedCornerShape(3.dp),
                                modifier = Modifier.fillMaxWidth().height(34.dp),
                            ) {
                                Text("SOLO", fontSize = 10.sp, fontWeight = FontWeight.Black)
                            }
                        }
                        if (mode.maxPlayers > 1) {
                            Button(
                                onClick = { onOpenLanLobby(mode) },
                                colors = ButtonDefaults.buttonColors(containerColor = ArmaxColors.SurfaceElevated, contentColor = ArmaxColors.TextPrimary),
                                shape = RoundedCornerShape(3.dp),
                                modifier = Modifier.fillMaxWidth().height(34.dp),
                            ) {
                                Text("LAN ROOM", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(
    profile: PlayerProfileRecord,
    recentMatches: List<MatchHistoryRecord>,
    deviceProfile: DeviceProfile,
    logs: List<LogEntry>,
    customAssetCount: Int,
    onSaveCallsign: (String) -> Unit,
    onBack: () -> Unit,
) {
    var draftName by remember(profile.callsign) { mutableStateOf(profile.callsign) }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Left: Identity, Callsign & Career Stats
        Column(
            modifier = Modifier
                .weight(0.36f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(4.dp))
                .background(ArmaxColors.Carbon)
                .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("OPERATOR PROFILE", color = ArmaxColors.Amber, fontSize = 12.sp, fontWeight = FontWeight.Black)
                Text("← BACK", color = ArmaxColors.Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onBack() })
            }
            OutlinedTextField(
                value = draftName,
                onValueChange = { if (it.length <= 16) draftName = it },
                label = { Text("Callsign", fontSize = 10.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { onSaveCallsign(draftName) },
                colors = ButtonDefaults.buttonColors(containerColor = ArmaxColors.Crimson, contentColor = Color.White),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("SAVE OFFLINE PROFILE", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Text("LEVEL ${profile.level}  •  ${profile.totalXp} XP", color = ArmaxColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            LinearProgressIndicator(
                progress = { profile.levelProgress },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(2.dp)),
                color = ArmaxColors.Amber,
                trackColor = ArmaxColors.SurfaceElevated,
            )
            Text(
                text = "Matches ${profile.matchesPlayed} • Wins ${profile.wins} • Tags ${profile.kills} • Custom Assets $customAssetCount",
                color = ArmaxColors.TextSecondary,
                fontSize = 10.sp,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text("RECENT MATCHES", color = ArmaxColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            if (recentMatches.isEmpty()) {
                Text("No offline matches recorded yet.", color = ArmaxColors.TextMuted, fontSize = 10.sp)
            } else {
                recentMatches.take(3).forEach { m ->
                    Text("${m.modeCode} • ${m.outcome} • ${m.score} pts (${m.kills}/${m.deaths})", color = ArmaxColors.TextPrimary, fontSize = 10.sp)
                }
            }
        }

        // Right: Live Hardware Diagnostics & Offline Logs
        Column(
            modifier = Modifier
                .weight(0.64f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .background(ArmaxColors.Carbon)
                    .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("HARDWARE DIAGNOSTICS", color = ArmaxColors.Cyan, fontSize = 11.sp, fontWeight = FontWeight.Black)
                Text("${deviceProfile.modelName} • Android API ${deviceProfile.sdkInt} • ${deviceProfile.refreshRateHz} Hz", color = ArmaxColors.TextPrimary, fontSize = 11.sp)
                Text("RAM: ${deviceProfile.memory.availableRamMb} / ${deviceProfile.memory.totalRamMb} MB (lowMem=${deviceProfile.memory.isLowMemory}) • Thermal: ${deviceProfile.thermalState.label}", color = ArmaxColors.TextSecondary, fontSize = 10.sp)
                Text("GPU: ${deviceProfile.gpu.glesLabel} (GLES 3.0=${deviceProfile.gpu.supportsGles30}) • Camera: ${deviceProfile.camera.hardwareLevelLabel} (${deviceProfile.camera.maxSupportedWidth}x${deviceProfile.camera.maxSupportedHeight})", color = ArmaxColors.TextSecondary, fontSize = 10.sp)
                Text("Sensors: Gyro=${deviceProfile.hasGyroscope}, RotVec=${deviceProfile.hasRotationVector}, Accel=${deviceProfile.hasAccelerometer}, Mag=${deviceProfile.hasMagnetometer} • ARCore=${deviceProfile.arCoreAvailable}", color = ArmaxColors.TextSecondary, fontSize = 10.sp)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(4.dp))
                    .background(ArmaxColors.Carbon)
                    .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                    .padding(12.dp),
            ) {
                Text("OFFLINE DIAGNOSTIC LOG (${logs.size})", color = ArmaxColors.Amber, fontSize = 11.sp, fontWeight = FontWeight.Black)
                Spacer(modifier = Modifier.height(6.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    items(logs) { entry ->
                        Text(
                            text = "[${entry.level.tag}/${entry.category}] ${entry.message}",
                            color = when (entry.level.tag) {
                                "E" -> ArmaxColors.Crimson
                                "W" -> ArmaxColors.Amber
                                else -> ArmaxColors.TextSecondary
                            },
                            fontSize = 10.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LanLobbyPlaceholderScreen(
    mode: GameMode,
    hasLanPermission: Boolean,
    onRequestLanPermission: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("OFFLINE LAN LOBBY — ${mode.title}", color = ArmaxColors.Amber, fontSize = 20.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Structured destination reserved for Prompt 4 (Wi-Fi Direct, Hotspot TCP 50741 / UDP 50742, ZXing QR Join).",
            color = ArmaxColors.TextSecondary,
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = if (hasLanPermission) "Nearby LAN Permission: GRANTED" else "Nearby LAN Permission: NOT GRANTED (requested on demand only)",
            color = if (hasLanPermission) ArmaxColors.Cyan else ArmaxColors.Amber,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!hasLanPermission) {
                Button(
                    onClick = onRequestLanPermission,
                    colors = ButtonDefaults.buttonColors(containerColor = ArmaxColors.Amber, contentColor = ArmaxColors.Obsidian),
                ) {
                    Text("GRANT LAN PERMISSION", fontWeight = FontWeight.Bold)
                }
            }
            Button(
                onClick = onBack,
                colors = ButtonDefaults.buttonColors(containerColor = ArmaxColors.SurfaceElevated, contentColor = ArmaxColors.TextPrimary),
            ) {
                Text("BACK TO MODES", fontWeight = FontWeight.Bold)
            }
        }
    }
}
