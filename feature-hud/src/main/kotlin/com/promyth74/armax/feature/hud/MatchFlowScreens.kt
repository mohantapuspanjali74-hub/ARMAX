package com.promyth74.armax.feature.hud

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promyth74.armax.core.common.GameMode
import com.promyth74.armax.core.common.RadarRotationMode
import com.promyth74.armax.core.common.RadarSettings
import com.promyth74.armax.core.game.CustomMatchRules
import com.promyth74.armax.core.game.GameModeMatchEngine
import com.promyth74.armax.core.game.MapCatalog
import com.promyth74.armax.core.theme.ArmaxColors
import com.promyth74.armax.core.theme.ArmaxGlassCard
import com.promyth74.armax.core.theme.LocalArmaxUiTokens
import com.promyth74.armax.core.theme.TacticalTopoBackground
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 26. Match Loading Screen — animated tactical radar sweep, map dossier & tips.
 */
@Composable
fun MatchLoadingScreen(
    mode: GameMode,
    rules: CustomMatchRules,
    weaponName: String,
    onLoaded: () -> Unit,
) {
    val tokens = LocalArmaxUiTokens.current
    val map = MapCatalog.byId(rules.mapId)
    var progress by remember { mutableFloatStateOf(0f) }
    val tips = listOf(
        "TIP: Energy Shield absorbs damage before Armor & Health.",
        "TIP: Medical channeling never consumes items if cancelled or damaged.",
        "TIP: Use the HUD Editor to switch between 2-Finger, 3/4-Finger Claw, or Left-Handed.",
        "TIP: Every weapon uses its own 3D model and supports custom optics.",
    )
    val tipIdx = ((progress * tips.size).toInt()).coerceIn(0, tips.lastIndex)

    val inf = rememberInfiniteTransition(label = "radar")
    val sweep by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
        label = "sweep",
    )

    LaunchedEffect(Unit) {
        while (progress < 1f) {
            delay(45)
            progress = (progress + 0.04f).coerceAtMost(1f)
        }
        delay(180)
        onLoaded()
    }

    TacticalTopoBackground {
        Row(
            modifier = Modifier.fillMaxSize().padding(28.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Animated Radar Ring
            Box(modifier = Modifier.size(168.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = size.minDimension * 0.46f
                    val c = Offset(size.width / 2f, size.height / 2f)
                    drawCircle(tokens.secondaryAccent.copy(alpha = 0.25f), r, c, style = Stroke(2f))
                    drawCircle(tokens.secondaryAccent.copy(alpha = 0.16f), r * 0.66f, c, style = Stroke(1.5f))
                    drawCircle(tokens.secondaryAccent.copy(alpha = 0.16f), r * 0.33f, c, style = Stroke(1f))
                    val rad = (sweep * PI / 180.0).toFloat()
                    drawLine(tokens.accent, c, Offset(c.x + cos(rad) * r, c.y + sin(rad) * r), 3f)
                    drawCircle(tokens.accent, 4f, c)
                }
                Text("SYNC", color = tokens.secondaryAccent, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("DEPLOYING TO ${map.name.uppercase()}", color = ArmaxColors.Amber, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text(mode.title, color = ArmaxColors.TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
                Text("${map.environment.label} • ${map.sizeMeters.toInt()}m • Loadout: $weaponName • AI ${rules.botDifficulty.label}", color = ArmaxColors.TextSecondary, fontSize = 11.sp)
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                    color = tokens.accent,
                    trackColor = tokens.elevated,
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(tips[tipIdx], color = tokens.secondaryAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text("${(progress * 100).toInt()}%", color = ArmaxColors.Amber, fontSize = 11.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

/**
 * 27. Pre-Match Waiting Screen — tactical countdown staging room before live AR deployment.
 */
@Composable
fun PreMatchWaitingScreen(
    mode: GameMode,
    rules: CustomMatchRules,
    callsign: String,
    weaponName: String,
    onDeployNow: () -> Unit,
    onEditHud: () -> Unit,
    onCancel: () -> Unit,
) {
    val tokens = LocalArmaxUiTokens.current
    val map = MapCatalog.byId(rules.mapId)
    var countdown by remember { mutableIntStateOf(6) }

    LaunchedEffect(Unit) {
        while (countdown > 0) {
            delay(1000)
            countdown -= 1
        }
        onDeployNow()
    }

    TacticalTopoBackground {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("PRE-MATCH STAGING", color = tokens.secondaryAccent, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                    Text("${mode.title}  •  ${map.name}", color = ArmaxColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Black)
                }
                ArmaxGlassCard(borderAccent = ArmaxColors.Amber) {
                    Text(
                        text = "AUTO-DEPLOY IN ${countdown}S",
                        color = ArmaxColors.Amber,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth().weight(1f).padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ArmaxGlassCard(modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("SQUAD & MATCH ROSTER", color = ArmaxColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        Text("▸ $callsign (READY • $weaponName)", color = Color(0xFF3DDC84), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        repeat(rules.botCount.coerceIn(1, 5)) { i ->
                            Text("  AI OPERATOR-${i + 1} (${rules.botDifficulty.label})", color = ArmaxColors.TextSecondary, fontSize = 10.sp)
                        }
                    }
                }
                ArmaxGlassCard(modifier = Modifier.weight(0.75f)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("MATCH PARAMETERS", color = tokens.secondaryAccent, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        Text("• Duration: ${rules.durationSec}s", color = ArmaxColors.TextPrimary, fontSize = 10.sp)
                        Text("• Score/Waves: ${rules.scoreLimit}", color = ArmaxColors.TextPrimary, fontSize = 10.sp)
                        Text("• Friendly Fire: ${if (rules.friendlyFireEnabled) "ON" else "OFF"}", color = ArmaxColors.TextPrimary, fontSize = 10.sp)
                        Text("• Safe Zone: ${if (rules.safeZoneEnabled || mode == GameMode.BATTLE_ROYALE) "ACTIVE" else "OFF"}", color = ArmaxColors.TextPrimary, fontSize = 10.sp)
                        Text("• Weapons: ${rules.weaponRestriction.label}", color = ArmaxColors.TextPrimary, fontSize = 10.sp)
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SmallFlowBtn("CANCEL", tokens.elevated, ArmaxColors.TextPrimary, onCancel)
                    SmallFlowBtn("EDIT HUD", tokens.elevated, tokens.secondaryAccent, onEditHud)
                }
                Button(
                    onClick = onDeployNow,
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accent, contentColor = Color.White),
                    shape = RoundedCornerShape(4.dp),
                ) {
                    Text("DEPLOY NOW", fontWeight = FontWeight.Black, letterSpacing = 1.6.sp)
                }
            }
        }
    }
}

/**
 * 29. In-Match Pause Menu Overlay.
 */
@Composable
fun PauseMenuOverlay(
    modeTitle: String,
    onResume: () -> Unit,
    onOpenInventory: () -> Unit,
    onOpenHudEditor: () -> Unit,
    onOpenSettings: () -> Unit,
    onRestart: () -> Unit,
    onExit: () -> Unit,
) {
    val tokens = LocalArmaxUiTokens.current
    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center,
    ) {
        ArmaxGlassCard(modifier = Modifier.width(340.dp), borderAccent = tokens.accent) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("PAUSED", color = tokens.accent, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
                Text(modeTitle, color = ArmaxColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                PauseActionRow("RESUME COMBAT", ArmaxColors.Amber, ArmaxColors.Obsidian, onResume)
                PauseActionRow("SURVIVAL PACK", tokens.elevated, ArmaxColors.TextPrimary, onOpenInventory)
                PauseActionRow("HUD EDITOR", tokens.elevated, tokens.secondaryAccent, onOpenHudEditor)
                PauseActionRow("SETTINGS", tokens.elevated, ArmaxColors.TextPrimary, onOpenSettings)
                PauseActionRow("RESTART MATCH", tokens.elevated, ArmaxColors.Amber, onRestart)
                PauseActionRow("EXIT TO LOBBY", ArmaxColors.CrimsonDark, Color.White, onExit)
            }
        }
    }
}

/**
 * 30 & 31. Victory / Defeat Overlay.
 */
@Composable
fun MatchOutcomeOverlay(
    engine: GameModeMatchEngine,
    isVictory: Boolean,
    onOpenStats: () -> Unit,
    onOpenResults: () -> Unit,
    onPlayAgain: () -> Unit,
    onExit: () -> Unit,
) {
    val accent = if (isVictory) ArmaxColors.Amber else ArmaxColors.Crimson
    val headline = if (isVictory) "VICTORY" else "DEFEATED"
    val rw = engine.rewards

    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.78f)),
        contentAlignment = Alignment.Center,
    ) {
        ArmaxGlassCard(modifier = Modifier.width(420.dp), borderAccent = accent) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(engine.effectiveMode.title, color = ArmaxColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
                Text(headline, color = accent, fontSize = 34.sp, fontWeight = FontWeight.Black, letterSpacing = 5.sp)
                Text(rw?.outcomeLabel ?: headline, color = ArmaxColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    StatBadge("SCORE", "${engine.playerScore}", accent)
                    StatBadge("KILLS", "${engine.playerKills}", ArmaxColors.Cyan)
                    StatBadge("DEATHS", "${engine.playerDeaths}", ArmaxColors.Crimson)
                    StatBadge("MVP", rw?.mvpName ?: engine.playerCallsign, ArmaxColors.Amber)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallFlowBtn("STATS", Color(0xFF1E232E), ArmaxColors.TextPrimary, onOpenStats)
                    SmallFlowBtn("REWARDS", Color(0xFF1E232E), ArmaxColors.Amber, onOpenResults)
                    SmallFlowBtn("PLAY AGAIN", accent, ArmaxColors.Obsidian, onPlayAgain)
                    SmallFlowBtn("LOBBY", Color(0xFF1E232E), ArmaxColors.TextSecondary, onExit)
                }
            }
        }
    }
}

/**
 * 32. Match Statistics Overlay.
 */
@Composable
fun MatchStatsOverlay(engine: GameModeMatchEngine, onClose: () -> Unit) {
    val tokens = LocalArmaxUiTokens.current
    val kd = if (engine.playerDeaths == 0) engine.playerKills.toFloat() else engine.playerKills.toFloat() / engine.playerDeaths.toFloat()
    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.82f)), contentAlignment = Alignment.Center) {
        ArmaxGlassCard(modifier = Modifier.width(460.dp), borderAccent = tokens.secondaryAccent) {
            Column(modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("MATCH STATISTICS", color = ArmaxColors.Amber, fontSize = 14.sp, fontWeight = FontWeight.Black)
                    Text("CLOSE ×", color = tokens.secondaryAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onClose() })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StatBadge("K/D", "%.2f".format(kd), tokens.secondaryAccent)
                    StatBadge("TIME", "${engine.elapsedSec.toInt()}s", ArmaxColors.TextPrimary)
                    StatBadge("MEDS", "${engine.totalMedsUsed}", Color(0xFF3DDC84))
                    StatBadge("REVIVES", "${engine.revivesCompleted}", ArmaxColors.Amber)
                    StatBadge("CRATES", "${engine.totalCratesLooted}", tokens.accent)
                }
                engine.buildScoreboard().take(6).forEach { r ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${if (r.isMvp) "★ " else ""}${r.name}", color = if (r.isPlayer) ArmaxColors.Amber else ArmaxColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("${r.kills}K / ${r.deaths}D  •  ${r.score} PTS", color = ArmaxColors.TextSecondary, fontSize = 10.sp)
                    }
                }
            }
        }
    }
}

