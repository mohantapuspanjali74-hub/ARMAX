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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GameModesScreen(
    selectedMode: GameMode,
    onSelectMode: (GameMode) -> Unit,
    onLaunchSoloPreview: (GameMode) -> Unit,
    onOpenLanLobby: (GameMode) -> Unit,
    onBack: () -> Unit,
    onLaunchWithRules: ((GameMode, com.promyth74.armax.core.game.CustomMatchRules) -> Unit)? = null,
) {
    var rules by remember(selectedMode) {
        mutableStateOf(com.promyth74.armax.core.game.CustomMatchRules.defaultsFor(selectedMode))
    }
    val selectedMap = com.promyth74.armax.core.game.MapCatalog.byId(rules.mapId)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("GAME MODES (7 PLAYABLE)", color = ArmaxColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Black, letterSpacing = 1.8.sp)
                Text("Compact offline arenas • Configurable AI bots • Private Custom Match rules.", color = ArmaxColors.TextSecondary, fontSize = 10.sp)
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

        // Scrollable 7-mode selector row
        LazyRow(
            modifier = Modifier.fillMaxWidth().height(98.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(GameMode.entries, key = { it.name }) { mode ->
                val active = mode == selectedMode
                Column(
                    modifier = Modifier
                        .width(156.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (active) ArmaxColors.CrimsonDark.copy(alpha = 0.72f) else ArmaxColors.Carbon)
                        .border(1.dp, if (active) ArmaxColors.Amber else ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                        .clickable { onSelectMode(mode) }
                        .padding(10.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${mode.code} • ${if (mode.supportsTeams) "TEAM" else "SOLO/FFA"} • ${mode.maxPlayers}P", color = if (active) ArmaxColors.Amber else ArmaxColors.Cyan, fontSize = 8.sp, fontWeight = FontWeight.Black)
                        Text(mode.title, color = ArmaxColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Black)
                        Text(mode.subtitle, color = ArmaxColors.TextSecondary, fontSize = 8.sp, maxLines = 2)
                    }
                    Text(if (active) "SELECTED" else "TAP TO SELECT", color = if (active) ArmaxColors.Amber else ArmaxColors.TextMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Bottom: Mode Configuration, Map Picker, Bots & Custom Match Rules
        Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Left: Map Selection (all 6 compact arenas)
            Column(
                modifier = Modifier
                    .weight(0.45f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(ArmaxColors.Carbon)
                    .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text("ARENA MAP (${selectedMap.sizeMeters.toInt()}×${selectedMap.sizeMeters.toInt()}m)", color = ArmaxColors.Cyan, fontSize = 10.sp, fontWeight = FontWeight.Black)
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    com.promyth74.armax.core.game.MapCatalog.maps.forEach { m ->
                        val on = m.id == rules.mapId
                        Text(
                            text = m.name,
                            color = if (on) ArmaxColors.Obsidian else ArmaxColors.TextPrimary,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (on) ArmaxColors.Amber else ArmaxColors.SurfaceElevated)
                                .clickable { rules = rules.copy(mapId = m.id, environmentEffect = m.defaultEffect) }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
                Text(selectedMap.description, color = ArmaxColors.TextSecondary, fontSize = 9.sp)
                Text(
                    text = "Spawns: ${selectedMap.spawnPoints.size} • Loot: ${selectedMap.lootPoints.size} • Cover: ${selectedMap.coverObjects.size} • Env: ${rules.environmentEffect.label}",
                    color = ArmaxColors.TextMuted,
                    fontSize = 8.sp,
                )
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    com.promyth74.armax.core.game.EnvironmentEffect.entries.forEach { fx ->
                        val on = rules.environmentEffect == fx
                        Text(
                            text = fx.label,
                            color = if (on) ArmaxColors.Obsidian else ArmaxColors.TextSecondary,
                            fontSize = 7.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (on) ArmaxColors.Cyan else ArmaxColors.SurfaceElevated)
                                .clickable { rules = rules.copy(environmentEffect = fx) }
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            // Right: Mode / Bot / Custom Match Rules + Play / LAN Launch
            Column(
                modifier = Modifier
                    .weight(0.55f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(ArmaxColors.Carbon)
                    .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("${selectedMode.title} RULES & AI", color = ArmaxColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Black)

                    // Bot Difficulty
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("AI:", color = ArmaxColors.TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        com.promyth74.armax.core.game.BotDifficulty.entries.forEach { d ->
                            val on = rules.botDifficulty == d
                            Text(
                                text = d.label,
                                color = if (on) ArmaxColors.Obsidian else ArmaxColors.TextPrimary,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (on) ArmaxColors.Cyan else ArmaxColors.SurfaceElevated)
                                    .clickable { rules = rules.copy(botDifficulty = d) }
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                        Text("BOTS ${rules.botCount}", color = ArmaxColors.Amber, fontSize = 8.sp, fontWeight = FontWeight.Black,
                            modifier = Modifier.clip(RoundedCornerShape(3.dp)).background(ArmaxColors.SurfaceElevated).clickable {
                                rules = rules.copy(botCount = if (rules.botCount >= 7) 1 else rules.botCount + 1)
                            }.padding(horizontal = 6.dp, vertical = 3.dp))
                    }

                    // Battle Royale Format
                    if (selectedMode == GameMode.BATTLE_ROYALE || (selectedMode == GameMode.CUSTOM_LAN && rules.baseMode == GameMode.BATTLE_ROYALE)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("FORMAT:", color = ArmaxColors.TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            com.promyth74.armax.core.game.BrTeamFormat.entries.forEach { f ->
                                val on = rules.brFormat == f
                                Text(
                                    text = f.label,
                                    color = if (on) ArmaxColors.Obsidian else ArmaxColors.TextPrimary,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(if (on) ArmaxColors.Amber else ArmaxColors.SurfaceElevated)
                                        .clickable { rules = rules.copy(brFormat = f, teamSize = f.teamSize) }
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }

                    // Weapon Restrictions & Quick Toggles
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        com.promyth74.armax.core.game.WeaponRestriction.entries.forEach { wr ->
                            val on = rules.weaponRestriction == wr
                            Text(
                                text = wr.label,
                                color = if (on) ArmaxColors.Obsidian else ArmaxColors.TextSecondary,
                                fontSize = 7.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (on) ArmaxColors.Amber else ArmaxColors.SurfaceElevated)
                                    .clickable { rules = rules.copy(weaponRestriction = wr) }
                                    .padding(horizontal = 6.dp, vertical = 3.dp),
                            )
                        }
                    }

                    // Private Custom Match toggles
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "FF ${if (rules.friendlyFireEnabled) "ON" else "OFF"}",
                            color = if (rules.friendlyFireEnabled) ArmaxColors.Crimson else ArmaxColors.Cyan,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.clip(RoundedCornerShape(3.dp)).background(ArmaxColors.SurfaceElevated).clickable {
                                rules = rules.copy(friendlyFireEnabled = !rules.friendlyFireEnabled)
                            }.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                        Text(
                            text = "RESPAWN ${if (rules.respawnEnabled) "ON" else "OFF"}",
                            color = if (rules.respawnEnabled) ArmaxColors.Cyan else ArmaxColors.Amber,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.clip(RoundedCornerShape(3.dp)).background(ArmaxColors.SurfaceElevated).clickable {
                                rules = rules.copy(respawnEnabled = !rules.respawnEnabled)
                            }.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                        Text(
                            text = "HP ${rules.startingHealth}",
                            color = ArmaxColors.TextPrimary,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.clip(RoundedCornerShape(3.dp)).background(ArmaxColors.SurfaceElevated).clickable {
                                val nextHp = when (rules.startingHealth) { 100 -> 150; 150 -> 200; else -> 100 }
                                rules = rules.copy(startingHealth = nextHp)
                            }.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                        Text(
                            text = "${rules.durationSec / 60}m",
                            color = ArmaxColors.TextPrimary,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.clip(RoundedCornerShape(3.dp)).background(ArmaxColors.SurfaceElevated).clickable {
                                val nextSec = when (rules.durationSec) { 180 -> 240; 240 -> 360; else -> 180 }
                                rules = rules.copy(durationSec = nextSec)
                            }.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                        Text(
                            text = "GOAL ${rules.scoreLimit}",
                            color = ArmaxColors.Amber,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.clip(RoundedCornerShape(3.dp)).background(ArmaxColors.SurfaceElevated).clickable {
                                val nextGoal = when (rules.scoreLimit) { 5 -> 10; 10 -> 20; 20 -> 30; else -> 5 }
                                rules = rules.copy(scoreLimit = nextGoal)
                            }.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }
                    if (selectedMode == GameMode.CUSTOM_LAN) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("BASE:", color = ArmaxColors.TextSecondary, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            listOf(GameMode.FREE_FOR_ALL, GameMode.TEAM_DEATHMATCH, GameMode.BATTLE_ROYALE, GameMode.ZOMBIE_SURVIVAL, GameMode.DRONE_COMBAT).forEach { bm ->
                                val on = rules.baseMode == bm
                                Text(
                                    text = bm.title.split(" ").first(),
                                    color = if (on) ArmaxColors.Obsidian else ArmaxColors.TextPrimary,
                                    fontSize = 7.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.clip(RoundedCornerShape(3.dp)).background(if (on) ArmaxColors.Amber else ArmaxColors.SurfaceElevated).clickable {
                                        rules = rules.copy(baseMode = bm, safeZoneEnabled = bm == GameMode.BATTLE_ROYALE)
                                    }.padding(horizontal = 5.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (onLaunchWithRules != null) onLaunchWithRules(selectedMode, rules)
                            else onLaunchSoloPreview(selectedMode)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ArmaxColors.Amber, contentColor = ArmaxColors.Obsidian),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.weight(1f).height(38.dp),
                    ) {
                        Text("PLAY ${selectedMode.title}", fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                    if (selectedMode.maxPlayers > 1) {
                        Button(
                            onClick = { onOpenLanLobby(selectedMode) },
                            colors = ButtonDefaults.buttonColors(containerColor = ArmaxColors.Crimson, contentColor = Color.White),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier.weight(0.65f).height(38.dp),
                        ) {
                            Text("LAN ROOM", fontSize = 10.sp, fontWeight = FontWeight.Black)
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
            // Offline QR Player Profile Card (zero private credentials)
            val profileQr = remember(profile.callsign, profile.level, profile.totalXp, profile.kills, profile.wins) {
                runCatching {
                    com.promyth74.armax.core.network.ProfileQrCodec.generateQrMatrix(
                        callsign = profile.callsign,
                        level = profile.level,
                        totalXp = profile.totalXp,
                        kills = profile.kills,
                        wins = profile.wins,
                        sizePx = 33,
                    )
                }.getOrNull()
            }
            if (profileQr != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(ArmaxColors.SurfaceElevated).padding(8.dp),
                ) {
                    androidx.compose.foundation.Canvas(
                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(3.dp)).background(Color.White).padding(3.dp),
                    ) {
                        val cw = size.width / profileQr.width.toFloat()
                        val ch = size.height / profileQr.height.toFloat()
                        for (y in 0 until profileQr.height) {
                            for (x in 0 until profileQr.width) {
                                if (profileQr.isDark(x, y)) {
                                    drawRect(
                                        Color.Black,
                                        topLeft = androidx.compose.ui.geometry.Offset(x * cw, y * ch),
                                        size = androidx.compose.ui.geometry.Size(cw + 0.3f, ch + 0.3f),
                                    )
                                }
                            }
                        }
                    }
                    Column {
                        Text("QR PLAYER CARD (OFFLINE)", color = ArmaxColors.Cyan, fontSize = 8.sp, fontWeight = FontWeight.Black)
                        Text("${profile.callsign} • LV.${profile.level}", color = ArmaxColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        Text("ARMAX-P1 • Shareable locally w/ zero private data", color = ArmaxColors.TextMuted, fontSize = 7.sp)
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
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
