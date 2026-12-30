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
 * 15. Offline Store Screen (earn-only AR Coins, Diamonds & Blaster Tokens — zero real-money billing).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StoreScreen(
    wallet: WalletBalanceRecord,
    ownedUnlocks: Set<String>,
    onPurchase: (itemId: String, category: String, label: String, creditsCost: Int, shardsCost: Int) -> Boolean,
    onOpenWallet: () -> Unit,
    onPurchaseItem: ((com.promyth74.armax.core.common.StoreCatalogItem) -> Boolean)? = null,
    crateBalances: Map<String, Int> = emptyMap(),
    modifier: Modifier = Modifier,
) {
    val tokens = LocalArmaxUiTokens.current
    var selectedCategory by remember { mutableStateOf(com.promyth74.armax.core.common.StoreCategory.ALL) }
    var msg by remember { mutableStateOf("100% offline store — earn AR Coins, Diamonds & Blaster Tokens in matches. Zero real money.") }

    val items = remember(selectedCategory) {
        if (selectedCategory == com.promyth74.armax.core.common.StoreCategory.ALL) {
            com.promyth74.armax.core.common.EconomyCatalog.storeItems
        } else {
            com.promyth74.armax.core.common.EconomyCatalog.storeItems.filter { it.category == selectedCategory }
        }
    }

    Column(modifier = modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ArmaxSectionHeader("ARMAX STORE", "OFFLINE EARNED CURRENCIES ONLY")
            CurrencyHeaderBar(wallet, onOpenWallet)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            com.promyth74.armax.core.common.StoreCategory.entries.forEach { cat ->
                val sel = selectedCategory == cat
                SmallUiPill(cat.label, if (sel) ArmaxColors.Amber else tokens.elevated, if (sel) ArmaxColors.Obsidian else ArmaxColors.TextSecondary) {
                    selectedCategory = cat
                }
            }
        }
        Text(msg, color = tokens.secondaryAccent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEach { item ->
                val owned = !item.isConsumable && item.id in ownedUnlocks
                val crateQty = item.grantsCrate?.let { crateBalances[it.id] ?: 0 } ?: 0
                ArmaxGlassCard(modifier = Modifier.width(188.dp), borderAccent = Color(item.rarityHex).copy(alpha = 0.72f)) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(item.rarityLabel, color = Color(item.rarityHex), fontSize = 7.sp, fontWeight = FontWeight.Black)
                            Text(
                                text = if (item.grantsCrate != null) "OWN: $crateQty" else item.category.label,
                                color = ArmaxColors.TextMuted,
                                fontSize = 7.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(item.label, color = ArmaxColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        Text(item.subtitle, color = ArmaxColors.TextSecondary, fontSize = 8.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (item.arCoinsCost > 0) {
                                CostBadge(com.promyth74.armax.core.common.CurrencyType.AR_COINS, item.arCoinsCost, Color(0xFFF5B942))
                            }
                            if (item.diamondsCost > 0) {
                                CostBadge(com.promyth74.armax.core.common.CurrencyType.DIAMONDS, item.diamondsCost, Color(0xFF2CE6D6))
                            }
                            if (item.blasterTokensCost > 0) {
                                CostBadge(com.promyth74.armax.core.common.CurrencyType.BLASTER_TOKENS, item.blasterTokensCost, Color(0xFFFF5A36))
                            }
                        }
                        SmallUiPill(
                            text = if (owned) "OWNED" else if (item.isConsumable) "BUY CRATE" else "UNLOCK",
                            bg = if (owned) Color(0xFF3DDC84) else tokens.accent,
                            fg = if (owned) ArmaxColors.Obsidian else Color.White,
                        ) {
                            if (!owned) {
                                val ok = onPurchaseItem?.invoke(item)
                                    ?: onPurchase(item.id, item.category.name, item.label, item.arCoinsCost, item.diamondsCost)
                                msg = if (ok) {
                                    if (item.grantsCrate != null) "Added 1x ${item.label} to Rewards → Crates!" else "Unlocked ${item.label}!"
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

/**
 * 16. Currency Wallet Screen (AR Coins, Diamonds, Blaster Tokens + Integrity Check + Ledger).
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
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ArmaxSectionHeader("CURRENCY WALLET", "EARNED OFFLINE • ZERO REAL-MONEY PURCHASES")
            Text(
                text = if (wallet.integrityOk) "SAVE INTEGRITY: VERIFIED" else "SAVE INTEGRITY: GUARD ACTIVE",
                color = if (wallet.integrityOk) Color(0xFF3DDC84) else ArmaxColors.Crimson,
                fontSize = 8.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.clip(RoundedCornerShape(3.dp)).background(tokens.elevated).padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WalletCurrencyCard(
                type = com.promyth74.armax.core.common.CurrencyType.AR_COINS,
                amount = wallet.arCoins,
                modifier = Modifier.weight(1f),
            )
            WalletCurrencyCard(
                type = com.promyth74.armax.core.common.CurrencyType.DIAMONDS,
                amount = wallet.diamonds,
                modifier = Modifier.weight(1f),
            )
            WalletCurrencyCard(
                type = com.promyth74.armax.core.common.CurrencyType.BLASTER_TOKENS,
                amount = wallet.blasterTokens,
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallUiPill("GO TO STORE", tokens.accent, Color.White, onOpenStore)
            SmallUiPill("EARN MORE (MISSIONS)", tokens.secondaryAccent, ArmaxColors.Obsidian, onOpenMissions)
        }
        ArmaxSectionHeader("TRANSACTION LEDGER (${transactions.size})")
        if (transactions.isEmpty()) {
            Text("No transactions yet. Complete a match, check in daily, or claim a mission reward!", color = ArmaxColors.TextSecondary, fontSize = 10.sp)
        } else {
            transactions.forEach { tx ->
                Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(tokens.elevated).padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(tx.reason, color = ArmaxColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    val deltaStr = buildString {
                        if (tx.arCoinsDelta != 0) append("${if (tx.arCoinsDelta > 0) "+" else ""}${tx.arCoinsDelta} ARC  ")
                        if (tx.diamondsDelta != 0) append("${if (tx.diamondsDelta > 0) "+" else ""}${tx.diamondsDelta} DMD  ")
                        if (tx.blasterTokensDelta != 0) append("${if (tx.blasterTokensDelta > 0) "+" else ""}${tx.blasterTokensDelta} BTK")
                    }.trim()
                    val positive = tx.arCoinsDelta >= 0 && tx.diamondsDelta >= 0 && tx.blasterTokensDelta >= 0
                    Text(deltaStr, color = if (positive) Color(0xFF3DDC84) else ArmaxColors.Crimson, fontSize = 9.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

/**
 * 17. Missions, Achievements & Weapon Mastery Screen.
 */
@Composable
fun MissionsScreen(
    profile: PlayerProfileRecord,
    survivalStats: SurvivalStatsRecord,
    claimedKeys: Set<String>,
    onClaimMission: (rewardKey: String, title: String, credits: Int, shards: Int, xp: Long) -> Unit,
    onClaimBundle: ((rewardKey: String, title: String, bundle: com.promyth74.armax.core.common.CurrencyBundle) -> Unit)? = null,
    weaponMastery: List<com.promyth74.armax.core.data.WeaponMasteryRecord> = emptyList(),
    modifier: Modifier = Modifier,
) {
    val tokens = LocalArmaxUiTokens.current
    var tab by remember { mutableStateOf("DAILY") }
    val dayKey = remember { com.promyth74.armax.core.data.EconomyValidator.dailyBucketKey() }
    val weekKey = remember { com.promyth74.armax.core.data.EconomyValidator.weeklyBucketKey() }
    val bestMasteryLv = weaponMastery.maxOfOrNull { it.level } ?: 1

    fun metricValue(metric: String): Int = when (metric) {
        "MATCHES" -> profile.matchesPlayed
        "KILLS" -> profile.kills
        "WINS" -> profile.wins
        "MEDS" -> survivalStats.medsUsed
        "REVIVES" -> survivalStats.revivesCompleted
        "CRATES" -> survivalStats.cratesLooted
        "LEVEL" -> profile.level
        "MASTERY_LV" -> bestMasteryLv
        "BEST_WAVE" -> profile.bestSoloWave
        else -> 0
    }

    fun claim(key: String, title: String, bundle: com.promyth74.armax.core.common.CurrencyBundle) {
        if (onClaimBundle != null) {
            onClaimBundle(key, title, bundle)
        } else {
            onClaimMission(key, title, bundle.arCoins, bundle.diamonds, bundle.xp)
        }
    }

    Column(modifier = modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ArmaxSectionHeader("MISSIONS, ACHIEVEMENTS & MASTERY", "LOCAL DATE $dayKey")
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf("DAILY", "WEEKLY", "ACHIEVEMENTS", "MASTERY").forEach { t ->
                    SmallUiPill(t, if (tab == t) ArmaxColors.Amber else tokens.elevated, if (tab == t) ArmaxColors.Obsidian else ArmaxColors.TextSecondary) { tab = t }
                }
            }
        }

        when (tab) {
            "DAILY" -> {
                com.promyth74.armax.core.common.EconomyCatalog.dailyMissions.forEach { m ->
                    val current = metricValue(m.metric).coerceAtMost(m.target)
                    val key = "daily_${dayKey}_${m.id}"
                    MissionCard(m.title, m.description, current, m.target, key in claimedKeys, m.reward) {
                        claim(key, "Daily: ${m.title}", m.reward)
                    }
                }
            }
            "WEEKLY" -> {
                com.promyth74.armax.core.common.EconomyCatalog.weeklyMissions.forEach { m ->
                    val current = metricValue(m.metric).coerceAtMost(m.target)
                    val key = "weekly_${weekKey}_${m.id}"
                    MissionCard(m.title, m.description, current, m.target, key in claimedKeys, m.reward) {
                        claim(key, "Weekly: ${m.title}", m.reward)
                    }
                }
            }
            "ACHIEVEMENTS" -> {
                com.promyth74.armax.core.common.EconomyCatalog.achievements.forEach { a ->
                    val current = when (a.id) {
                        "ach_first_match" -> profile.matchesPlayed
                        "ach_kills_10", "ach_kills_25", "ach_kills_100" -> profile.kills
                        "ach_wins_1", "ach_wins_10" -> profile.wins
                        "ach_med_5" -> survivalStats.medsUsed
                        "ach_revive_1" -> survivalStats.revivesCompleted
                        "ach_crate_5" -> survivalStats.cratesLooted
                        "ach_level_3" -> profile.level
                        "ach_mastery_2", "ach_mastery_5" -> bestMasteryLv
                        else -> 0
                    }.coerceAtMost(a.target)
                    val key = "ach_${a.id}"
                    MissionCard("[${a.category}] ${a.title}", a.description, current, a.target, key in claimedKeys, a.reward) {
                        claim(key, "Achievement: ${a.title}", a.reward)
                    }
                }
            }
            "MASTERY" -> {
                if (weaponMastery.isEmpty()) {
                    Text("Complete a match with any blaster to start earning Weapon Mastery XP and Blaster Tokens!", color = ArmaxColors.TextSecondary, fontSize = 10.sp)
                }
                val displayList = if (weaponMastery.isNotEmpty()) weaponMastery else {
                    WeaponCatalog.weapons.take(4).map { com.promyth74.armax.core.data.WeaponMasteryRecord(it.id) }
                }
                displayList.forEach { wm ->
                    val w = WeaponCatalog.weaponById(wm.weaponId)
                    val tier = com.promyth74.armax.core.common.EconomyCatalog.weaponMasteryLevels.firstOrNull { it.level == wm.level }
                        ?: com.promyth74.armax.core.common.EconomyCatalog.weaponMasteryLevels.first()
                    val key = "mastery_${wm.weaponId}_lv${wm.level}"
                    val claimed = key in claimedKeys
                    val canClaim = wm.level >= 2 && !claimed
                    ArmaxGlassCard(modifier = Modifier.fillMaxWidth(), borderAccent = if (canClaim) ArmaxColors.Amber else tokens.border) {
                        Row(modifier = Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("${w.code} ${w.name}  •  LV.${wm.level} ${tier.title.uppercase()}", color = ArmaxColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Black)
                                Text("XP ${wm.xp}  •  ${wm.kills} Kills  •  ${wm.matches} Matches  •  Reward: ${bundleSummary(tier.reward)}", color = ArmaxColors.TextSecondary, fontSize = 8.sp)
                                LinearProgressIndicator(progress = { wm.progress }, modifier = Modifier.fillMaxWidth(0.88f).height(4.dp), color = Color(0xFFFF5A36), trackColor = tokens.surface)
                            }
                            SmallUiPill(
                                text = if (claimed) "CLAIMED" else if (canClaim) "CLAIM" else "LV.2+",
                                bg = if (claimed) tokens.elevated else if (canClaim) ArmaxColors.Amber else tokens.surface,
                                fg = if (canClaim) ArmaxColors.Obsidian else ArmaxColors.TextSecondary,
                            ) {
                                if (canClaim) claim(key, "Mastery ${w.code} Lv.${wm.level}", tier.reward)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 18. Rewards Screen (7-Day Login Streak, Milestones, Reward Crates & Offline Leaderboard).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RewardsScreen(
    profile: PlayerProfileRecord,
    claimedKeys: Set<String>,
    onClaimReward: (key: String, title: String, credits: Int, shards: Int, xp: Long) -> Unit,
    survivalStats: SurvivalStatsRecord = SurvivalStatsRecord(),
    economyMeta: com.promyth74.armax.core.data.EconomyMetaRecord = com.promyth74.armax.core.data.EconomyMetaRecord(),
    crateBalances: Map<String, Int> = emptyMap(),
    onClaimDailyLogin: (() -> com.promyth74.armax.core.common.DailyLoginDay?)? = null,
    onClaimBundle: ((key: String, title: String, bundle: com.promyth74.armax.core.common.CurrencyBundle) -> Unit)? = null,
    onOpenCrate: ((com.promyth74.armax.core.common.RewardCrateType) -> com.promyth74.armax.core.common.CrateDropOutcome?)? = null,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalArmaxUiTokens.current
    var tab by remember { mutableStateOf("LOGIN & MILESTONES") }
    var lastCrateDrop by remember { mutableStateOf<com.promyth74.armax.core.common.CrateDropOutcome?>(null) }
    var feedback by remember { mutableStateOf<String?>(null) }
    val todayEpoch = remember { com.promyth74.armax.core.data.EconomyValidator.currentEpochDay() }
    val loginClaimedToday = economyMeta.lastLoginEpochDay == todayEpoch

    Column(modifier = modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ArmaxSectionHeader("REWARDS, CRATES & RANKING", "LEVEL ${profile.level} • STREAK DAY ${economyMeta.loginStreakDay}")
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf("LOGIN & MILESTONES", "REWARD CRATES", "LEADERBOARD").forEach { t ->
                    SmallUiPill(t, if (tab == t) ArmaxColors.Amber else tokens.elevated, if (tab == t) ArmaxColors.Obsidian else ArmaxColors.TextSecondary) { tab = t }
                }
            }
        }
        feedback?.let { Text(it, color = Color(0xFF3DDC84), fontSize = 9.sp, fontWeight = FontWeight.Black) }

        when (tab) {
            "LOGIN & MILESTONES" -> {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("7-DAY OFFLINE LOGIN STREAK", color = ArmaxColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    SmallUiPill(
                        text = if (loginClaimedToday) "CHECKED IN TODAY" else "CLAIM DAY ${(economyMeta.loginStreakDay % 7) + 1}",
                        bg = if (loginClaimedToday) tokens.elevated else Color(0xFF3DDC84),
                        fg = if (loginClaimedToday) ArmaxColors.TextSecondary else ArmaxColors.Obsidian,
                    ) {
                        if (!loginClaimedToday) {
                            val claimed = onClaimDailyLogin?.invoke()
                            if (claimed != null) feedback = "Claimed ${claimed.title}: ${bundleSummary(claimed.reward)}"
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    com.promyth74.armax.core.common.EconomyCatalog.dailyLoginStreak.forEach { d ->
                        val done = d.day <= economyMeta.loginStreakDay
                        val isNext = !loginClaimedToday && d.day == (economyMeta.loginStreakDay % 7) + 1
                        ArmaxGlassCard(modifier = Modifier.weight(1f), borderAccent = if (isNext) ArmaxColors.Amber else if (done) Color(0xFF3DDC84) else tokens.border) {
                            Column(modifier = Modifier.padding(7.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("D${d.day}", color = if (isNext) ArmaxColors.Amber else ArmaxColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                Text("+${d.reward.arCoins} ARC", color = Color(0xFFF5B942), fontSize = 7.sp, fontWeight = FontWeight.Bold)
                                if (d.reward.diamonds > 0) Text("+${d.reward.diamonds} DMD", color = Color(0xFF2CE6D6), fontSize = 7.sp, fontWeight = FontWeight.Bold)
                                if (d.reward.blasterTokens > 0) Text("+${d.reward.blasterTokens} BTK", color = Color(0xFFFF5A36), fontSize = 7.sp, fontWeight = FontWeight.Bold)
                                if (d.reward.crateType != null) Text("CRATE!", color = Color(0xFFB36BFF), fontSize = 7.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }

                Text("KILL & SURVIVAL MILESTONES", color = tokens.secondaryAccent, fontSize = 10.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 4.dp))
                com.promyth74.armax.core.common.EconomyCatalog.milestoneMissions.forEach { m ->
                    val current = when (m.metric) {
                        "KILLS" -> profile.kills
                        "MEDS" -> survivalStats.medsUsed
                        "CRATES" -> survivalStats.cratesLooted
                        "WINS" -> profile.wins
                        "LEVEL" -> profile.level
                        else -> 0
                    }.coerceAtMost(m.target)
                    val key = "ms_${m.id}"
                    MissionCard(m.title, m.description, current, m.target, key in claimedKeys, m.reward) {
                        if (onClaimBundle != null) onClaimBundle(key, m.title, m.reward)
                        else onClaimReward(key, m.title, m.reward.arCoins, m.reward.diamonds, m.reward.xp)
                    }
                }
            }
            "REWARD CRATES" -> {
                lastCrateDrop?.let { drop ->
                    ArmaxGlassCard(modifier = Modifier.fillMaxWidth(), borderAccent = Color(drop.colorHex)) {
                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("LAST CRATE DROP • ${drop.rarityLabel}", color = Color(drop.colorHex), fontSize = 8.sp, fontWeight = FontWeight.Black)
                                Text(drop.title, color = ArmaxColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Black)
                                Text("+${drop.arCoins} ARC  •  +${drop.diamonds} DMD  •  +${drop.blasterTokens} BTK", color = ArmaxColors.Amber, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                            if (drop.unlockedItemLabel != null) {
                                Text("NEW UNLOCK!", color = Color(0xFF3DDC84), fontSize = 9.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    com.promyth74.armax.core.common.RewardCrateType.entries.forEach { ct ->
                        val qty = crateBalances[ct.id] ?: 0
                        ArmaxGlassCard(modifier = Modifier.width(205.dp), borderAccent = Color(ct.colorHex)) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(ct.rarityLabel, color = Color(ct.colorHex), fontSize = 8.sp, fontWeight = FontWeight.Black)
                                Text(ct.label, color = ArmaxColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Black)
                                Text(ct.description, color = ArmaxColors.TextSecondary, fontSize = 8.sp)
                                Text("IN INVENTORY: $qty", color = if (qty > 0) Color(0xFF3DDC84) else ArmaxColors.TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Black)
                                SmallUiPill(
                                    text = if (qty > 0) "OPEN CRATE" else "GET IN STORE",
                                    bg = if (qty > 0) Color(ct.colorHex) else tokens.elevated,
                                    fg = if (qty > 0) ArmaxColors.Obsidian else ArmaxColors.TextSecondary,
                                ) {
                                    if (qty > 0) {
                                        val res = onOpenCrate?.invoke(ct)
                                        if (res != null) {
                                            lastCrateDrop = res
                                            feedback = "Opened ${ct.label}: ${res.title}!"
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            "LEADERBOARD" -> {
                val rows = com.promyth74.armax.core.common.EconomyCatalog.buildOfflineLeaderboard(
                    localCallsign = profile.callsign,
                    level = profile.level,
                    totalXp = profile.totalXp,
                    kills = profile.kills,
                    wins = profile.wins,
                )
                ArmaxSectionHeader("OFFLINE TACTICAL LEADERBOARD", "RANKED LOCALLY VS AI RIVALS")
                rows.forEach { entry ->
                    val bg = if (entry.isLocalPlayer) tokens.accent.copy(alpha = 0.25f) else tokens.elevated
                    val borderCol = if (entry.isLocalPlayer) ArmaxColors.Amber else tokens.border
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(bg).border(1.dp, borderCol, RoundedCornerShape(4.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("#${entry.rank}", color = if (entry.rank <= 3) ArmaxColors.Amber else ArmaxColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Black, modifier = Modifier.width(28.dp))
                            Column {
                                Text(if (entry.isLocalPlayer) "${entry.callsign} (YOU)" else entry.callsign, color = ArmaxColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Black)
                                Text("LV.${entry.level}  •  ${entry.kills} Kills  •  ${entry.wins} Wins  •  ${entry.totalXp} XP", color = ArmaxColors.TextSecondary, fontSize = 8.sp)
                            }
                        }
                        Text("${entry.rating} PTS", color = if (entry.isLocalPlayer) ArmaxColors.Amber else tokens.secondaryAccent, fontSize = 11.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}

/**
 * 19. Dual Pass Screen: Seasonal Elite Pass (20-Tier Free Track) & Unique ARMAX Pass (10-Tier Collectible Track).
 */
@Composable
fun BattlePassScreen(
    profile: PlayerProfileRecord,
    claimedKeys: Set<String>,
    onClaimTier: (key: String, title: String, credits: Int, shards: Int) -> Unit,
    economyMeta: com.promyth74.armax.core.data.EconomyMetaRecord = com.promyth74.armax.core.data.EconomyMetaRecord(),
    onClaimPassBundle: ((key: String, title: String, bundle: com.promyth74.armax.core.common.CurrencyBundle, exclusiveUnlockId: String?) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalArmaxUiTokens.current
    var showArmaxPass by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                com.promyth74.armax.core.theme.PassShieldEmblem(
                    accentColor = if (showArmaxPass) Color(0xFFB36BFF) else ArmaxColors.Amber,
                    isArmaxPass = showArmaxPass,
                    size = 28.dp,
                )
                ArmaxSectionHeader(
                    if (showArmaxPass) "UNIQUE ARMAX PASS" else "ELITE PASS — SEASON 1",
                    if (showArmaxPass) "${economyMeta.passPoints} PASS PTS • 10 COLLECTIBLE TIERS" else "${profile.totalXp} XP • 20 FREE TRACK TIERS",
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                SmallUiPill("ELITE PASS (20)", if (!showArmaxPass) ArmaxColors.Amber else tokens.elevated, if (!showArmaxPass) ArmaxColors.Obsidian else ArmaxColors.TextSecondary) { showArmaxPass = false }
                SmallUiPill("ARMAX PASS (10)", if (showArmaxPass) Color(0xFFB36BFF) else tokens.elevated, if (showArmaxPass) ArmaxColors.Obsidian else ArmaxColors.TextSecondary) { showArmaxPass = true }
            }
        }

        val tiers = if (showArmaxPass) com.promyth74.armax.core.common.EconomyCatalog.armaxPassTiers else com.promyth74.armax.core.common.EconomyCatalog.elitePassTiers
        val currentPts = if (showArmaxPass) economyMeta.passPoints else profile.totalXp
        val keyPrefix = if (showArmaxPass) "armaxp_t" else "bp_s1_t"
        val accent = if (showArmaxPass) Color(0xFFB36BFF) else tokens.secondaryAccent

        tiers.forEach { t ->
            val key = "$keyPrefix${t.tier}"
            val claimed = key in claimedKeys
            val unlocked = currentPts >= t.requiredPoints
            ArmaxGlassCard(modifier = Modifier.fillMaxWidth(), borderAccent = if (unlocked && !claimed) accent else tokens.border) {
                Row(modifier = Modifier.fillMaxWidth().padding(9.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(30.dp).clip(CircleShape).background(if (unlocked) accent else tokens.elevated), contentAlignment = Alignment.Center) {
                            Text("${t.tier}", color = if (unlocked) ArmaxColors.Obsidian else Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        }
                        Column {
                            Text(t.title, color = ArmaxColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                            Text("${t.subtitle}  •  ${bundleSummary(t.reward)}", color = ArmaxColors.TextSecondary, fontSize = 8.sp)
                        }
                    }
                    SmallUiPill(
                        text = if (claimed) "CLAIMED" else if (unlocked) "CLAIM" else "LOCKED",
                        bg = if (claimed) tokens.elevated else if (unlocked) ArmaxColors.Amber else tokens.surface,
                        fg = if (unlocked && !claimed) ArmaxColors.Obsidian else ArmaxColors.TextSecondary,
                    ) {
                        if (unlocked && !claimed) {
                            if (onClaimPassBundle != null) {
                                onClaimPassBundle(key, t.title, t.reward, t.exclusiveUnlockId)
                            } else {
                                onClaimTier(key, t.title, t.reward.arCoins, t.reward.diamonds)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun bundleSummary(b: com.promyth74.armax.core.common.CurrencyBundle): String = buildString {
    if (b.arCoins > 0) append("+${b.arCoins} ARC  ")
    if (b.diamonds > 0) append("+${b.diamonds} DMD  ")
    if (b.blasterTokens > 0) append("+${b.blasterTokens} BTK  ")
    if (b.xp > 0) append("+${b.xp} XP  ")
    if (b.passPoints > 0) append("+${b.passPoints} PP  ")
    if (b.crateType != null && b.crateCount > 0) append("+${b.crateCount}x ${b.crateType!!.label}")
}.trim()

@Composable
private fun CurrencyHeaderBar(wallet: WalletBalanceRecord, onClick: () -> Unit) {
    val tokens = LocalArmaxUiTokens.current
    Row(
        modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(tokens.elevated).border(1.dp, ArmaxColors.Amber.copy(alpha = 0.5f), RoundedCornerShape(5.dp)).clickable { onClick() }.padding(horizontal = 9.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CostBadge(com.promyth74.armax.core.common.CurrencyType.AR_COINS, wallet.arCoins, Color(0xFFF5B942))
        CostBadge(com.promyth74.armax.core.common.CurrencyType.DIAMONDS, wallet.diamonds, Color(0xFF2CE6D6))
        CostBadge(com.promyth74.armax.core.common.CurrencyType.BLASTER_TOKENS, wallet.blasterTokens, Color(0xFFFF5A36))
    }
}

@Composable
private fun CostBadge(type: com.promyth74.armax.core.common.CurrencyType, amount: Int, color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        com.promyth74.armax.core.theme.CurrencyEmblem(type, 13.dp)
        Text("$amount", color = color, fontSize = 9.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun WalletCurrencyCard(type: com.promyth74.armax.core.common.CurrencyType, amount: Int, modifier: Modifier = Modifier) {
    val col = Color(type.colorHex)
    ArmaxGlassCard(modifier = modifier, borderAccent = col) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                com.promyth74.armax.core.theme.CurrencyEmblem(type, 22.dp)
                Text(type.label.uppercase(), color = col, fontSize = 10.sp, fontWeight = FontWeight.Black)
            }
            Text("$amount", color = ArmaxColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Black)
            Text(type.description, color = ArmaxColors.TextMuted, fontSize = 8.sp)
        }
    }
}

@Composable
private fun MissionCard(
    title: String,
    description: String,
    current: Int,
    target: Int,
    claimed: Boolean,
    reward: com.promyth74.armax.core.common.CurrencyBundle,
    onClaim: () -> Unit,
) {
    val tokens = LocalArmaxUiTokens.current
    val ready = current >= target && !claimed
    ArmaxGlassCard(modifier = Modifier.fillMaxWidth(), borderAccent = if (ready) Color(0xFF3DDC84) else tokens.border) {
        Row(modifier = Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = ArmaxColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                Text("$description  •  $current / $target", color = ArmaxColors.TextSecondary, fontSize = 8.sp)
                Text(bundleSummary(reward), color = ArmaxColors.Amber, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                LinearProgressIndicator(progress = { (current.toFloat() / target.coerceAtLeast(1)).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth(0.9f).height(4.dp), color = if (ready) Color(0xFF3DDC84) else tokens.secondaryAccent, trackColor = tokens.surface)
            }
            SmallUiPill(
                text = if (claimed) "CLAIMED" else if (ready) "CLAIM" else "ACTIVE",
                bg = if (claimed) tokens.elevated else if (ready) Color(0xFF3DDC84) else tokens.surface,
                fg = if (ready) ArmaxColors.Obsidian else ArmaxColors.TextSecondary,
            ) { if (ready) onClaim() }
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