/**
 * 33. Results & Rewards Screen.
 */
@Composable
fun MatchResultsScreen(
    engine: GameModeMatchEngine,
    onContinue: () -> Unit,
    onPlayAgain: () -> Unit,
) {
    val tokens = LocalArmaxUiTokens.current
    val rw = engine.rewards
    val xp = rw?.xpEarned ?: 25
    val credits = rw?.creditsEarned ?: 15
    val shards = (xp / 10).coerceAtLeast(5)
    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.84f)), contentAlignment = Alignment.Center) {
        ArmaxGlassCard(modifier = Modifier.width(420.dp), borderAccent = ArmaxColors.Amber) {
            Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("RESULTS & REWARDS", color = ArmaxColors.Amber, fontSize = 16.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text(rw?.outcomeLabel ?: engine.effectiveMode.title, color = ArmaxColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    StatBadge("XP", "+$xp", tokens.secondaryAccent)
                    StatBadge("CREDITS", "+$credits", ArmaxColors.Amber)
                    StatBadge("SHARDS", "+$shards", Color(0xFFB36BFF))
                }
                if (rw?.newHighScore == true) {
                    Text("★ NEW PERSONAL HIGH SCORE!", color = Color(0xFF3DDC84), fontSize = 11.sp, fontWeight = FontWeight.Black)
                }
                LinearProgressIndicator(
                    progress = { (xp / 500f).coerceIn(0.1f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = ArmaxColors.Amber,
                    trackColor = tokens.elevated,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SmallFlowBtn("PLAY AGAIN", tokens.elevated, ArmaxColors.TextPrimary, onPlayAgain)
                    SmallFlowBtn("CONTINUE", ArmaxColors.Amber, ArmaxColors.Obsidian, onContinue)
                }
            }
        }
    }
}

/**
 * Live Tactical Compass Strip driven by yaw bearing.
 */
@Composable
fun CompassStrip(yawDeg: Float, modifier: Modifier = Modifier) {
    val normYaw = ((yawDeg % 360f) + 360f) % 360f
    val cardinal = when (normYaw) {
        in 337.5f..360f, in 0f..22.5f -> "N"
        in 22.5f..67.5f -> "NE"
        in 67.5f..112.5f -> "E"
        in 112.5f..157.5f -> "SE"
        in 157.5f..202.5f -> "S"
        in 202.5f..247.5f -> "SW"
        in 247.5f..292.5f -> "W"
        else -> "NW"
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(3.dp))
            .background(ArmaxColors.Carbon.copy(alpha = 0.78f))
            .border(1.dp, ArmaxColors.Cyan.copy(alpha = 0.45f), RoundedCornerShape(3.dp))
            .padding(horizontal = 10.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("W", color = ArmaxColors.TextMuted, fontSize = 7.sp)
        Text("${normYaw.toInt()}° $cardinal", color = ArmaxColors.Amber, fontSize = 8.sp, fontWeight = FontWeight.Black)
        Text("E", color = ArmaxColors.TextMuted, fontSize = 7.sp)
    }
}

/**
 * Live Tactical Radar Mini-Map honoring [RadarSettings].
 */
@Composable
fun TacticalRadarMiniMap(
    engine: GameModeMatchEngine,
    yawDeg: Float,
    radarSettings: RadarSettings,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!radarSettings.radarEnabled) return
    val tokens = LocalArmaxUiTokens.current
    Box(
        modifier = modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(ArmaxColors.Obsidian.copy(alpha = radarSettings.opacity))
            .border(1.5.dp, tokens.secondaryAccent.copy(alpha = 0.7f), CircleShape)
            .clickable { onClick() },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension * 0.46f
            drawCircle(tokens.secondaryAccent.copy(alpha = 0.25f), r * 0.65f, c, style = Stroke(1f))
            if (radarSettings.showSafeZoneRing && engine.safeZoneActive) {
                drawCircle(ArmaxColors.Crimson.copy(alpha = 0.75f), r * engine.safeZoneRadiusNorm, c, style = Stroke(1.8f))
            }
            val rotOffset = if (radarSettings.rotationMode == RadarRotationMode.HEADING_UP) -yawDeg else 0f
            if (radarSettings.showEnemyBlips) {
                engine.enemies.filter { it.alive }.take(8).forEach { e ->
                    val ang = ((e.bearingDeg + rotOffset - 90f) * PI / 180.0).toFloat()
                    val dist = r * 0.68f
                    drawCircle(if (e.team == engine.playerTeam && engine.effectiveMode.supportsTeams) Color(0xFF3DDC84) else ArmaxColors.Crimson, 3.2f, Offset(c.x + cos(ang) * dist, c.y + sin(ang) * dist))
                }
            }
            drawCircle(Color.White, 3.5f, c)
        }
        Text("${radarSettings.rangeMeters}m", color = tokens.secondaryAccent, fontSize = 6.sp, fontWeight = FontWeight.Black, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp))
    }
}

