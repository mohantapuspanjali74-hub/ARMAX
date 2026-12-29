package com.promyth74.armax.feature.hud

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import com.promyth74.armax.core.network.ChatScope
import com.promyth74.armax.core.network.LanSessionHolder
import com.promyth74.armax.core.network.LanSessionUiState
import com.promyth74.armax.core.network.QuickCalloutType
import com.promyth74.armax.core.theme.ArmaxColors

/**
 * In-match offline LAN telemetry bar + collapsible quick-comms strip.
 * Surfaces host-authoritative score/timer/zone, RTT, winner banner, and all required callouts:
 * Enemy spotted, Need assistance, Need ammunition, Need healing, Follow me, Revive request, Ping.
 */
@Composable
fun LanCombatOverlay(
    modifier: Modifier = Modifier,
) {
    val flow = LanSessionHolder.currentUiState ?: return
    val lanState by flow.collectAsState(initial = LanSessionUiState())
    val snap = lanState.snapshot ?: return
    var showComms by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        // Top-center host-authoritative scoreboard, timer, safe-zone & victory banner
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(ArmaxColors.Carbon.copy(alpha = 0.88f))
                    .border(1.dp, ArmaxColors.Amber.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("RED ${snap.redScore}", color = ArmaxColors.Crimson, fontSize = 10.sp, fontWeight = FontWeight.Black)
                Text(
                    text = "${snap.remainingSec / 60}:${"%02d".format(snap.remainingSec % 60)}",
                    color = ArmaxColors.TextPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                )
                Text("BLUE ${snap.blueScore}", color = ArmaxColors.Cyan, fontSize = 10.sp, fontWeight = FontWeight.Black)
                Text(
                    text = "${if (lanState.isHost) "HOST" else "${lanState.rttMs}ms"} • ${snap.players.count { it.connected }}P",
                    color = ArmaxColors.Amber,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (snap.zone.shrinking) {
                    Text("ZONE P${snap.zone.phaseIndex + 1}", color = ArmaxColors.Crimson, fontSize = 8.sp, fontWeight = FontWeight.Black)
                }
            }
            snap.winnerLabel?.let { winner ->
                Text(
                    text = winner,
                    color = ArmaxColors.Obsidian,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(ArmaxColors.Amber)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
            lanState.chatLog.lastOrNull()?.let { last ->
                Text(
                    text = "[${last.scope.label}] ${last.senderName}: ${last.text}",
                    color = if (last.scope == ChatScope.TEAM) ArmaxColors.Cyan else ArmaxColors.Amber,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(ArmaxColors.Carbon.copy(alpha = 0.8f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
            lanState.recentEvents.lastOrNull()?.let { ev ->
                Text(
                    text = ev.message,
                    color = Color.White,
                    fontSize = 8.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(ArmaxColors.Crimson.copy(alpha = 0.7f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }

        // Left-edge quick-comms toggle & callout strip
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = if (showComms) "COMMS ×" else "COMMS ▸",
                color = if (showComms) ArmaxColors.Obsidian else ArmaxColors.Cyan,
                fontSize = 9.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (showComms) ArmaxColors.Cyan else ArmaxColors.Carbon.copy(alpha = 0.86f))
                    .border(1.dp, ArmaxColors.Cyan.copy(alpha = 0.6f), RoundedCornerShape(3.dp))
                    .clickable { showComms = !showComms }
                    .padding(horizontal = 8.dp, vertical = 5.dp),
            )
            if (showComms) {
                listOf(
                    QuickCalloutType.ENEMY_SPOTTED,
                    QuickCalloutType.NEED_ASSISTANCE,
                    QuickCalloutType.NEED_AMMO,
                    QuickCalloutType.NEED_HEALING,
                    QuickCalloutType.FOLLOW_ME,
                    QuickCalloutType.REVIVE_REQUEST,
                    QuickCalloutType.TACTICAL_PING,
                ).forEach { call ->
                    Text(
                        text = call.label,
                        color = ArmaxColors.TextPrimary,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(ArmaxColors.Carbon.copy(alpha = 0.9f))
                            .border(1.dp, ArmaxColors.Amber.copy(alpha = 0.55f), RoundedCornerShape(3.dp))
                            .clickable {
                                LanSessionHolder.sendChat(
                                    scope = if (call == QuickCalloutType.ENEMY_SPOTTED) ChatScope.ALL else ChatScope.TEAM,
                                    text = call.message,
                                    callout = call,
                                    pingX = 0.5f,
                                    pingY = 0.5f,
                                )
                                showComms = false
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}
