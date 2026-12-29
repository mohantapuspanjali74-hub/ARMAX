package com.promyth74.armax.feature.hud

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promyth74.armax.core.common.GameMode
import com.promyth74.armax.core.game.GameModeMatchEngine
import com.promyth74.armax.core.game.HealItem
import com.promyth74.armax.core.game.MatchLifecyclePhase
import com.promyth74.armax.core.game.TeamSide
import com.promyth74.armax.core.theme.ArmaxColors

/**
 * In-match HUD overlay powering ALL 7 game modes:
 * Countdown, BR Drop Phase, Safe Zone badge, Wave/Boss HP bar, Kill Feed, Loot & Heal pills,
 * Scoreboard/MVP sheet, Spectator Mode switcher, and End-of-Match Victory/Rewards screen.
 */
@Composable
fun GameModeHudOverlay(
    engine: GameModeMatchEngine,
    showScoreboard: Boolean,
    onToggleScoreboard: () -> Unit,
    onCollectLoot: (String) -> Unit,
    onHeal: (HealItem) -> Unit,
    onPlayAgain: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeBoss = engine.enemies.firstOrNull { it.alive && it.kind.isBoss }

    Box(modifier = modifier.fillMaxSize()) {
        // Subtle environment FX tint overlay (Night Ops / Fog / Dust Storm / Cyber Haze)
        if (engine.rules.environmentEffect.tintArgb != 0L) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(engine.rules.environmentEffect.tintArgb)),
            )
        }

        // Top-Center Live Match Status Strip (Mode, Wave / Team Score / Timer / Zone / Map)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(ArmaxColors.Carbon.copy(alpha = 0.88f))
                    .border(1.dp, ArmaxColors.Amber.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(engine.effectiveMode.title, color = ArmaxColors.Amber, fontSize = 9.sp, fontWeight = FontWeight.Black)
                if (engine.effectiveMode == GameMode.TEAM_DEATHMATCH) {
                    Text("RED ${engine.redTeamScore} - ${engine.blueTeamScore} BLUE", color = ArmaxColors.TextPrimary, fontSize = 9.sp, fontWeight = FontWeight.Black)
                } else if (engine.effectiveMode in setOf(GameMode.SOLO_OPS, GameMode.ZOMBIE_SURVIVAL, GameMode.DRONE_COMBAT)) {
                    Text("WAVE ${engine.waveNumber}/${engine.rules.scoreLimit}", color = ArmaxColors.Cyan, fontSize = 9.sp, fontWeight = FontWeight.Black)
                } else if (engine.effectiveMode == GameMode.BATTLE_ROYALE) {
                    val aliveCount = (if (engine.playerAlive) 1 else 0) + engine.enemies.count { it.alive }
                    Text("ALIVE $aliveCount • ${engine.rules.brFormat.label}", color = ArmaxColors.Cyan, fontSize = 9.sp, fontWeight = FontWeight.Black)
                } else {
                    Text("KILLS ${engine.playerKills}/${engine.rules.scoreLimit}", color = ArmaxColors.Cyan, fontSize = 9.sp, fontWeight = FontWeight.Black)
                }
                val sec = engine.remainingSec.toInt().coerceAtLeast(0)
                Text("${sec / 60}:${"%02d".format(sec % 60)}", color = ArmaxColors.TextPrimary, fontSize = 9.sp, fontWeight = FontWeight.Black)
                if (engine.safeZoneActive) {
                    Text("ZONE P${engine.safeZonePhase + 1}", color = ArmaxColors.Crimson, fontSize = 8.sp, fontWeight = FontWeight.Black)
                }
                Text(
                    text = "BOARD",
                    color = ArmaxColors.Obsidian,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .clip(RoundedCornerShape(2.dp))
                        .background(ArmaxColors.Amber)
                        .clickable { onToggleScoreboard() }
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }

            // Boss Encounter HP Bar
            activeBoss?.let { boss ->
                Column(
                    modifier = Modifier
                        .width(230.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(ArmaxColors.Carbon.copy(alpha = 0.9f))
                        .border(1.dp, ArmaxColors.Crimson, RoundedCornerShape(3.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text("BOSS: ${boss.name} (${boss.hp}/${boss.maxHp})", color = ArmaxColors.Crimson, fontSize = 8.sp, fontWeight = FontWeight.Black)
                    LinearProgressIndicator(
                        progress = { (boss.hp.toFloat() / boss.maxHp.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                        color = ArmaxColors.Crimson,
                        trackColor = ArmaxColors.SurfaceElevated,
                    )
                }
            }

            // Countdown / Drop Phase Banners
            when (engine.phase) {
                MatchLifecyclePhase.COUNTDOWN -> {
                    Text(
                        text = "STARTING IN ${engine.countdownSec.toInt() + 1}...",
                        color = ArmaxColors.Obsidian,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(ArmaxColors.Amber).padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                }
                MatchLifecyclePhase.DROP_PHASE -> {
                    Text(
                        text = "DROPPING INTO ${engine.map.name} (${engine.dropPhaseSec.toInt() + 1}s)",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(ArmaxColors.Crimson).padding(horizontal = 14.dp, vertical = 5.dp),
                    )
                }
                else -> Unit
            }
        }

        // Top-Right Kill Feed
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 48.dp, end = 16.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            engine.killFeed.takeLast(3).forEach { entry ->
                Text(
                    text = entry.text,
                    color = if (entry.isCrit) ArmaxColors.Amber else Color.White,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(2.dp))
                        .background(ArmaxColors.Carbon.copy(alpha = 0.78f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }

        // Bottom-Center Loot Pickup & Heal Actions (during active combat)
        if (engine.phase == MatchLifecyclePhase.ACTIVE && engine.playerAlive) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                engine.loot.firstOrNull { !it.claimed }?.let { loot ->
                    Text(
                        text = "LOOT ${loot.kind}",
                        color = ArmaxColors.Obsidian,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(ArmaxColors.Cyan)
                            .clickable { onCollectLoot(loot.id) }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                    )
                }
                if (engine.playerMedkits > 0 && engine.playerHp < engine.playerMaxHp) {
                    Text(
                        text = "MEDKIT (${engine.playerMedkits})",
                        color = Color.White,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(ArmaxColors.Crimson)
                            .clickable { onHeal(HealItem.MEDKIT) }
                            .padding(horizontal = 7.dp, vertical = 5.dp),
                    )
                }
                if (engine.playerBandages > 0 && engine.playerHp < engine.playerMaxHp) {
                    Text(
                        text = "BANDAGE (${engine.playerBandages})",
                        color = ArmaxColors.Obsidian,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(ArmaxColors.Amber)
                            .clickable { onHeal(HealItem.BANDAGE) }
                            .padding(horizontal = 7.dp, vertical = 5.dp),
                    )
                }
            }
        }

        // Spectator Mode Overlay (Battle Royale after elimination)
        if (engine.phase == MatchLifecyclePhase.SPECTATING) {
            val targetName = engine.enemies.firstOrNull { it.id == engine.spectatingTargetId }?.name ?: "---"
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(ArmaxColors.Carbon.copy(alpha = 0.94f))
                    .border(1.dp, ArmaxColors.Cyan, RoundedCornerShape(4.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("SPECTATING: $targetName", color = ArmaxColors.Cyan, fontSize = 11.sp, fontWeight = FontWeight.Black)
                Text(
                    text = "NEXT ▸",
                    color = ArmaxColors.Obsidian,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.clip(RoundedCornerShape(3.dp)).background(ArmaxColors.Amber).clickable { engine.cycleSpectateTarget() }.padding(horizontal = 9.dp, vertical = 4.dp),
                )
                Text(
                    text = "EXIT",
                    color = ArmaxColors.Crimson,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.clickable { onExit() }.padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
        }

        // Scoreboard / MVP Overlay
        if (showScoreboard) {
            val rows = engine.buildScoreboard()
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .width(360.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(ArmaxColors.Carbon.copy(alpha = 0.96f))
                    .border(1.dp, ArmaxColors.Amber, RoundedCornerShape(6.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${engine.effectiveMode.title} • ${engine.map.name}", color = ArmaxColors.Amber, fontSize = 11.sp, fontWeight = FontWeight.Black)
                    Text("CLOSE ×", color = ArmaxColors.Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onToggleScoreboard() })
                }
                rows.take(8).forEach { r ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        val badge = when {
                            r.isMvp -> "★ "
                            r.isPlayer -> "▸ "
                            else -> "  "
                        }
                        val col = if (r.team == TeamSide.BLUE) ArmaxColors.Cyan else if (r.team == TeamSide.RED) ArmaxColors.Crimson else ArmaxColors.TextPrimary
                        Text("$badge${r.name}", color = col, fontSize = 9.sp, fontWeight = if (r.isPlayer) FontWeight.Black else FontWeight.Bold)
                        Text("K:${r.kills}  D:${r.deaths}  ${r.score}pts", color = ArmaxColors.TextPrimary, fontSize = 9.sp)
                    }
                }
            }
        }

        // End-of-Match Victory / Rewards / High Score Overlay
        if (engine.phase == MatchLifecyclePhase.FINISHED) {
            val rw = engine.rewards
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .width(340.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(ArmaxColors.Carbon.copy(alpha = 0.97f))
                    .border(2.dp, ArmaxColors.Amber, RoundedCornerShape(6.dp))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(rw?.outcomeLabel ?: "MATCH COMPLETE", color = ArmaxColors.Amber, fontSize = 16.sp, fontWeight = FontWeight.Black)
                if (rw != null) {
                    Text("MVP: ${rw.mvpName} • Kills: ${rw.totalKills} • Wave: ${rw.waveReached}", color = ArmaxColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("+${rw.xpEarned} XP  •  +${rw.creditsEarned} CR ${if (rw.newHighScore) "• NEW HIGH SCORE!" else ""}", color = ArmaxColors.Cyan, fontSize = 11.sp, fontWeight = FontWeight.Black)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onPlayAgain,
                        colors = ButtonDefaults.buttonColors(containerColor = ArmaxColors.Amber, contentColor = ArmaxColors.Obsidian),
                        shape = RoundedCornerShape(4.dp),
                    ) {
                        Text("PLAY AGAIN", fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                    Button(
                        onClick = onExit,
                        colors = ButtonDefaults.buttonColors(containerColor = ArmaxColors.SurfaceElevated, contentColor = ArmaxColors.TextPrimary),
                        shape = RoundedCornerShape(4.dp),
                    ) {
                        Text("EXIT", fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}
