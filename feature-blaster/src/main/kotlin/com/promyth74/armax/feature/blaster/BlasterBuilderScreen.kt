package com.promyth74.armax.feature.blaster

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import com.promyth74.armax.core.game.AttachmentSlot
import com.promyth74.armax.core.game.BlasterBuild
import com.promyth74.armax.core.game.BuildShareCodec
import com.promyth74.armax.core.game.ScopeCatalog
import com.promyth74.armax.core.game.WeaponCatalog
import com.promyth74.armax.core.game.WeaponCategory
import com.promyth74.armax.core.game.WeaponMaterialPreset
import com.promyth74.armax.core.render.ArmaxBlaster3dSurfaceView
import com.promyth74.armax.core.render.ModelTelemetry
import com.promyth74.armax.core.theme.ArmaxColors
import com.promyth74.armax.core.theme.DepthGridFloor
import com.promyth74.armax.core.theme.HolographicPanel

data class SavedBuildEntry(
    val id: Long,
    val name: String,
    val frameId: String,
    val build: BlasterBuild,
    val isActive: Boolean,
)

private enum class WorkshopTab(val label: String) {
    ARMORY("ARMORY"),
    PARTS("PARTS"),
    FINISH("FINISH"),
    SAVED("SAVED"),
    COMPARE("COMPARE"),
}

