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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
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
import com.promyth74.armax.core.game.WeaponCatalog
import com.promyth74.armax.core.game.WeaponCategory
import com.promyth74.armax.core.render.ArmaxBlaster3dSurfaceView
import com.promyth74.armax.core.render.ModelTelemetry
import com.promyth74.armax.core.theme.ArmaxColors
import com.promyth74.armax.core.theme.HolographicPanel

@Composable
fun BlasterBuilderScreen(
    build: BlasterBuild,
    onUpdateBuild: (BlasterBuild) -> Unit,
    qualityProfile: QualityProfile = QualityProfile.BALANCED,
    modifier: Modifier = Modifier,
) {
    val activeWeapon = WeaponCatalog.weaponById(build.frameId)
    val activeSkin = WeaponCatalog.resolveSkin(build)
    val (stats, scope) = WeaponCatalog.computeEffectiveStats(build)
    var selectedCategory by remember { mutableStateOf<WeaponCategory?>(null) }
    var telemetry by remember { mutableStateOf<ModelTelemetry?>(null) }
    var glViewRef by remember { mutableStateOf<ArmaxBlaster3dSurfaceView?>(null) }

    val displayedWeapons = remember(selectedCategory) {
        if (selectedCategory == null) WeaponCatalog.weapons
        else WeaponCatalog.weaponsInCategory(selectedCategory!!)
    }

    LaunchedEffect(build) {
        glViewRef?.setBuild(build)
    }
    LaunchedEffect(qualityProfile) {
        glViewRef?.setQualityProfile(qualityProfile)
    }
    DisposableEffect(Unit) {
        onDispose { glViewRef?.releaseRenderer() }
    }

    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        // Left: Category Filter + All 30 Unique Weapons List
        Column(
            modifier = Modifier
                .weight(0.27f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FilterChip("ALL (${WeaponCatalog.weapons.size})", selectedCategory == null) {
                    selectedCategory = null
                }
                WeaponCategory.entries.forEach { cat ->
                    val count = WeaponCatalog.weaponsInCategory(cat).size
                    FilterChip("${cat.shortLabel} ($count)", selectedCategory == cat) {
                        selectedCategory = cat
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                items(displayedWeapons, key = { it.id }) { weapon ->
                    val selected = weapon.id == activeWeapon.id
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (selected) ArmaxColors.Crimson else ArmaxColors.Carbon)
                            .border(1.dp, if (selected) ArmaxColors.Crimson else ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                            .clickable {
                                val safeAttachments = build.attachments.filterKeys { it in weapon.compatibleSlots }
                                onUpdateBuild(
                                    BlasterBuild(
                                        frameId = weapon.id,
                                        attachments = safeAttachments,
                                        skinId = weapon.defaultSkin.id,
                                    ),
                                )
                            }
                            .padding(horizontal = 9.dp, vertical = 7.dp),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(weapon.name, color = ArmaxColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                            Text(weapon.fireMode.label, color = ArmaxColors.Amber, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = "${weapon.category.shortLabel} • DMG ${weapon.baseStats.damage}${if (weapon.baseStats.pelletCount > 1) "x${weapon.baseStats.pelletCount}" else ""} • ${weapon.baseStats.magCapacity} RD",
                            color = ArmaxColors.TextPrimary.copy(alpha = 0.78f),
                            fontSize = 8.sp,
                        )
                    }
                }
            }
        }

        // Center: Live Interactive 3D OpenGL ES 3.0 Turntable + Skin Picker + Attachment Controls
        Column(
            modifier = Modifier
                .weight(0.45f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            HolographicPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.50f),
                accentColor = ArmaxColors.Cyan,
                lowEndMode = qualityProfile == QualityProfile.LOW,
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        ArmaxBlaster3dSurfaceView(ctx) { info ->
                            telemetry = info
                        }.also {
                            it.setQualityProfile(qualityProfile)
                            it.setBuild(build)
                            glViewRef = it
                        }
                    },
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(7.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Badge("GLES 3.0 • ${telemetry?.format ?: "3D"}", ArmaxColors.Cyan)
                    telemetry?.let { info ->
                        Badge("${info.triangleCount} TRIS • ${info.lodLabel}", ArmaxColors.Amber)
                    }
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(7.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    ActionPill("FIRE ANIM", ArmaxColors.Crimson) { glViewRef?.triggerFireAnim() }
                    ActionPill("RELOAD ANIM", ArmaxColors.Amber) { glViewRef?.triggerReloadAnim() }
                }
            }

            // Live 3-Skin Swatch Bar for Active Weapon
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .background(ArmaxColors.Carbon)
                    .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("SKINS (${activeWeapon.availableSkins.size})", color = ArmaxColors.Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    activeWeapon.availableSkins.forEach { skin ->
                        val isOn = skin.id == activeSkin.id
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (isOn) ArmaxColors.SurfaceElevated else Color.Transparent)
                                .border(1.dp, if (isOn) Color(skin.accentArgb) else ArmaxColors.SurfaceBorder, RoundedCornerShape(3.dp))
                                .clickable { onUpdateBuild(build.copy(skinId = skin.id)) }
                                .padding(horizontal = 7.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(Color(skin.secondaryArgb))
                                    .border(1.dp, Color(skin.accentArgb), CircleShape),
                            )
                            Text(
                                text = "${skin.displayName.uppercase()} • ${skin.pattern.label}",
                                color = if (isOn) ArmaxColors.TextPrimary else ArmaxColors.TextSecondary,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            // Compatible Attachment Slots
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.42f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                items(AttachmentSlot.entries.filter { it in activeWeapon.compatibleSlots }) { slot ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                            .background(ArmaxColors.Carbon)
                            .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(slot.label, color = ArmaxColors.Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            val equippedId = build.attachments[slot]
                            WeaponCatalog.attachmentsForSlot(slot).take(3).forEach { att ->
                                val isOn = att.id == equippedId
                                Text(
                                    text = att.name,
                                    color = if (isOn) ArmaxColors.Obsidian else ArmaxColors.TextPrimary,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(if (isOn) ArmaxColors.Amber else ArmaxColors.SurfaceElevated)
                                        .clickable {
                                            val next = build.attachments.toMutableMap()
                                            if (isOn) next.remove(slot) else next[slot] = att.id
                                            onUpdateBuild(build.copy(attachments = next))
                                        }
                                        .padding(horizontal = 6.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Right: Full Data-Driven Stats & Weapon Profile
        HolographicPanel(
            modifier = Modifier
                .weight(0.28f)
                .fillMaxHeight(),
            accentColor = ArmaxColors.Amber,
            lowEndMode = qualityProfile == QualityProfile.LOW,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(11.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("${activeWeapon.code} • ${activeWeapon.name}", color = ArmaxColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Black)
                Text("${activeWeapon.fireMode.label} • ${activeWeapon.ammoType.label} • ${scope.label} (${scope.zoomFactor}x)", color = ArmaxColors.Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text("SKIN: ${activeSkin.displayName} (${activeSkin.theme.rarity.label})", color = Color(activeSkin.accentArgb), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                StatBar("DAMAGE", (stats.damage * stats.pelletCount).toFloat() / 140f, if (stats.pelletCount > 1) "${stats.damage}x${stats.pelletCount}" else "${stats.damage}")
                StatBar("FIRE RATE", stats.fireRateRpm.toFloat() / 1100f, "${stats.fireRateRpm} RPM")
                StatBar("ACCURACY", stats.accuracyRating, "${(stats.accuracyRating * 100).toInt()}%")
                StatBar("MAG SIZE", stats.magCapacity.toFloat() / 55f, "${stats.magCapacity} RD")
                StatBar("RANGE", stats.effectiveRangeMeters.toFloat() / 220f, "${stats.effectiveRangeMeters} m")
                StatBar("CONTROL", (1.25f - stats.recoilKick).coerceIn(0f, 1f), "${"%.2f".format(stats.recoilKick)}")
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "Reload ${"%.2f".format(stats.reloadSeconds)}s • ADS ${stats.adsSpeedMs}ms • Crit ${"%.1f".format(stats.headshotMultiplier)}x",
                    color = ArmaxColors.TextSecondary,
                    fontSize = 9.sp,
                )
                if (stats.splashRadiusNorm > 0f) {
                    Text("AoE Splash Radius: ${(stats.splashRadiusNorm * 100).toInt()}% viewport", color = ArmaxColors.Amber, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
                Text(activeWeapon.description, color = ArmaxColors.TextMuted, fontSize = 8.sp)
            }
        }
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        color = if (selected) ArmaxColors.Obsidian else ArmaxColors.TextSecondary,
        fontSize = 9.sp,
        fontWeight = FontWeight.Black,
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(if (selected) ArmaxColors.Amber else ArmaxColors.Carbon)
            .border(1.dp, if (selected) ArmaxColors.Amber else ArmaxColors.SurfaceBorder, RoundedCornerShape(3.dp))
            .clickable { onClick() }
            .padding(horizontal = 7.dp, vertical = 4.dp),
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
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun ActionPill(text: String, color: Color, onClick: () -> Unit) {
    Text(
        text = text,
        color = ArmaxColors.Obsidian,
        fontSize = 8.sp,
        fontWeight = FontWeight.Black,
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(color)
            .clickable { onClick() }
            .padding(horizontal = 7.dp, vertical = 4.dp),
    )
}

@Composable
private fun StatBar(label: String, progress: Float, valueText: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = ArmaxColors.TextSecondary, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            Text(valueText, color = ArmaxColors.TextPrimary, fontSize = 8.sp, fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp)),
            color = ArmaxColors.Amber,
            trackColor = ArmaxColors.SurfaceElevated,
        )
    }
}
