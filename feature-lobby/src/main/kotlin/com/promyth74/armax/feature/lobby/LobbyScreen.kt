package com.promyth74.armax.feature.lobby

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import com.promyth74.armax.core.data.WalletBalanceRecord
import com.promyth74.armax.core.theme.ArmaxColors
import com.promyth74.armax.core.theme.ArmaxGlassCard
import com.promyth74.armax.core.theme.LocalArmaxUiTokens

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
    wallet: WalletBalanceRecord = WalletBalanceRecord(),
    onOpenFriends: () -> Unit = {},
    onOpenInventory: () -> Unit = {},
    onOpenWeaponCollection: () -> Unit = {},
    onOpenSkins: () -> Unit = {},
    onOpenScopes: () -> Unit = {},
    onOpenOperator: () -> Unit = {},
    onOpenStore: () -> Unit = {},
    onOpenWallet: () -> Unit = {},
    onOpenMissions: () -> Unit = {},
    onOpenRewards: () -> Unit = {},
    onOpenBattlePass: () -> Unit = {},
    onOpenHudEditor: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val tokens = LocalArmaxUiTokens.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Left: Numbered Mode Selector
            Column(
                modifier = Modifier.weight(0.30f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("PLAY MODES", color = ArmaxColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.4.sp)
                    Text("VIEW ALL →", color = tokens.secondaryAccent, fontSize = 9.sp, fontWeight = FontWeight.Black, modifier = Modifier.clickable { onOpenModes() })
                }
                Column(
                    modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    GameMode.entries.forEach { mode ->
                        val active = mode == selectedMode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(5.dp))
                                .background(if (active) tokens.accent else tokens.surface.copy(alpha = 0.9f))
                                .border(1.dp, if (active) tokens.accent else tokens.border, RoundedCornerShape(5.dp))
                                .clickable { onSelectMode(mode) }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(mode.code, color = if (active) Color.White else ArmaxColors.TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Black, modifier = Modifier.width(20.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(mode.title, color = ArmaxColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                Text(mode.subtitle, color = if (active) Color.White.copy(alpha = 0.85f) else ArmaxColors.TextSecondary, fontSize = 8.sp, maxLines = 1)
                            }
                            Text(if (mode.maxPlayers == 1) "1P" else "${mode.maxPlayers}P", color = if (active) Color.White else tokens.secondaryAccent, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }

            // Center: Commercial Hero Stage
            Column(
                modifier = Modifier.weight(0.40f).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(tokens.elevated.copy(alpha = 0.88f))
                        .border(1.dp, tokens.secondaryAccent.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Icon(Icons.Default.WifiOff, contentDescription = null, tint = tokens.secondaryAccent, modifier = Modifier.size(13.dp))
                    Text("OFFLINE READY • ${activeQuality.label} ${activeQuality.targetFps} FPS", color = tokens.secondaryAccent, fontSize = 9.sp, fontWeight = FontWeight.Black)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text("ARMAX", color = ArmaxColors.TextPrimary, fontSize = 42.sp, fontWeight = FontWeight.Black, letterSpacing = 7.sp)
                Text("LOADOUT: $activeWeaponName", color = ArmaxColors.Amber, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
                Spacer(modifier = Modifier.height(4.dp))
                Text("${deviceProfile.modelName} • API ${deviceProfile.sdkInt} • ${deviceProfile.gpu.glesLabel} • $bundledAssetCount assets", color = ArmaxColors.TextSecondary, fontSize = 9.sp)
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    LobbyChip("BLASTER STUDIO", tokens.accent, Color.White, onOpenBlaster)
                    LobbyChip("30 WEAPONS", tokens.elevated, ArmaxColors.TextPrimary, onOpenWeaponCollection)
                    LobbyChip("PROFILE LV.${playerProfile.level}", tokens.elevated, ArmaxColors.Amber, onOpenProfile)
                }
            }

            // Right: Wallet, Squad & Deploy CTA
            Column(
                modifier = Modifier.weight(0.30f).fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    ArmaxGlassCard(borderAccent = ArmaxColors.Amber.copy(alpha = 0.6f), modifier = Modifier.fillMaxWidth().clickable { onOpenWallet() }) {
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("ARMAX WALLET", color = ArmaxColors.TextSecondary, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                                        com.promyth74.armax.core.theme.ArCoinEmblem(12.dp)
                                        Text("${wallet.arCoins}", color = ArmaxColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                                        com.promyth74.armax.core.theme.DiamondEmblem(12.dp)
                                        Text("${wallet.diamonds}", color = Color(0xFF2CE6D6), fontSize = 10.sp, fontWeight = FontWeight.Black)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                                        com.promyth74.armax.core.theme.BlasterTokenEmblem(12.dp)
                                        Text("${wallet.blasterTokens}", color = Color(0xFFFF5A36), fontSize = 10.sp, fontWeight = FontWeight.Black)
                                    }
                                }
                            }
                            Text("PASS →", color = tokens.secondaryAccent, fontSize = 9.sp, fontWeight = FontWeight.Black, modifier = Modifier.clickable { onOpenBattlePass() })
                        }
                    }

                    ArmaxGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("SQUAD", color = ArmaxColors.TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Black)
                                Text("MANAGE →", color = tokens.secondaryAccent, fontSize = 8.sp, fontWeight = FontWeight.Black, modifier = Modifier.clickable { onOpenFriends() })
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(30.dp).clip(RoundedCornerShape(4.dp)).background(tokens.accent), contentAlignment = Alignment.Center) {
                                    Text("P1", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                }
                                repeat(3) {
                                    Box(modifier = Modifier.size(30.dp).clip(RoundedCornerShape(4.dp)).background(tokens.elevated).border(1.dp, tokens.border, RoundedCornerShape(4.dp)).clickable { onOpenFriends() }, contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Add, contentDescription = "Squad Slot", tint = ArmaxColors.TextMuted, modifier = Modifier.size(13.dp))
                                    }
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                LobbyChip("EXIT", tokens.elevated, ArmaxColors.TextSecondary, onRequestExit)
                            }
                        }
                    }
                }

                Button(
                    onClick = onDeployPreview,
                    colors = ButtonDefaults.buttonColors(containerColor = ArmaxColors.Amber, contentColor = ArmaxColors.Obsidian),
                    shape = RoundedCornerShape(5.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(selectedMode.title, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Text("DEPLOY TO ARENA", fontSize = 13.sp, fontWeight = FontWeight.Black, letterSpacing = 1.6.sp)
                    }
                }
            }
        }

        // Bottom Commercial Quick-Hub Dock (all 33-screen hubs reachable in 1 tap!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(tokens.surface.copy(alpha = 0.88f))
                .border(1.dp, tokens.border, RoundedCornerShape(6.dp))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LobbyChip("INVENTORY", tokens.elevated, ArmaxColors.TextPrimary, onOpenInventory)
            LobbyChip("SKINS (90)", tokens.elevated, ArmaxColors.TextPrimary, onOpenSkins)
            LobbyChip("SCOPES (11)", tokens.elevated, tokens.secondaryAccent, onOpenScopes)
            LobbyChip("OPERATOR", tokens.elevated, ArmaxColors.TextPrimary, onOpenOperator)
            LobbyChip("STORE", tokens.elevated, ArmaxColors.Amber, onOpenStore)
            LobbyChip("WALLET", tokens.elevated, ArmaxColors.Amber, onOpenWallet)
            LobbyChip("MISSIONS", tokens.elevated, Color(0xFF3DDC84), onOpenMissions)
            LobbyChip("REWARDS", tokens.elevated, Color(0xFF3DDC84), onOpenRewards)
            LobbyChip("BATTLE PASS", tokens.elevated, Color(0xFFB36BFF), onOpenBattlePass)
            LobbyChip("FRIENDS", tokens.elevated, tokens.secondaryAccent, onOpenFriends)
            LobbyChip("HUD EDITOR", tokens.accent.copy(alpha = 0.85f), Color.White, onOpenHudEditor)
        }
    }
}

@Composable
private fun LobbyChip(label: String, bg: Color, fg: Color, onClick: () -> Unit) {
    Text(
        text = label,
        color = fg,
        fontSize = 8.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = 0.8.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .clickable { onClick() }
            .padding(horizontal = 9.dp, vertical = 5.dp),
    )
}