@Composable
fun BlasterBuilderScreen(
    build: BlasterBuild,
    onUpdateBuild: (BlasterBuild) -> Unit,
    qualityProfile: QualityProfile = QualityProfile.BALANCED,
    savedBuilds: List<SavedBuildEntry> = emptyList(),
    onSaveNewBuild: (String, BlasterBuild) -> Unit = { _, _ -> },
    onRenameBuild: (Long, String) -> Unit = { _, _ -> },
    onDeleteBuild: (Long) -> Unit = {},
    onDuplicateBuild: (Long) -> Unit = {},
    onEquipSavedBuild: (SavedBuildEntry) -> Unit = { onUpdateBuild(it.build) },
    onShareBuildCode: (String, String) -> Unit = { _, _ -> },
    onLaunchArPreview: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val activeWeapon = WeaponCatalog.weaponById(build.frameId)
    val activeSkin = WeaponCatalog.resolveSkin(build)
    val activeMaterial = WeaponCatalog.resolveMaterial(build)
    val (stats, scope) = WeaponCatalog.computeEffectiveStats(build)

    var workshopTab by remember { mutableStateOf(WorkshopTab.PARTS) }
    var selectedCategory by remember { mutableStateOf<WeaponCategory?>(null) }
    var selectedSlot by remember { mutableStateOf(AttachmentSlot.OPTIC) }
    var compareTarget by remember { mutableStateOf<BlasterBuild?>(null) }
    var panMode by remember { mutableStateOf(false) }
    var inspectActive by remember { mutableStateOf(false) }
    var telemetry by remember { mutableStateOf<ModelTelemetry?>(null) }
    var glViewRef by remember { mutableStateOf<ArmaxBlaster3dSurfaceView?>(null) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    // Dialog states
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveNameInput by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<SavedBuildEntry?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var showImportDialog by remember { mutableStateOf(false) }
    var importCodeInput by remember { mutableStateOf("") }

    val baselineForDiff = compareTarget ?: BlasterBuild(activeWeapon.id)
    val diff = WeaponCatalog.compareBuilds(build, baselineForDiff)
    val displayedWeapons = remember(selectedCategory) {
        if (selectedCategory == null) WeaponCatalog.weapons
        else WeaponCatalog.weaponsInCategory(selectedCategory!!)
    }

    LaunchedEffect(activeWeapon.id) {
        if (selectedSlot !in activeWeapon.compatibleSlots) {
            selectedSlot = activeWeapon.compatibleSlots.firstOrNull() ?: AttachmentSlot.OPTIC
        }
    }
    LaunchedEffect(build) { glViewRef?.setBuild(build) }
    LaunchedEffect(qualityProfile) { glViewRef?.setQualityProfile(qualityProfile) }
    LaunchedEffect(panMode) { glViewRef?.panMode = panMode }
    DisposableEffect(Unit) { onDispose { glViewRef?.releaseRenderer() } }

    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // LEFT: Premium Workshop Rail (Armory / Parts / Finish / Saved / Compare)
        Column(
            modifier = Modifier
                .weight(0.30f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                WorkshopTab.entries.forEach { tab ->
                    FilterChip(tab.label, workshopTab == tab) { workshopTab = tab }
                }
            }

            when (workshopTab) {
                WorkshopTab.ARMORY -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        FilterChip("ALL (${WeaponCatalog.weapons.size})", selectedCategory == null) { selectedCategory = null }
                        WeaponCategory.entries.forEach { cat ->
                            FilterChip("${cat.shortLabel} (${WeaponCatalog.weaponsInCategory(cat).size})", selectedCategory == cat) {
                                selectedCategory = cat
                            }
                        }
                    }
                    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(displayedWeapons, key = { it.id }) { weapon ->
                            val selected = weapon.id == activeWeapon.id
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (selected) ArmaxColors.Crimson else ArmaxColors.Carbon)
                                    .border(1.dp, if (selected) ArmaxColors.Crimson else ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                                    .clickable {
                                        val safeAtts = build.attachments.filterKeys { it in weapon.compatibleSlots }
                                        onUpdateBuild(
                                            BlasterBuild(
                                                frameId = weapon.id,
                                                attachments = safeAtts,
                                                skinId = weapon.defaultSkin.id,
                                                materialId = build.materialId,
                                            ),
                                        )
                                        statusBanner = "Equipped ${weapon.name}"
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(weapon.name, color = ArmaxColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                    Text(weapon.fireMode.label, color = ArmaxColors.Amber, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                }
                                Text("${weapon.category.shortLabel} • DMG ${weapon.baseStats.damage} • ${weapon.baseStats.magCapacity} RD", color = ArmaxColors.TextPrimary.copy(alpha = 0.78f), fontSize = 8.sp)
                            }
                        }
                    }
                }

                WorkshopTab.PARTS -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        AttachmentSlot.entries.filter { it in activeWeapon.compatibleSlots }.forEach { slot ->
                            val hasPart = build.attachments.containsKey(slot)
                            FilterChip(if (hasPart) "${slot.label} •" else slot.label, selectedSlot == slot) {
                                selectedSlot = slot
                            }
                        }
                    }
                    val slotParts = if (selectedSlot == AttachmentSlot.OPTIC) {
                        WeaponCatalog.attachmentsForSlot(selectedSlot).filter { att ->
                            val tier = att.scopeTier ?: return@filter true
                            ScopeCatalog.isCompatible(tier, activeWeapon.category)
                        }
                    } else {
                        WeaponCatalog.attachmentsForSlot(selectedSlot)
                    }
                    val equippedId = build.attachments[selectedSlot]
                    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        item {
                            Text(
                                text = "COMPATIBLE ${selectedSlot.label} PARTS (${slotParts.size})",
                                color = ArmaxColors.Cyan,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (equippedId != null) {
                            item {
                                Text(
                                    text = "REMOVE ${selectedSlot.label} (RESET TO STOCK)",
                                    color = ArmaxColors.Crimson,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(3.dp))
                                        .border(1.dp, ArmaxColors.Crimson.copy(alpha = 0.5f), RoundedCornerShape(3.dp))
                                        .clickable {
                                            val next = build.attachments.toMutableMap().apply { remove(selectedSlot) }
                                            onUpdateBuild(build.copy(attachments = next))
                                            statusBanner = "Removed ${selectedSlot.label}"
                                        }
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                )
                            }
                        }
                        items(slotParts, key = { it.id }) { att ->
                            val isOn = att.id == equippedId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isOn) ArmaxColors.Amber.copy(alpha = 0.18f) else ArmaxColors.Carbon)
                                    .border(1.dp, if (isOn) ArmaxColors.Amber else ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                                    .clickable {
                                        val next = build.attachments.toMutableMap()
                                        if (isOn) next.remove(selectedSlot) else next[selectedSlot] = att.id
                                        onUpdateBuild(build.copy(attachments = next))
                                        statusBanner = if (isOn) "Removed ${att.name}" else "Mounted ${att.name}"
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(att.name, color = if (isOn) ArmaxColors.Amber else ArmaxColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                    Text(att.summary.ifBlank { "3D Part" }, color = ArmaxColors.TextSecondary, fontSize = 8.sp)
                                }
                                Text(if (isOn) "ON" else "FIT", color = if (isOn) ArmaxColors.Obsidian else ArmaxColors.Cyan, fontSize = 8.sp, fontWeight = FontWeight.Black, modifier = Modifier.clip(RoundedCornerShape(3.dp)).background(if (isOn) ArmaxColors.Amber else ArmaxColors.SurfaceElevated).padding(horizontal = 6.dp, vertical = 2.dp))
                            }
                        }
                    }
                }

                WorkshopTab.FINISH -> {
                    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        item {
                            Text("SKINS (COSMETIC — 3 PER WEAPON)", color = ArmaxColors.Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                        items(activeWeapon.availableSkins, key = { it.id }) { skin ->
                            val isOn = skin.id == activeSkin.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isOn) ArmaxColors.SurfaceElevated else ArmaxColors.Carbon)
                                    .border(1.dp, if (isOn) Color(skin.accentArgb) else ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                                    .clickable {
                                        onUpdateBuild(build.copy(skinId = skin.id, colorHex = null))
                                        statusBanner = "Skin: ${skin.displayName}"
                                    }
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(Color(skin.secondaryArgb)).border(1.dp, Color(skin.accentArgb), CircleShape))
                                Text("${skin.displayName} • ${skin.pattern.label} • ${skin.theme.rarity.label}", color = ArmaxColors.TextPrimary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        item { Text("MATERIALS", color = ArmaxColors.Amber, fontSize = 9.sp, fontWeight = FontWeight.Bold) }
                        items(WeaponMaterialPreset.entries) { mat ->
                            val isOn = mat.id == activeMaterial.id
                            Text(
                                text = "${mat.label}  ${if (isOn) "• ACTIVE" else ""}",
                                color = if (isOn) ArmaxColors.Obsidian else ArmaxColors.TextPrimary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (isOn) ArmaxColors.Amber else ArmaxColors.Carbon)
                                    .border(1.dp, if (isOn) ArmaxColors.Amber else ArmaxColors.SurfaceBorder, RoundedCornerShape(3.dp))
                                    .clickable {
                                        onUpdateBuild(build.copy(materialId = mat.id))
                                        statusBanner = "Material: ${mat.label}"
                                    }
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                            )
                        }
                        item { Text("COLOUR SWATCHES", color = ArmaxColors.Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold) }
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                WeaponCatalog.colorSwatches.chunked(4).forEach { row ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        row.forEach { sw ->
                                            val isOn = build.colorHex == sw.argb
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(Color(sw.argb))
                                                    .border(if (isOn) 2.5.dp else 1.dp, if (isOn) ArmaxColors.Amber else Color.White.copy(alpha = 0.25f), RoundedCornerShape(4.dp))
                                                    .clickable {
                                                        onUpdateBuild(build.copy(colorHex = if (isOn) null else sw.argb))
                                                        statusBanner = if (isOn) "Cleared colour tint" else "Colour: ${sw.label}"
                                                    },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                WorkshopTab.SAVED -> {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        ActionPill("SAVE BUILD", ArmaxColors.Amber) {
                            saveNameInput = build.customName ?: "${activeWeapon.code} Custom"
                            showSaveDialog = true
                        }
                        ActionPill("IMPORT", ArmaxColors.Cyan) {
                            importCodeInput = ""
                            showImportDialog = true
                        }
                    }
                    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (savedBuilds.isEmpty()) {
                            item {
                                Text("No saved builds yet. Customize parts and tap SAVE BUILD to store offline in SQLite.", color = ArmaxColors.TextMuted, fontSize = 9.sp, modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                        items(savedBuilds, key = { it.id }) { entry ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (entry.isActive) ArmaxColors.SurfaceElevated else ArmaxColors.Carbon)
                                    .border(1.dp, if (entry.isActive) ArmaxColors.Amber else ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                                    .padding(7.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(entry.name, color = ArmaxColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                    Text(WeaponCatalog.weaponById(entry.frameId).code, color = ArmaxColors.Cyan, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                    MiniBtn("EQUIP", ArmaxColors.Amber) {
                                        onEquipSavedBuild(entry)
                                        statusBanner = "Equipped '${entry.name}'"
                                    }
                                    MiniBtn("RENAME", ArmaxColors.SurfaceElevated) {
                                        renameTarget = entry
                                        renameInput = entry.name
                                    }
                                    MiniBtn("DUP", ArmaxColors.SurfaceElevated) {
                                        onDuplicateBuild(entry.id)
                                        statusBanner = "Duplicated '${entry.name}'"
                                    }
                                    MiniBtn("CMP", ArmaxColors.Cyan) {
                                        compareTarget = entry.build
                                        workshopTab = WorkshopTab.COMPARE
                                    }
                                    MiniBtn("SHARE", ArmaxColors.SurfaceElevated) {
                                        onShareBuildCode(entry.name, BuildShareCodec.encode(entry.build, entry.name))
                                        statusBanner = "Share code ready for '${entry.name}'"
                                    }
                                    MiniBtn("DEL", ArmaxColors.Crimson) {
                                        onDeleteBuild(entry.id)
                                        statusBanner = "Deleted '${entry.name}'"
                                    }
                                }
                            }
                        }
                    }
                }

                WorkshopTab.COMPARE -> {
                    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        item {
                            Text("COMPARE ACTIVE BUILD AGAINST:", color = ArmaxColors.Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Stock ${activeWeapon.name}",
                                color = if (compareTarget == null) ArmaxColors.Obsidian else ArmaxColors.TextPrimary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (compareTarget == null) ArmaxColors.Amber else ArmaxColors.Carbon)
                                    .clickable { compareTarget = null }
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                            )
                        }
                        items(savedBuilds, key = { it.id }) { entry ->
                            val isSel = compareTarget == entry.build
                            Text(
                                text = "${entry.name} (${WeaponCatalog.weaponById(entry.frameId).code})",
                                color = if (isSel) ArmaxColors.Obsidian else ArmaxColors.TextPrimary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (isSel) ArmaxColors.Cyan else ArmaxColors.Carbon)
                                    .border(1.dp, if (isSel) ArmaxColors.Cyan else ArmaxColors.SurfaceBorder, RoundedCornerShape(3.dp))
                                    .clickable { compareTarget = entry.build }
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                            )
                        }
                        item {
                            Text("Active delta values appear live in green/red on the right stats panel.", color = ArmaxColors.TextMuted, fontSize = 8.sp, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }
        }

        // CENTER: Premium 3D Workbench Viewport (360° Orbit + Zoom + Pan + Animations + AR Preview)
        HolographicPanel(
            modifier = Modifier
                .weight(0.44f)
                .fillMaxHeight(),
            accentColor = Color(activeSkin.accentArgb),
            lowEndMode = qualityProfile == QualityProfile.LOW,
        ) {
            DepthGridFloor(lineColor = ArmaxColors.Cyan.copy(alpha = 0.08f), horizonRatio = 0.62f)
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    ArmaxBlaster3dSurfaceView(ctx) { info -> telemetry = info }.also {
                        it.setQualityProfile(qualityProfile)
                        it.setBuild(build)
                        glViewRef = it
                    }
                },
            )
            // Top Telemetry Strip
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(7.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Badge("GLES 3.0 • ${telemetry?.format ?: "3D"}", ArmaxColors.Cyan)
                telemetry?.let { info ->
                    Badge("${info.triangleCount} TRIS • +${info.attachedCount} MODS", ArmaxColors.Amber)
                }
                statusBanner?.let { msg -> Badge(msg, ArmaxColors.TextPrimary) }
            }
            // Bottom-Left Camera Controls (Orbit/Pan, Zoom -/+, Reset View)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(7.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ActionPill(if (panMode) "PAN" else "ORBIT", if (panMode) ArmaxColors.Cyan else ArmaxColors.SurfaceElevated, darkText = panMode) {
                    panMode = !panMode
                }
                ActionPill("-", ArmaxColors.SurfaceElevated, darkText = false) { glViewRef?.zoomBy(0.82f) }
                ActionPill("+", ArmaxColors.SurfaceElevated, darkText = false) { glViewRef?.zoomBy(1.22f) }
                ActionPill("RST", ArmaxColors.SurfaceElevated, darkText = false) {
                    inspectActive = false
                    glViewRef?.resetCamera()
                }
            }
            // Bottom-Right Animation & AR Preview Controls
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(7.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ActionPill(if (inspectActive) "STOP" else "INSPECT", if (inspectActive) ArmaxColors.Cyan else ArmaxColors.SurfaceElevated, darkText = inspectActive) {
                    inspectActive = !inspectActive
                    glViewRef?.setInspectAnim(inspectActive)
                }
                ActionPill("FIRE", ArmaxColors.Crimson) { glViewRef?.triggerFireAnim() }
                ActionPill("RLD", ArmaxColors.Amber) { glViewRef?.triggerReloadAnim() }
                ActionPill("AR", ArmaxColors.Cyan) { onLaunchArPreview() }
            }
        }

        // RIGHT: All 8 Balanced Stats + Live Diff Deltas + Quick Save/Share/Reset
        HolographicPanel(
            modifier = Modifier
                .weight(0.26f)
                .fillMaxHeight(),
            accentColor = ArmaxColors.Amber,
            lowEndMode = qualityProfile == QualityProfile.LOW,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(build.customName ?: activeWeapon.name, color = ArmaxColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Black)
                Text("${activeWeapon.code} • ${activeWeapon.fireMode.label} • ${scope.label}", color = ArmaxColors.Cyan, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                Text("${activeSkin.displayName} • ${activeMaterial.label}", color = Color(activeSkin.accentArgb), fontSize = 8.sp, fontWeight = FontWeight.Bold)

                StatDeltaBar("DAMAGE", (stats.damage * stats.pelletCount) / 140f, if (stats.pelletCount > 1) "${stats.damage}x${stats.pelletCount}" else "${stats.damage}", diff.damageDelta, positiveGood = true)
                StatDeltaBar("ACCURACY", stats.accuracyRating, "${(stats.accuracyRating * 100).toInt()}%", (diff.accuracyDelta * 100).toInt(), positiveGood = true, unit = "%")
                StatDeltaBar("RECOIL", (1.25f - stats.recoilKick).coerceIn(0f, 1f), "${"%.2f".format(stats.recoilKick)}", (diff.recoilDelta * 100).toInt(), positiveGood = false, unit = "")
                StatDeltaBar("FIRE RATE", stats.fireRateRpm / 1100f, "${stats.fireRateRpm} RPM", diff.rpmDelta, positiveGood = true)
                StatDeltaBar("RELOAD", (4.0f - stats.reloadSeconds).coerceIn(0f, 3.5f) / 3.5f, "${"%.2f".format(stats.reloadSeconds)}s", (diff.reloadSecDelta * 100).toInt(), positiveGood = false, unit = "c")
                StatDeltaBar("RANGE", stats.effectiveRangeMeters / 220f, "${stats.effectiveRangeMeters}m", diff.rangeMetersDelta, positiveGood = true, unit = "m")
                StatDeltaBar("STABILITY", stats.stabilityRating, "${(stats.stabilityRating * 100).toInt()}%", (diff.stabilityDelta * 100).toInt(), positiveGood = true, unit = "%")
                StatDeltaBar("MAGAZINE", stats.magCapacity / 55f, "${stats.magCapacity} RD", diff.magDelta, positiveGood = true)
                StatDeltaBar("ADS SPEED", (420 - stats.adsSpeedMs).coerceIn(0, 360) / 360f, "${stats.adsSpeedMs}ms", diff.adsSpeedMsDelta, positiveGood = false, unit = "ms")

                Spacer(modifier = Modifier.weight(1f))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ActionPill("SAVE", ArmaxColors.Amber, modifier = Modifier.weight(1f)) {
                        saveNameInput = build.customName ?: "${activeWeapon.code} Mod"
                        showSaveDialog = true
                    }
                    ActionPill("SHARE", ArmaxColors.Cyan, modifier = Modifier.weight(1f)) {
                        val title = build.customName ?: activeWeapon.name
                        onShareBuildCode(title, BuildShareCodec.encode(build, title))
                        statusBanner = "Exported build code"
                    }
                    ActionPill("RESET", ArmaxColors.Crimson, modifier = Modifier.weight(1f)) {
                        onUpdateBuild(BlasterBuild(activeWeapon.id, skinId = activeWeapon.defaultSkin.id))
                        statusBanner = "Reset to stock"
                    }
                }
            }
        }
    }

    // Save Build Dialog
    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = ArmaxColors.Carbon,
            title = { Text("SAVE BLASTER BUILD", color = ArmaxColors.Amber, fontWeight = FontWeight.Black, fontSize = 14.sp) },
            text = {
                OutlinedTextField(
                    value = saveNameInput,
                    onValueChange = { saveNameInput = it.take(24) },
                    label = { Text("Build Name", fontSize = 11.sp) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val clean = saveNameInput.trim().ifBlank { "${activeWeapon.code} Custom" }
                    onSaveNewBuild(clean, build.copy(customName = clean))
                    statusBanner = "Saved '$clean'"
                    showSaveDialog = false
                }) { Text("SAVE", color = ArmaxColors.Amber, fontWeight = FontWeight.Black) }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("CANCEL", color = ArmaxColors.TextSecondary) }
            },
        )
    }

    // Rename Dialog
    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = ArmaxColors.Carbon,
            title = { Text("RENAME BUILD", color = ArmaxColors.Cyan, fontWeight = FontWeight.Black, fontSize = 14.sp) },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it.take(24) },
                    label = { Text("New Name", fontSize = 11.sp) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onRenameBuild(target.id, renameInput.trim().ifBlank { target.name })
                    statusBanner = "Renamed to '${renameInput.trim()}'"
                    renameTarget = null
                }) { Text("RENAME", color = ArmaxColors.Cyan, fontWeight = FontWeight.Black) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("CANCEL", color = ArmaxColors.TextSecondary) }
            },
        )
    }

    // Import Offline Build Code Dialog
    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = ArmaxColors.Carbon,
            title = { Text("IMPORT ARMAX-B1 CODE", color = ArmaxColors.Cyan, fontWeight = FontWeight.Black, fontSize = 14.sp) },
            text = {
                OutlinedTextField(
                    value = importCodeInput,
                    onValueChange = { importCodeInput = it },
                    label = { Text("Paste ARMAX-B1:... code", fontSize = 11.sp) },
                    maxLines = 3,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val res = BuildShareCodec.decode(importCodeInput)
                    res.onSuccess { imported ->
                        onUpdateBuild(imported)
                        statusBanner = "Imported ${imported.customName ?: imported.frameId}"
                        showImportDialog = false
                    }.onFailure { err ->
                        statusBanner = "Import failed: ${err.message}"
                        showImportDialog = false
                    }
                }) { Text("IMPORT", color = ArmaxColors.Amber, fontWeight = FontWeight.Black) }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("CANCEL", color = ArmaxColors.TextSecondary) }
            },
        )
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        color = if (selected) ArmaxColors.Obsidian else ArmaxColors.TextSecondary,
        fontSize = 8.sp,
        fontWeight = FontWeight.Black,
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(if (selected) ArmaxColors.Amber else ArmaxColors.Carbon)
            .border(1.dp, if (selected) ArmaxColors.Amber else ArmaxColors.SurfaceBorder, RoundedCornerShape(3.dp))
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 4.dp),
    )
}