/**
 * Full-screen interactive Tactical Map Overlay (opened via MAP button or Radar tap).
 */
@Composable
fun TacticalMapOverlay(
    engine: GameModeMatchEngine,
    radarSettings: RadarSettings,
    onClose: () -> Unit,
) {
    val tokens = LocalArmaxUiTokens.current
    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.80f)), contentAlignment = Alignment.Center) {
        ArmaxGlassCard(modifier = Modifier.size(width = 430.dp, height = 270.dp), borderAccent = tokens.secondaryAccent) {
            Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("TACTICAL MAP • ${engine.map.name.uppercase()} (${engine.map.sizeMeters}m)", color = ArmaxColors.Amber, fontSize = 11.sp, fontWeight = FontWeight.Black)
                    Text("CLOSE ×", color = tokens.secondaryAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onClose() })
                }
                Box(modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(Color(0xFF0A1016)).border(1.dp, tokens.border, RoundedCornerShape(4.dp))) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val r = size.minDimension * 0.44f
                        drawCircle(tokens.secondaryAccent.copy(alpha = 0.25f), r, c, style = Stroke(1.5f))
                        if (engine.safeZoneActive && radarSettings.showSafeZoneRing) {
                            drawCircle(ArmaxColors.Crimson, r * engine.safeZoneRadiusNorm, c, style = Stroke(2.5f))
                        }
                        engine.worldCrates.filter { !it.isEmpty }.forEachIndexed { i, cr ->
                            val a = ((cr.bearingDeg - 90f) * PI / 180.0).toFloat()
                            drawCircle(ArmaxColors.Amber, 4f, Offset(c.x + cos(a) * r * (0.4f + (i % 3) * 0.14f), c.y + sin(a) * r * (0.4f + (i % 3) * 0.14f)))
                        }
                        engine.enemies.filter { it.alive }.forEach { e ->
                            val a = ((e.bearingDeg - 90f) * PI / 180.0).toFloat()
                            drawCircle(if (e.team == engine.playerTeam && engine.effectiveMode.supportsTeams) Color(0xFF3DDC84) else ArmaxColors.Crimson, 5f, Offset(c.x + cos(a) * r * 0.68f, c.y + sin(a) * r * 0.68f))
                        }
                        drawCircle(Color.White, 5.5f, c)
                    }
                    Text("● YOU   ● HOSTILE   ● CRATE   ○ ZONE", color = ArmaxColors.TextSecondary, fontSize = 8.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(4.dp))
                }
            }
        }
    }
}

@Composable
private fun PauseActionRow(label: String, bg: Color, fg: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(bg).clickable { onClick() }.padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = fg, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
    }
}

@Composable
private fun StatBadge(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = color, fontSize = 14.sp, fontWeight = FontWeight.Black)
        Text(label, color = ArmaxColors.TextSecondary, fontSize = 7.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SmallFlowBtn(label: String, bg: Color, fg: Color, onClick: () -> Unit) {
    Text(
        text = label,
        color = fg,
        fontSize = 10.sp,
        fontWeight = FontWeight.Black,
        modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(bg).clickable { onClick() }.padding(horizontal = 12.dp, vertical = 7.dp),
    )
}
