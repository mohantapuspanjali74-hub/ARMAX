package com.promyth74.armax.feature.hud

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.promyth74.armax.core.game.CrateKind
import com.promyth74.armax.core.game.GameModeMatchEngine
import com.promyth74.armax.core.game.HealItem
import com.promyth74.armax.core.game.InventoryResult
import com.promyth74.armax.core.game.LifeState
import com.promyth74.armax.core.game.WeaponCatalog
import com.promyth74.armax.core.theme.ArmaxColors

/**
 * Interactive Survival Backpack, Equipment, Quick-Med Channeling, Loot/Death Crate,
 * Revive, and Recall Station overlay. Every control mutates live GameModeMatchEngine state.
 */
@Composable
fun InventoryDrawerOverlay(
    engine: GameModeMatchEngine,
    statusMessage: String?,
    onActionFeedback: (String, Color) -> Unit,
    onMutated: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val inv = engine.inventory
    val rules = engine.survivalRules
    val eq = inv.equipment
    val primary = WeaponCatalog.weaponById(inv.primaryWeaponId)
    val secondary = WeaponCatalog.weaponById(inv.secondaryWeaponId)
    val channel = inv.activeChannel
    val revive = engine.activeRevive
    val crates = engine.worldCrates.filter { !it.isEmpty }
    val scroll = rememberScrollState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ArmaxColors.Obsidian.copy(alpha = 0.82f))
            .padding(horizontal = 24.dp, vertical = 14.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(8.dp))
                .background(ArmaxColors.Carbon.copy(alpha = 0.96f))
                .border(1.5.dp, ArmaxColors.Amber.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "SURVIVAL PACK • ${engine.effectiveMode.title}",
                        color = ArmaxColors.Amber,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp,
                    )
                    Text(
                        text = "WEIGHT ${inv.usedWeight}/${inv.maxCapacity} (${eq.backpack.label}) • MEDS ${engine.totalMedsUsed} • CRATES ${engine.totalCratesLooted}",
                        color = ArmaxColors.TextSecondary,
                        fontSize = 9.sp,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    statusMessage?.let { msg ->
                        Text(
                            text = msg,
                            color = ArmaxColors.Cyan,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = "CLOSE ×",
                        color = ArmaxColors.Obsidian,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(ArmaxColors.Amber)
                            .clickable { onClose() }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            // Backpack Capacity Meter
            LinearProgressIndicator(
                progress = { (inv.usedWeight.toFloat() / inv.maxCapacity.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                color = if (inv.freeCapacity < 8) ArmaxColors.Crimson else ArmaxColors.Cyan,
                trackColor = ArmaxColors.SurfaceElevated,
            )

            // Main Split Content
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // LEFT COLUMN: Vitals, Equipment, Weapons, Revive & Recall
                Column(
                    modifier = Modifier
                        .width(240.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    SectionTitle("VITALS & PROTECTION")
                    VitalBar("SHIELD", engine.playerShield, engine.playerMaxShield, ArmaxColors.Cyan)
                    VitalBar("ARMOR", engine.playerArmor, 100, ArmaxColors.Amber)
                    VitalBar("HEALTH", engine.playerHp, engine.playerMaxHp, if (engine.playerHp < 35) ArmaxColors.Crimson else Color(0xFF3DDC84))
                    VitalBar("BOOST", engine.playerBoost, 100, Color(0xFFC86BFF))
                    val stateColor = when (engine.playerLifeState) {
                        LifeState.ALIVE -> Color(0xFF3DDC84)
                        LifeState.DBNO -> ArmaxColors.Amber
                        LifeState.ELIMINATED -> ArmaxColors.Crimson
                    }
                    Text(
                        text = "STATE: ${engine.playerLifeState.name}" + if (engine.playerDowned) " (${engine.playerBleedOutSec.toInt()}s BLEED)" else "",
                        color = stateColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                    )

                    SectionTitle("EQUIPMENT")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        EquipChip("HELM L${eq.helmetLevel}")
                        EquipChip("VEST L${eq.vestLevel}")
                        EquipChip(eq.backpack.label)
                    }
                    EquipChip("RECALL BEACONS: ${eq.recallBeacons}")

                    SectionTitle("WEAPON SLOTS")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                            .background(ArmaxColors.SurfaceElevated)
                            .padding(7.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text("1. ${primary.code} ${primary.name}", color = ArmaxColors.Amber, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        Text("2. ${secondary.code} ${secondary.name}", color = ArmaxColors.TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = "SWAP SLOTS ⇄",
                            color = ArmaxColors.Obsidian,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(ArmaxColors.Cyan)
                                .clickable {
                                    engine.swapWeaponSlots()
                                    onActionFeedback("Swapped weapon slots", ArmaxColors.Cyan)
                                    onMutated()
                                }
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }

                    // Revive & Recall Section (mode-aware)
                    if (rules.enableTeammateRevive || rules.enableRecallStations || rules.enableRecallBeacon) {
                        SectionTitle("REVIVE & RECALL")
                        if (revive != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(ArmaxColors.Amber.copy(alpha = 0.16f))
                                    .border(1.dp, ArmaxColors.Amber, RoundedCornerShape(4.dp))
                                    .padding(6.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text("REVIVING ${revive.targetId.uppercase()} ${(revive.progress * 100).toInt()}%", color = ArmaxColors.Amber, fontSize = 8.sp, fontWeight = FontWeight.Black)
                                LinearProgressIndicator(
                                    progress = { revive.progress },
                                    modifier = Modifier.fillMaxWidth().height(4.dp),
                                    color = ArmaxColors.Amber,
                                    trackColor = ArmaxColors.Carbon,
                                )
                                SmallActionBtn("CANCEL REVIVE", ArmaxColors.Crimson, Color.White) {
                                    engine.interruptRevive()
                                    onActionFeedback("Revive interrupted", ArmaxColors.Crimson)
                                    onMutated()
                                }
                            }
                        } else if (rules.enableTeammateRevive) {
                            val label = if (engine.playerDowned) "REQUEST SQUAD REVIVE" else "REVIVE ALLY (${rules.reviveHoldSec.toInt()}S)"
                            SmallActionBtn(label, ArmaxColors.Amber, ArmaxColors.Obsidian) {
                                val target = if (engine.playerDowned) "player" else "ally_1"
                                if (engine.startReviveTeammate(target)) {
                                    onActionFeedback("Revive started", ArmaxColors.Amber)
                                    onMutated()
                                } else {
                                    onActionFeedback("Revive unavailable", ArmaxColors.Crimson)
                                }
                            }
                        }

                        if (rules.enableRecallBeacon && eq.recallBeacons > 0 && !engine.playerAlive) {
                            SmallActionBtn("DEPLOY RECALL BEACON (${eq.recallBeacons})", Color(0xFFF5B942), ArmaxColors.Obsidian) {
                                when (val res = engine.useRecallBeacon()) {
                                    is InventoryResult.Ok -> onActionFeedback(res.message, Color(0xFF3DDC84))
                                    is InventoryResult.Failed -> onActionFeedback(res.reason, ArmaxColors.Crimson)
                                }
                                onMutated()
                            }
                        }

                        if (rules.enableRecallStations) {
                            engine.recallStations.forEach { st ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(ArmaxColors.SurfaceElevated)
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text(st.label, color = ArmaxColors.TextPrimary, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                        val sub = if (st.cooldownRemainingSec > 0f) "CD ${st.cooldownRemainingSec.toInt()}s" else "CHARGES ${st.chargesRemaining}"
                                        Text(sub, color = ArmaxColors.TextSecondary, fontSize = 7.sp)
                                    }
                                    SmallActionBtn(
                                        text = if (st.isReady) "RECALL" else "WAIT",
                                        bg = if (st.isReady) ArmaxColors.Cyan else ArmaxColors.Carbon,
                                        fg = if (st.isReady) ArmaxColors.Obsidian else ArmaxColors.TextSecondary,
                                    ) {
                                        when (val res = engine.triggerRecallStation(st.stationId)) {
                                            is InventoryResult.Ok -> onActionFeedback(res.message, ArmaxColors.Cyan)
                                            is InventoryResult.Failed -> onActionFeedback(res.reason, ArmaxColors.Crimson)
                                        }
                                        onMutated()
                                    }
                                }
                            }
                        }
                    }
                }

                // RIGHT COLUMN: Quick-Use Meds, Active Channel, Backpack Items, Crates
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(scroll),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Active Medical Channel Banner
                    channel?.let { ch ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                                .background(ArmaxColors.Cyan.copy(alpha = 0.16f))
                                .border(1.dp, ArmaxColors.Cyan, RoundedCornerShape(4.dp))
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "USING ${ch.healItem.label.uppercase()} (${(ch.progress * 100).toInt()}%)",
                                    color = ArmaxColors.Cyan,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                )
                                LinearProgressIndicator(
                                    progress = { ch.progress },
                                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(2.dp)),
                                    color = ArmaxColors.Cyan,
                                    trackColor = ArmaxColors.Carbon,
                                )
                            }
                            SmallActionBtn("CANCEL", ArmaxColors.Crimson, Color.White) {
                                engine.cancelMedical()
                                onActionFeedback("Cancelled (item kept)", ArmaxColors.Amber)
                                onMutated()
                            }
                        }
                    }

                    // Quick-Use Medical Strip (all 6 items)
                    SectionTitle("QUICK-USE MEDICAL (6 ITEMS)")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        HealItem.entries.forEach { med ->
                            val count = inv.countOf(med)
                            val effectLabel = when {
                                med.shieldRestore > 0 -> "+${med.shieldRestore} SHD"
                                med.armorRestore > 0 -> "+${med.armorRestore} ARM"
                                med.boostRestore > 0 -> "+${med.boostRestore} BST"
                                else -> "+${med.healthRestore} HP"
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (count > 0) ArmaxColors.SurfaceElevated else ArmaxColors.Carbon)
                                    .border(1.dp, if (count > 0) ArmaxColors.Cyan.copy(alpha = 0.5f) else ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                                    .clickable(enabled = count > 0) {
                                        when (val res = engine.startMedical(med)) {
                                            is InventoryResult.Ok -> onActionFeedback(res.message, ArmaxColors.Cyan)
                                            is InventoryResult.Failed -> onActionFeedback(res.reason, ArmaxColors.Crimson)
                                        }
                                        onMutated()
                                    }
                                    .padding(horizontal = 4.dp, vertical = 5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(med.label.split(" ").first().uppercase(), color = if (count > 0) ArmaxColors.TextPrimary else ArmaxColors.TextSecondary, fontSize = 7.sp, fontWeight = FontWeight.Black)
                                Text(effectLabel, color = ArmaxColors.Amber, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                                Text("x$count • ${med.channelSeconds}s", color = ArmaxColors.Cyan, fontSize = 7.sp)
                            }
                        }
                    }

                    // Backpack Items
                    SectionTitle("BACKPACK ITEMS (${inv.items.size})")
                    if (inv.items.isEmpty()) {
                        Text("Backpack empty.", color = ArmaxColors.TextSecondary, fontSize = 9.sp)
                    } else {
                        inv.items.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(ArmaxColors.SurfaceElevated)
                                    .border(1.dp, Color(item.rarity.argb).copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        text = "${item.name}  x${item.quantity}",
                                        color = ArmaxColors.TextPrimary,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Black,
                                    )
                                    Text(
                                        text = "${item.rarity.label} • ${item.category.label} • WT ${item.totalWeight}",
                                        color = Color(item.rarity.argb),
                                        fontSize = 7.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    item.healItem?.let { med ->
                                        SmallActionBtn("USE", ArmaxColors.Cyan, ArmaxColors.Obsidian) {
                                            when (val res = engine.startMedical(med)) {
                                                is InventoryResult.Ok -> onActionFeedback(res.message, ArmaxColors.Cyan)
                                                is InventoryResult.Failed -> onActionFeedback(res.reason, ArmaxColors.Crimson)
                                            }
                                            onMutated()
                                        }
                                    }
                                    SmallActionBtn("DROP", ArmaxColors.Amber, ArmaxColors.Obsidian) {
                                        if (engine.dropInventoryItem(item.id, 1)) {
                                            onActionFeedback("Dropped ${item.name}", ArmaxColors.Amber)
                                            onMutated()
                                        }
                                    }
                                    SmallActionBtn("DISC", ArmaxColors.Crimson, Color.White) {
                                        if (engine.discardInventoryItem(item.id, 1)) {
                                            onActionFeedback("Discarded ${item.name}", ArmaxColors.Crimson)
                                            onMutated()
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Nearby Loot Crates & Death Crates
                    SectionTitle("NEARBY CRATES (${crates.size})")
                    if (crates.isEmpty()) {
                        Text("No crates nearby.", color = ArmaxColors.TextSecondary, fontSize = 9.sp)
                    } else {
                        crates.take(5).forEach { crate ->
                            val borderColor = when (crate.kind) {
                                CrateKind.DEATH_CRATE -> ArmaxColors.Crimson
                                CrateKind.DROP_CRATE -> ArmaxColors.Amber
                                CrateKind.LOOT_CRATE -> ArmaxColors.Cyan
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(ArmaxColors.Carbon)
                                    .border(1.dp, borderColor.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                                    .padding(6.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = "${crate.kind.label}: ${crate.label}",
                                    color = borderColor,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Black,
                                )
                                crate.items.forEach { cItem ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${cItem.name} (${cItem.rarity.label}) x${cItem.quantity}",
                                            color = ArmaxColors.TextPrimary,
                                            fontSize = 8.sp,
                                        )
                                        SmallActionBtn("LOOT", Color(cItem.rarity.argb), ArmaxColors.Obsidian) {
                                            when (val res = engine.lootCrateItem(crate.crateId, cItem.id)) {
                                                is InventoryResult.Ok -> onActionFeedback(res.message, Color(0xFF3DDC84))
                                                is InventoryResult.Failed -> onActionFeedback(res.reason, ArmaxColors.Crimson)
                                            }
                                            onMutated()
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        color = ArmaxColors.Amber,
        fontSize = 8.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = 1.sp,
    )
}

@Composable
private fun VitalBar(label: String, value: Int, maxValue: Int, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = ArmaxColors.TextSecondary, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            Text("$value/$maxValue", color = color, fontSize = 8.sp, fontWeight = FontWeight.Black)
        }
        LinearProgressIndicator(
            progress = { (value.toFloat() / maxValue.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
            color = color,
            trackColor = ArmaxColors.SurfaceElevated,
        )
    }
}

@Composable
private fun EquipChip(text: String) {
    Text(
        text = text,
        color = ArmaxColors.TextPrimary,
        fontSize = 7.sp,
        fontWeight = FontWeight.Black,
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(ArmaxColors.SurfaceElevated)
            .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(3.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp),
    )
}

@Composable
private fun SmallActionBtn(text: String, bg: Color, fg: Color, onClick: () -> Unit) {
    Text(
        text = text,
        color = fg,
        fontSize = 7.sp,
        fontWeight = FontWeight.Black,
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(bg)
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 3.dp),
    )
}
