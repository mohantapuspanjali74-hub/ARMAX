package com.promyth74.armax.feature.blaster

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.viewinterop.AndroidView
import com.promyth74.armax.core.common.QualityProfile
import com.promyth74.armax.core.game.BlasterBuild
import com.promyth74.armax.core.game.WeaponCatalog
import com.promyth74.armax.core.game.WeaponCategory
import com.promyth74.armax.core.game.WeaponSkinTheme
import com.promyth74.armax.core.render.ArmaxBlaster3dSurfaceView
import com.promyth74.armax.core.theme.ArmaxColors
import com.promyth74.armax.core.theme.ArmaxGlassCard
import com.promyth74.armax.core.theme.ArmaxSectionHeader
import com.promyth74.armax.core.theme.LocalArmaxUiTokens

/**
 * 9. Weapon Collection Screen — browse all 30 real data-driven ARMAX weapons, filter, inspect & equip.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeaponCollectionScreen(
    activeWeaponId: String,
    onEquipWeapon: (String) -> Unit,
    onInspectWeapon: (String) -> Unit,
    onOpenWorkbench: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalArmaxUiTokens.current
    var filter by remember { mutableStateOf<WeaponCategory?>(null) }
    val filtered = remember(filter) {
        if (filter == null) WeaponCatalog.weapons else WeaponCatalog.weapons.filter { it.category == filter }
    }

    Column(modifier = modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ArmaxSectionHeader("WEAPON COLLECTION", "${filtered.size} / ${WeaponCatalog.weapons.size} MODELS")
            ArmoryPill("BUILD YOUR BLASTER →", tokens.accent, Color.White, onOpenWorkbench)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            ArmoryPill("ALL", if (filter == null) ArmaxColors.Amber else tokens.elevated, if (filter == null) ArmaxColors.Obsidian else ArmaxColors.TextSecondary) { filter = null }
            WeaponCategory.entries.forEach { cat ->
                ArmoryPill(cat.label, if (filter == cat) ArmaxColors.Amber else tokens.elevated, if (filter == cat) ArmaxColors.Obsidian else ArmaxColors.TextSecondary) { filter = cat }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            filtered.forEach { w ->
                val isActive = w.id == activeWeaponId
                ArmaxGlassCard(modifier = Modifier.width(172.dp), borderAccent = if (isActive) tokens.accent else tokens.border) {
                    Column(modifier = Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("${w.code} • ${w.category.label}", color = tokens.secondaryAccent, fontSize = 7.sp, fontWeight = FontWeight.Black)
                        Text(w.name, color = ArmaxColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        Text("DMG ${w.baseStats.damage} • ${w.baseStats.fireRateRpm} RPM • MAG ${w.baseStats.magCapacity}", color = ArmaxColors.TextSecondary, fontSize = 8.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.padding(top = 3.dp)) {
                            ArmoryPill(if (isActive) "EQUIPPED" else "EQUIP", if (isActive) Color(0xFF3DDC84) else tokens.accent, if (isActive) ArmaxColors.Obsidian else Color.White) { onEquipWeapon(w.id) }
                            ArmoryPill("3D INSPECT", tokens.elevated, ArmaxColors.Amber) { onInspectWeapon(w.id) }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 11. Weapon Inspection Screen — full 3D drag-to-orbit turntable showcase of any weapon model.
 */
