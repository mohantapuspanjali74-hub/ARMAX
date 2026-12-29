package com.promyth74.armax.feature.blaster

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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promyth74.armax.core.game.AttachmentSlot
import com.promyth74.armax.core.game.BlasterBuild
import com.promyth74.armax.core.game.WeaponCatalog
import com.promyth74.armax.core.theme.ArmaxColors

@Composable
fun BlasterBuilderScreen(
    build: BlasterBuild,
    onUpdateBuild: (BlasterBuild) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeWeapon = WeaponCatalog.weaponById(build.frameId)
    val (stats, scope) = WeaponCatalog.computeEffectiveStats(build)

    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Left: Blaster frame picker
        LazyColumn(
            modifier = Modifier
                .weight(0.30f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Text("BLASTER FRAMES (CC0)", color = ArmaxColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            }
            items(WeaponCatalog.weapons) { weapon ->
                val selected = weapon.id == build.frameId
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (selected) ArmaxColors.Crimson else ArmaxColors.Carbon)
                        .border(1.dp, if (selected) ArmaxColors.Crimson else ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                        .clickable { onUpdateBuild(build.copy(frameId = weapon.id)) }
                        .padding(10.dp),
                ) {
                    Text(weapon.name, color = ArmaxColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Black)
                    Text("${weapon.category.label}  •  ${weapon.glbAssetPath}", color = ArmaxColors.TextPrimary.copy(alpha = 0.78f), fontSize = 10.sp)
                }
            }
        }

        // Center: Modular Attachment Selector
        LazyColumn(
            modifier = Modifier
                .weight(0.42f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text("BUILD YOUR BLASTER — MODULAR SLOTS", color = ArmaxColors.Amber, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            }
            items(AttachmentSlot.entries) { slot ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(ArmaxColors.Carbon)
                        .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                        .padding(10.dp),
                ) {
                    Text(slot.label, color = ArmaxColors.Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val equippedId = build.attachments[slot]
                        WeaponCatalog.attachmentsForSlot(slot).take(3).forEach { att ->
                            val isOn = att.id == equippedId
                            Text(
                                text = att.name,
                                color = if (isOn) ArmaxColors.Obsidian else ArmaxColors.TextPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (isOn) ArmaxColors.Amber else ArmaxColors.SurfaceElevated)
                                    .clickable {
                                        val next = build.attachments.toMutableMap()
                                        if (isOn) next.remove(slot) else next[slot] = att.id
                                        onUpdateBuild(build.copy(attachments = next))
                                    }
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }
        }

        // Right: Live Computed Stats
        Column(
            modifier = Modifier
                .weight(0.28f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(4.dp))
                .background(ArmaxColors.Carbon)
                .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(activeWeapon.name, color = ArmaxColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Black)
            Text("OPTIC: ${scope.label} (${scope.zoomFactor}x)", color = ArmaxColors.Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            StatBar("DAMAGE", stats.damage.toFloat() / 100f, "${stats.damage}")
            StatBar("FIRE RATE", stats.fireRateRpm.toFloat() / 1000f, "${stats.fireRateRpm} RPM")
            StatBar("CELL MAG", stats.magCapacity.toFloat() / 50f, "${stats.magCapacity}")
            StatBar("RANGE", stats.effectiveRangeMeters.toFloat() / 200f, "${stats.effectiveRangeMeters} m")
            StatBar("CONTROL", (1.2f - stats.recoilKick).coerceIn(0f, 1f), "${"%.2f".format(stats.recoilKick)}")
            Text(
                text = "Reload ${"%.2f".format(stats.reloadSeconds)}s  •  ADS ${stats.adsSpeedMs}ms",
                color = ArmaxColors.TextSecondary,
                fontSize = 10.sp,
            )
        }
    }
}

@Composable
private fun StatBar(label: String, progress: Float, valueText: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = ArmaxColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(valueText, color = ArmaxColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(2.dp)),
            color = ArmaxColors.Amber,
            trackColor = ArmaxColors.SurfaceElevated,
        )
    }
}