@Composable
private fun Badge(text: String, color: Color) {
    Text(
        text = text,
        color = color,
        fontSize = 8.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(ArmaxColors.Obsidian.copy(alpha = 0.8f))
            .padding(horizontal = 5.dp, vertical = 2.dp),
    )
}

@Composable
private fun ActionPill(
    text: String,
    color: Color,
    darkText: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(3.dp))
            .background(color)
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (darkText) ArmaxColors.Obsidian else ArmaxColors.TextPrimary,
            fontSize = 8.sp,
            fontWeight = FontWeight.Black,
        )
    }
}

@Composable
private fun MiniBtn(text: String, bg: Color, onClick: () -> Unit) {
    Text(
        text = text,
        color = if (bg == ArmaxColors.SurfaceElevated) ArmaxColors.TextPrimary else ArmaxColors.Obsidian,
        fontSize = 7.sp,
        fontWeight = FontWeight.Black,
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(bg)
            .clickable { onClick() }
            .padding(horizontal = 5.dp, vertical = 3.dp),
    )
}

@Composable
private fun StatDeltaBar(
    label: String,
    progress: Float,
    valueText: String,
    rawDelta: Int,
    positiveGood: Boolean,
    unit: String = "",
) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = ArmaxColors.TextSecondary, fontSize = 7.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (rawDelta != 0) {
                    val isBetter = if (positiveGood) rawDelta > 0 else rawDelta < 0
                    val sign = if (rawDelta > 0) "+" else ""
                    Text(
                        text = "$sign$rawDelta$unit",
                        color = if (isBetter) ArmaxColors.Cyan else ArmaxColors.Crimson,
                        fontSize = 7.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
                Text(valueText, color = ArmaxColors.TextPrimary, fontSize = 7.sp, fontWeight = FontWeight.Bold)
            }
        }
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp)),
            color = ArmaxColors.Amber,
            trackColor = ArmaxColors.SurfaceElevated,
        )
    }
}
