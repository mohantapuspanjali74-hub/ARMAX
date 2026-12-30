package com.promyth74.armax.feature.lobby

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promyth74.armax.core.common.OperatorCatalog
import com.promyth74.armax.core.common.ProgressionCatalog
import com.promyth74.armax.core.data.FriendRecord
import com.promyth74.armax.core.data.PlayerProfileRecord
import com.promyth74.armax.core.data.SurvivalStatsRecord
import com.promyth74.armax.core.data.WalletBalanceRecord
import com.promyth74.armax.core.data.WalletTransactionRecord
import com.promyth74.armax.core.game.BackpackTier
import com.promyth74.armax.core.game.HealItem
import com.promyth74.armax.core.game.ItemRarity
import com.promyth74.armax.core.game.WeaponCatalog
import com.promyth74.armax.core.theme.ArmaxColors
import com.promyth74.armax.core.theme.ArmaxGlassCard
import com.promyth74.armax.core.theme.ArmaxSectionHeader
import com.promyth74.armax.core.theme.LocalArmaxUiTokens

/**
 * 6. Friends & Squad (offline LAN squad roster persisted in SQLite).
 */
@Composable
fun FriendsSquadScreen(
    playerCallsign: String,
    friends: List<FriendRecord>,
    onAddFriend: (String, String) -> Unit,
    onToggleSquad: (Long, Boolean) -> Unit,
    onRemoveFriend: (Long) -> Unit,
    onOpenLanLobby: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalArmaxUiTokens.current
    var newCallsign by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf("ASSAULT") }
    val roles = listOf("ASSAULT", "RECON", "MEDIC", "SNIPER", "SUPPORT")
    val activeSquad = friends.filter { it.inSquad }

    Row(modifier = modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        // Active Squad Panel
        ArmaxGlassCard(modifier = Modifier.weight(0.42f).fillMaxHeight(), borderAccent = tokens.accent) {
            Column(modifier = Modifier.padding(14.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ArmaxSectionHeader("ACTIVE SQUAD", "${activeSquad.size + 1}/4")
                SquadSlotRow(playerCallsign, "LEADER • ONLINE", tokens.accent)
                activeSquad.take(3).forEach { f ->
                    Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(tokens.elevated).padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text(f.callsign, color = ArmaxColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Black)
                            Text("${f.roleTag} • ${f.status}", color = tokens.secondaryAccent, fontSize = 8.sp)
                        }
                        SmallUiPill("REMOVE", tokens.surface, ArmaxColors.Crimson) { onToggleSquad(f.id, false) }
                    }
                }
                SmallUiPill("OPEN LAN LOBBY →", tokens.accent, Color.White, onOpenLanLobby)
            }
        }

        // Roster & Add Offline Friend
        ArmaxGlassCard(modifier = Modifier.weight(0.58f).fillMaxHeight()) {
            Column(modifier = Modifier.padding(14.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ArmaxSectionHeader("FRIENDS & CONTACTS", "${friends.size} SAVED")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newCallsign,
                        onValueChange = { newCallsign = it.take(16) },
                        label = { Text("Add Operator Callsign", fontSize = 9.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    SmallUiPill("ADD", ArmaxColors.Amber, ArmaxColors.Obsidian) {
                        if (newCallsign.isNotBlank()) {
                            onAddFriend(newCallsign, selectedRole)
                            newCallsign = ""
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    roles.forEach { role ->
                        SmallUiPill(role, if (selectedRole == role) ArmaxColors.Amber else tokens.elevated, if (selectedRole == role) ArmaxColors.Obsidian else ArmaxColors.TextSecondary) { selectedRole = role }
                    }
                }
                if (friends.isEmpty()) {
                    Text("No saved squadmates yet. Add regular LAN friends above.", color = ArmaxColors.TextSecondary, fontSize = 10.sp)
                } else {
                    friends.forEach { f ->
                        Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(tokens.elevated).padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(f.callsign, color = ArmaxColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Black)
                                Text("${f.roleTag} • ${f.status}", color = ArmaxColors.TextSecondary, fontSize = 8.sp)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                SmallUiPill(if (f.inSquad) "IN SQUAD" else "INVITE", if (f.inSquad) Color(0xFF3DDC84) else tokens.secondaryAccent, ArmaxColors.Obsidian) { onToggleSquad(f.id, !f.inSquad) }
                                SmallUiPill("DEL", tokens.surface, ArmaxColors.Crimson) { onRemoveFriend(f.id) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 8. Inventory Vault Screen (lobby-level view of survival gear, medical kit catalog & backpack tiers).
 */
@Composable
fun InventoryVaultScreen(
    survivalStats: SurvivalStatsRecord,
    ownedUnlocksCount: Int,
    onOpenBlaster: () -> Unit,
    onOpenSkins: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalArmaxUiTokens.current
    Column(modifier = modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ArmaxSectionHeader("SURVIVAL INVENTORY VAULT", "OFFLINE STOCK & TELEMETRY")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SmallUiPill("BLASTER STUDIO", tokens.elevated, tokens.secondaryAccent, onOpenBlaster)
                SmallUiPill("SKINS ($ownedUnlocksCount)", tokens.elevated, ArmaxColors.Amber, onOpenSkins)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                "MEDS USED" to "${survivalStats.medsUsed}",
                "REVIVES" to "${survivalStats.revivesCompleted}",
                "RECALLS" to "${survivalStats.recallsUsed}",
                "CRATES LOOTED" to "${survivalStats.cratesLooted}",
            ).forEach { (k, v) ->
                ArmaxGlassCard(modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(v, color = ArmaxColors.Amber, fontSize = 18.sp, fontWeight = FontWeight.Black)
                        Text(k, color = ArmaxColors.TextSecondary, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        ArmaxSectionHeader("FIELD MEDICAL SUPPLIES (6 TIMED ITEMS)")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            HealItem.entries.forEach { med ->
                ArmaxGlassCard(modifier = Modifier.weight(1f), borderAccent = tokens.secondaryAccent.copy(alpha = 0.5f)) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(med.label, color = ArmaxColors.TextPrimary, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        val eff = when {
                            med.shieldRestore > 0 -> "+${med.shieldRestore} SHD"
                            med.armorRestore > 0 -> "+${med.armorRestore} ARM"
                            med.boostRestore > 0 -> "+${med.boostRestore} BST"
                            else -> "+${med.healthRestore} HP"
                        }
                        Text(eff, color = ArmaxColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        Text("${med.channelSeconds}s channel", color = ArmaxColors.TextSecondary, fontSize = 8.sp)
                    }
                }
            }
        }
        ArmaxSectionHeader("BACKPACK CAPACITY TIERS")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BackpackTier.entries.forEach { bp ->
                ArmaxGlassCard(modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(bp.label, color = tokens.secondaryAccent, fontSize = 11.sp, fontWeight = FontWeight.Black)
                        Text("Max Capacity: ${bp.capacity} wt", color = ArmaxColors.TextSecondary, fontSize = 9.sp)
                    }
                }
            }
        }
    }
}

/**
 * 14. Character Customization Screen (Operator suits, visor preview, badges).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharacterCustomizationScreen(
    equippedSuitId: String,
    equippedBadge: String,
    ownedUnlocks: Set<String>,
    onEquipSuit: (String) -> Unit,
    onEquipBadge: (String) -> Unit,
    onOpenStore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalArmaxUiTokens.current
    val current = OperatorCatalog.suitById(equippedSuitId)
    Row(modifier = modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        // Stylized Procedural Operator Silhouette Stage
        ArmaxGlassCard(modifier = Modifier.weight(0.38f).fillMaxHeight(), borderAccent = Color(current.visorHex)) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.size(160.dp)) {
                    val cx = size.width / 2f
                    // Shoulders / Armor
                    drawCircle(Color(current.primaryHex), radius = 56f, center = Offset(cx, size.height * 0.72f))
                    // Helmet
                    drawCircle(Color(current.primaryHex), radius = 34f, center = Offset(cx, size.height * 0.34f))
                    // Glowing tactical visor
                    drawRoundRect(
                        color = Color(current.visorHex),
                        topLeft = Offset(cx - 22f, size.height * 0.29f),
                        size = androidx.compose.ui.geometry.Size(44f, 14f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f),
                    )
                }
                Column(modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(current.label, color = ArmaxColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                    Text("${current.roleTag}  •  BADGE [$equippedBadge]", color = Color(current.visorHex), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        // Suit & Badge Picker
        ArmaxGlassCard(modifier = Modifier.weight(0.62f).fillMaxHeight()) {
            Column(modifier = Modifier.padding(14.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ArmaxSectionHeader("OPERATOR SUITS", "OFFLINE COSMETICS")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OperatorCatalog.suits.forEach { suit ->
                        val unlocked = suit.priceCredits == 0 || suit.id in ownedUnlocks
                        val active = suit.id == equippedSuitId
                        Column(
                            modifier = Modifier
                                .width(132.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) tokens.accent.copy(alpha = 0.24f) else tokens.elevated)
                                .border(1.dp, if (active) Color(suit.visorHex) else tokens.border, RoundedCornerShape(6.dp))
                                .clickable { if (unlocked) onEquipSuit(suit.id) else onOpenStore() }
                                .padding(8.dp),
                        ) {
                            Text(suit.label, color = ArmaxColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                            Text(suit.roleTag, color = Color(suit.visorHex), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            Text(if (active) "EQUIPPED" else if (unlocked) "TAP TO EQUIP" else "STORE (${suit.priceCredits} CR)", color = if (unlocked) Color(0xFF3DDC84) else ArmaxColors.Amber, fontSize = 7.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
                ArmaxSectionHeader("CALLSIGN BADGE")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OperatorCatalog.badges.forEach { badge ->
                        SmallUiPill(badge, if (badge == equippedBadge) ArmaxColors.Amber else tokens.elevated, if (badge == equippedBadge) ArmaxColors.Obsidian else ArmaxColors.TextPrimary) { onEquipBadge(badge) }
                    }
                }
            }
        }
    }
}

/**
 * 15. Offline Store Screen (earn-only Credits & Shards — zero real-money billing).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StoreScreen(
    wallet: WalletBalanceRecord,
    ownedUnlocks: Set<String>,
    onPurchase: (itemId: String, category: String, label: String, creditsCost: Int, shardsCost: Int) -> Boolean,
    onOpenWallet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalArmaxUiTokens.current
    var msg by remember { mutableStateOf("Earn Credits & Shards in matches & missions — 100% offline, zero real money.") }

    val catalog = remember {
        OperatorCatalog.suits.filter { it.priceCredits > 0 }.map {
            StoreItemDef(it.id, "SUIT", it.label, ItemRarity.EPIC, it.priceCredits, 0)
        } + WeaponCatalog.weapons.take(6).mapIndexed { i, w ->
            StoreItemDef("skin_bundle_${w.id}", "SKIN", "${w.name} Hologram Skin", if (i % 2 == 0) ItemRarity.RARE else ItemRarity.LEGENDARY, 300 + i * 90, 0)
        } + listOf(
            StoreItemDef("theme_cyber_pack", "PACK", "Neon Tactical Bundle", ItemRarity.LEGENDARY, 0, 120),
            StoreItemDef("crate_supply_elite", "CRATE", "Elite Supply Crate Token", ItemRarity.RARE, 220, 0),
        )
    }

    Column(modifier = modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ArmaxSectionHeader("ARMORY STORE", "OFFLINE EARNED CURRENCY ONLY")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                SmallUiPill("${wallet.credits} CR  •  ${wallet.shards} SH", ArmaxColors.Amber, ArmaxColors.Obsidian, onOpenWallet)
            }
        }
        Text(msg, color = tokens.secondaryAccent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            catalog.forEach { item ->
                val owned = item.id in ownedUnlocks
                ArmaxGlassCard(modifier = Modifier.width(176.dp), borderAccent = Color(item.rarity.argb).copy(alpha = 0.7f)) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(item.rarity.label, color = Color(item.rarity.argb), fontSize = 7.sp, fontWeight = FontWeight.Black)
                        Text(item.label, color = ArmaxColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        Text(item.category, color = ArmaxColors.TextSecondary, fontSize = 8.sp)
                        val priceLabel = if (item.shardsCost > 0) "${item.shardsCost} SHARDS" else "${item.creditsCost} CREDITS"
                        SmallUiPill(
                            text = if (owned) "OWNED" else "BUY • $priceLabel",
                            bg = if (owned) Color(0xFF3DDC84) else tokens.accent,
                            fg = if (owned) ArmaxColors.Obsidian else Color.White,
                        ) {
                            if (!owned) {
                                msg = if (onPurchase(item.id, item.category, item.label, item.creditsCost, item.shardsCost)) {
                                    "Unlocked ${item.label}!"
                                } else {
                                    "Insufficient balance for ${item.label}."
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class StoreItemDef(val id: String, val category: String, val label: String, val rarity: ItemRarity, val creditsCost: Int, val shardsCost: Int)

/**
 * 16. Currency Wallet Screen.
 */
@Composable
fun WalletScreen(
    wallet: WalletBalanceRecord,
    transactions: List<WalletTransactionRecord>,
    onOpenStore: () -> Unit,
    onOpenMissions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalArmaxUiTokens.current
    Column(modifier = modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ArmaxSectionHeader("CURRENCY WALLET", "EARNED OFFLINE • ZERO REAL-MONEY PURCHASES")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ArmaxGlassCard(modifier = Modifier.weight(1f), borderAccent = ArmaxColors.Amber) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("TACTICAL CREDITS", color = ArmaxColors.TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text("${wallet.credits}", color = ArmaxColors.Amber, fontSize = 28.sp, fontWeight = FontWeight.Black)
                    Text("Earned from matches, missions & Battle Pass", color = ArmaxColors.TextMuted, fontSize = 8.sp)
                }
            }
            ArmaxGlassCard(modifier = Modifier.weight(1f), borderAccent = Color(0xFFB36BFF)) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("AETHER SHARDS", color = ArmaxColors.TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text("${wallet.shards}", color = Color(0xFFB36BFF), fontSize = 28.sp, fontWeight = FontWeight.Black)
                    Text("Used for legendary bundles & mythic gear", color = ArmaxColors.TextMuted, fontSize = 8.sp)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallUiPill("GO TO STORE", tokens.accent, Color.White, onOpenStore)
            SmallUiPill("EARN MORE (MISSIONS)", tokens.secondaryAccent, ArmaxColors.Obsidian, onOpenMissions)
        }
        ArmaxSectionHeader("TRANSACTION LEDGER (${transactions.size})")
        if (transactions.isEmpty()) {
            Text("No transactions yet. Complete a match or claim a mission reward!", color = ArmaxColors.TextSecondary, fontSize = 10.sp)
        } else {
            transactions.forEach { tx ->
                Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(tokens.elevated).padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(tx.reason, color = ArmaxColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    val deltaStr = buildString {
                        if (tx.creditsDelta != 0) append("${if (tx.creditsDelta > 0) "+" else ""}${tx.creditsDelta} CR ")
                        if (tx.shardsDelta != 0) append("${if (tx.shardsDelta > 0) "+" else ""}${tx.shardsDelta} SH")
                    }
                    Text(deltaStr, color = if (tx.creditsDelta >= 0 && tx.shardsDelta >= 0) Color(0xFF3DDC84) else ArmaxColors.Crimson, fontSize = 10.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

/**
 * 17. Missions Screen (dynamic progress driven by real profile & survival_stats).
 */
@Composable
fun MissionsScreen(
    profile: PlayerProfileRecord,
    survivalStats: SurvivalStatsRecord,
    claimedKeys: Set<String>,
    onClaimMission: (rewardKey: String, title: String, credits: Int, shards: Int, xp: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalArmaxUiTokens.current
    Column(modifier = modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ArmaxSectionHeader("MISSIONS & CONTRACTS", "LIVE OFFLINE PROGRESS")
        ProgressionCatalog.missions.forEach { m ->
            val current = m.currentValue(profile.kills, profile.matchesPlayed, profile.wins, survivalStats.medsUsed, survivalStats.revivesCompleted, survivalStats.cratesLooted).coerceAtMost(m.target)
            val key = "mission_${m.id}"
            val claimed = key in claimedKeys
            val ready = current >= m.target && !claimed
            ArmaxGlassCard(modifier = Modifier.fillMaxWidth(), borderAccent = if (ready) Color(0xFF3DDC84) else tokens.border) {
                Row(modifier = Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("[${m.category}] ${m.title}", color = ArmaxColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Black)
                        Text("Progress: $current / ${m.target}  •  +${m.rewardCredits} CR  +${m.rewardShards} SH  +${m.rewardXp} XP", color = ArmaxColors.TextSecondary, fontSize = 9.sp)
                        LinearProgressIndicator(progress = { (current.toFloat() / m.target).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth(0.9f).height(4.dp), color = if (ready) Color(0xFF3DDC84) else tokens.secondaryAccent, trackColor = tokens.surface)
                    }
                    SmallUiPill(
                        text = if (claimed) "CLAIMED" else if (ready) "CLAIM" else "ACTIVE",
                        bg = if (claimed) tokens.elevated else if (ready) Color(0xFF3DDC84) else tokens.surface,
                        fg = if (ready) ArmaxColors.Obsidian else ArmaxColors.TextSecondary,
                    ) {
                        if (ready) onClaimMission(key, "Mission: ${m.title}", m.rewardCredits, m.rewardShards, m.rewardXp.toLong())
                    }
                }
            }
        }
    }
}

/**
 * 18. Rewards Screen (milestone crates & offline streak claims).
 */
@Composable
fun RewardsScreen(
    profile: PlayerProfileRecord,
    claimedKeys: Set<String>,
    onClaimReward: (key: String, title: String, credits: Int, shards: Int, xp: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalArmaxUiTokens.current
    val items = listOf(
        Triple("daily_login_1", "Daily Check-In Supply", Triple(150, 25, 100L)),
        Triple("milestone_lv2", "Rank Level 2 Crate", Triple(250, 40, 120L)),
        Triple("milestone_kills10", "10 Eliminations Medal", Triple(350, 60, 200L)),
        Triple("milestone_veteran", "PRO.MYTH.74 Launch Gift", Triple(500, 100, 250L)),
    )
    Column(modifier = modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ArmaxSectionHeader("REWARDS & MILESTONES", "LEVEL ${profile.level} • ${profile.kills} KILLS")
        items.forEach { (key, title, rw) ->
            val claimed = key in claimedKeys
            val unlocked = when (key) {
                "milestone_lv2" -> profile.level >= 2
                "milestone_kills10" -> profile.kills >= 10
                else -> true
            }
            ArmaxGlassCard(modifier = Modifier.fillMaxWidth(), borderAccent = if (unlocked && !claimed) ArmaxColors.Amber else tokens.border) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(title, color = ArmaxColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Black)
                        Text("+${rw.first} Credits  •  +${rw.second} Shards  •  +${rw.third} XP", color = ArmaxColors.Amber, fontSize = 9.sp)
                    }
                    SmallUiPill(
                        text = if (claimed) "CLAIMED" else if (unlocked) "CLAIM" else "LOCKED",
                        bg = if (claimed) tokens.elevated else if (unlocked) ArmaxColors.Amber else tokens.surface,
                        fg = if (unlocked && !claimed) ArmaxColors.Obsidian else ArmaxColors.TextSecondary,
                    ) {
                        if (unlocked && !claimed) onClaimReward(key, title, rw.first, rw.second, rw.third)
                    }
                }
            }
        }
    }
}

/**
 * 19. Battle Pass Screen (Season 1: PHANTOM SECTOR, 20 tiers unlocked by real player XP).
 */
@Composable
fun BattlePassScreen(
    profile: PlayerProfileRecord,
    claimedKeys: Set<String>,
    onClaimTier: (key: String, title: String, credits: Int, shards: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalArmaxUiTokens.current
    Column(modifier = modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ArmaxSectionHeader("SEASON 1 PASS: PHANTOM SECTOR", "XP ${profile.totalXp} • 20 FREE EARNED TIERS")
        ProgressionCatalog.battlePassTiers.forEach { t ->
            val key = "bp_s1_t${t.tier}"
            val claimed = key in claimedKeys
            val unlocked = profile.totalXp >= t.requiredXp
            ArmaxGlassCard(modifier = Modifier.fillMaxWidth(), borderAccent = if (unlocked && !claimed) tokens.secondaryAccent else tokens.border) {
                Row(modifier = Modifier.fillMaxWidth().padding(9.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(30.dp).clip(CircleShape).background(if (unlocked) tokens.accent else tokens.elevated), contentAlignment = Alignment.Center) {
                            Text("${t.tier}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        }
                        Column {
                            Text(t.title, color = ArmaxColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                            Text("Req ${t.requiredXp} XP  •  +${t.rewardCredits} CR  +${t.rewardShards} SH", color = ArmaxColors.TextSecondary, fontSize = 8.sp)
                        }
                    }
                    SmallUiPill(
                        text = if (claimed) "CLAIMED" else if (unlocked) "CLAIM" else "LOCKED",
                        bg = if (claimed) tokens.elevated else if (unlocked) ArmaxColors.Amber else tokens.surface,
                        fg = if (unlocked && !claimed) ArmaxColors.Obsidian else ArmaxColors.TextSecondary,
                    ) {
                        if (unlocked && !claimed) onClaimTier(key, "Pass Tier ${t.tier}", t.rewardCredits, t.rewardShards)
                    }
                }
            }
        }
    }
}

@Composable
private fun SquadSlotRow(name: String, subtitle: String, color: Color) {
    val tokens = LocalArmaxUiTokens.current
    Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(tokens.elevated).border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(4.dp)).padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column {
            Text(name, color = ArmaxColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Black)
            Text(subtitle, color = color, fontSize = 8.sp, fontWeight = FontWeight.Bold)
        }
        Text("P1", color = color, fontSize = 11.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun SmallUiPill(text: String, bg: Color, fg: Color, onClick: () -> Unit) {
    Text(
        text = text,
        color = fg,
        fontSize = 8.sp,
        fontWeight = FontWeight.Black,
        modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(bg).clickable { onClick() }.padding(horizontal = 8.dp, vertical = 5.dp),
    )
}