@Composable
fun WeaponInspectionScreen(
    weaponId: String,
    activeBuild: BlasterBuild,
    qualityProfile: QualityProfile,
    onEquipBuild: (BlasterBuild) -> Unit,
    onOpenWorkbench: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalArmaxUiTokens.current
    val weapon = WeaponCatalog.weaponById(weaponId)
    var previewBuild by remember(weaponId) {
        mutableStateOf(if (activeBuild.frameId == weaponId) activeBuild else BlasterBuild(weaponId))
    }
    var surfaceRef by remember { mutableStateOf<ArmaxBlaster3dSurfaceView?>(null) }

    Row(modifier = modifier.fillMaxSize().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            modifier = Modifier
                .weight(0.62f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF0A0D12))
                .border(1.dp, tokens.secondaryAccent.copy(alpha = 0.55f), RoundedCornerShape(8.dp)),
        ) {
            AndroidView(
                factory = { ctx ->
                    ArmaxBlaster3dSurfaceView(ctx) {}.also { view ->
                        view.setQualityProfile(qualityProfile)
                        view.setBuild(previewBuild)
                        surfaceRef = view
                    }
                },
                update = { view ->
                    view.setQualityProfile(qualityProfile)
                    view.setBuild(previewBuild)
                },
                modifier = Modifier.fillMaxSize(),
            )
            Text(
                text = "360° DRAG TO INSPECT • ${weapon.glbAssetPath.substringAfterLast('/')}",
                color = tokens.secondaryAccent,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp),
            )
        }
        ArmaxGlassCard(modifier = Modifier.weight(0.38f).fillMaxHeight()) {
            Column(modifier = Modifier.padding(14.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("${weapon.code} • ${weapon.category.label}", color = tokens.secondaryAccent, fontSize = 9.sp, fontWeight = FontWeight.Black)
                Text(weapon.name, color = ArmaxColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Black)
                Text("Fire Mode: ${weapon.fireMode.label} • Ammo: ${weapon.ammoType.label}", color = ArmaxColors.TextSecondary, fontSize = 9.sp)
                val (stats, _) = WeaponCatalog.computeEffectiveStats(previewBuild)
                InspectBar("DAMAGE", stats.damage.toFloat() / 120f, "${stats.damage}")
                InspectBar("ACCURACY", stats.accuracyRating, "${(stats.accuracyRating * 100).toInt()}%")
                InspectBar("STABILITY", stats.stabilityRating, "${(stats.stabilityRating * 100).toInt()}%")
                InspectBar("RANGE", stats.effectiveRangeMeters.toFloat() / 120f, "${stats.effectiveRangeMeters}m")
                Text("QUICK SKINS", color = ArmaxColors.Amber, fontSize = 8.sp, fontWeight = FontWeight.Black)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    weapon.availableSkins.forEach { sk ->
                        ArmoryPill(sk.theme.title.take(8), if (previewBuild.skinId == sk.id) Color(sk.accentArgb) else tokens.elevated, if (previewBuild.skinId == sk.id) ArmaxColors.Obsidian else ArmaxColors.TextPrimary) {
                            previewBuild = previewBuild.copy(skinId = sk.id)
                            surfaceRef?.setBuild(previewBuild)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                    ArmoryPill("EQUIP", tokens.accent, Color.White) { onEquipBuild(previewBuild) }
                    ArmoryPill("WORKBENCH", ArmaxColors.Amber, ArmaxColors.Obsidian, onOpenWorkbench)
                    ArmoryPill("BACK", tokens.elevated, ArmaxColors.TextPrimary, onBack)
                }
            }
        }
    }
}

/**
 * 13. Skin Collection Screen — browse all 90 procedural skins across 10 themes.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SkinCollectionScreen(
    activeBuild: BlasterBuild,
    onEquipSkin: (weaponId: String, skinId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalArmaxUiTokens.current
    var themeFilter by remember { mutableStateOf<WeaponSkinTheme?>(null) }
    val allSkins = remember { WeaponCatalog.weapons.flatMap { w -> w.availableSkins.map { w to it } } }
    val filtered = remember(themeFilter) {
        if (themeFilter == null) allSkins else allSkins.filter { it.second.theme == themeFilter }
    }

    Column(modifier = modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ArmaxSectionHeader("SKIN COLLECTION", "${filtered.size} / ${allSkins.size} PROCEDURAL SHADER SKINS")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            ArmoryPill("ALL THEMES", if (themeFilter == null) ArmaxColors.Amber else tokens.elevated, if (themeFilter == null) ArmaxColors.Obsidian else ArmaxColors.TextSecondary) { themeFilter = null }
            WeaponSkinTheme.entries.forEach { t ->
                ArmoryPill(t.title, if (themeFilter == t) ArmaxColors.Amber else tokens.elevated, if (themeFilter == t) ArmaxColors.Obsidian else ArmaxColors.TextSecondary) { themeFilter = t }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            filtered.take(36).forEach { (weapon, skin) ->
                val isEq = activeBuild.skinId == skin.id
                ArmaxGlassCard(modifier = Modifier.width(156.dp), borderAccent = Color(skin.accentArgb)) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Box(modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(3.dp)).background(Color(skin.accentArgb)))
                        Text(skin.displayName, color = ArmaxColors.TextPrimary, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        Text("${skin.theme.title} • ${weapon.code}", color = ArmaxColors.TextSecondary, fontSize = 7.sp)
                        ArmoryPill(if (isEq) "EQUIPPED" else "EQUIP SKIN", if (isEq) Color(0xFF3DDC84) else Color(skin.accentArgb), ArmaxColors.Obsidian) {
                            onEquipSkin(weapon.id, skin.id)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InspectBar(label: String, progress: Float, textVal: String) {
    val tokens = LocalArmaxUiTokens.current
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = ArmaxColors.TextSecondary, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            Text(textVal, color = ArmaxColors.Amber, fontSize = 8.sp, fontWeight = FontWeight.Black)
        }
        LinearProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(4.dp), color = tokens.secondaryAccent, trackColor = tokens.elevated)
    }
}

@Composable
private fun ArmoryPill(label: String, bg: Color, fg: Color, onClick: () -> Unit) {
    Text(
        text = label,
        color = fg,
        fontSize = 8.sp,
        fontWeight = FontWeight.Black,
        modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(bg).clickable { onClick() }.padding(horizontal = 7.dp, vertical = 4.dp),
    )
}
