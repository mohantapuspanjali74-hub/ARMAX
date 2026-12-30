package com.promyth74.armax.feature.hud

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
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
import com.promyth74.armax.core.common.QualityProfile
import com.promyth74.armax.core.game.ReticleColorPreset
import com.promyth74.armax.core.game.ReticleStyle
import com.promyth74.armax.core.game.ScopeCatalog
import com.promyth74.armax.core.game.ScopeCustomization
import com.promyth74.armax.core.game.ScopeSkinTheme
import com.promyth74.armax.core.game.ScopeTier
import com.promyth74.armax.core.theme.ArmaxColors
import com.promyth74.armax.core.theme.LocalArmaxUiTokens

/**
 * 12. Dedicated Scope Customization Screen with live optical reticle preview for all 11 scopes.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScopeCustomizationScreen(
    customization: ScopeCustomization,
    scopeSensitivities: Map<String, Float>,
    qualityProfile: QualityProfile,
    onUpdateCustomization: (ScopeCustomization) -> Unit,
    onUpdateScopeSensitivities: (Map<String, Float>) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalArmaxUiTokens.current
    var previewTier by remember { mutableStateOf(ScopeTier.SNIPER) }
    val def = ScopeCatalog.forTier(previewTier)
    val curSens = scopeSensitivities[previewTier.name] ?: def.defaultSensitivityScale

    Row(
        modifier = modifier.fillMaxSize().padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Live Optical Preview
        Box(
            modifier = Modifier
                .weight(0.46f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF0A1219))
                .border(1.dp, tokens.secondaryAccent.copy(alpha = 0.55f), RoundedCornerShape(8.dp)),
        ) {
            androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                with(ScopeOverlayRenderer) {
                    drawScopeOverlay(
                        scopeTier = previewTier,
                        customization = customization,
                        adsBlend = 1.0f,
                        activeZoom = def.maxZoom,
                        recoilKick = 0f,
                        qualityProfile = qualityProfile,
                    )
                }
            }
            Text(
                text = "${def.displayName} • ${"%.1f".format(def.maxZoom)}x",
                color = ArmaxColors.Amber,
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
            )
            Text(
                text = "BACK",
                color = ArmaxColors.Obsidian,
                fontSize = 9.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).clip(RoundedCornerShape(4.dp)).background(ArmaxColors.Amber).clickable { onBack() }.padding(horizontal = 9.dp, vertical = 4.dp),
            )
        }

        // Customization Controls
        Column(
            modifier = Modifier
                .weight(0.54f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(8.dp))
                .background(tokens.surface.copy(alpha = 0.94f))
                .border(1.dp, tokens.border, RoundedCornerShape(8.dp))
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("SCOPE CUSTOMIZATION", color = ArmaxColors.Amber, fontSize = 13.sp, fontWeight = FontWeight.Black, letterSpacing = 1.4.sp)

            Text("PREVIEW OPTIC", color = ArmaxColors.TextSecondary, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                ScopeTier.entries.filter { it != ScopeTier.IRON }.forEach { tier ->
                    ScopeChip(ScopeCatalog.forTier(tier).displayName, previewTier == tier) { previewTier = tier }
                }
            }

            Text("RETICLE STYLE", color = ArmaxColors.TextSecondary, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                ScopeChip("AUTO", customization.reticleStyle == null) { onUpdateCustomization(customization.copy(reticleStyle = null)) }
                ReticleStyle.entries.forEach { st ->
                    ScopeChip(st.name, customization.reticleStyle == st) { onUpdateCustomization(customization.copy(reticleStyle = st)) }
                }
            }

            Text("RETICLE COLOUR", color = ArmaxColors.TextSecondary, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                ReticleColorPreset.entries.forEach { col ->
                    ScopeChip(col.name, customization.reticleColor == col) { onUpdateCustomization(customization.copy(reticleColor = col)) }
                }
            }

            Text("SCOPE SKIN", color = ArmaxColors.TextSecondary, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                ScopeSkinTheme.entries.forEach { skin ->
                    ScopeChip(skin.label, customization.scopeSkin == skin) { onUpdateCustomization(customization.copy(scopeSkin = skin)) }
                }
            }

            Text("RETICLE SIZE (${"%.2f".format(customization.reticleSize)}x)", color = ArmaxColors.TextSecondary, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            Slider(
                value = customization.reticleSize,
                onValueChange = { onUpdateCustomization(customization.copy(reticleSize = it)) },
                valueRange = 0.6f..1.6f,
                colors = SliderDefaults.colors(thumbColor = ArmaxColors.Amber, activeTrackColor = tokens.accent),
            )

            Text("BRIGHTNESS (${(customization.brightness * 100).toInt()}%)", color = ArmaxColors.TextSecondary, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            Slider(
                value = customization.brightness,
                onValueChange = { onUpdateCustomization(customization.copy(brightness = it)) },
                valueRange = 0.4f..1.4f,
                colors = SliderDefaults.colors(thumbColor = ArmaxColors.Amber, activeTrackColor = tokens.accent),
            )

            Text("${def.displayName.uppercase()} SENSITIVITY (${"%.2f".format(curSens)}x)", color = ArmaxColors.TextSecondary, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            Slider(
                value = curSens.coerceIn(0.1f, 2.0f),
                onValueChange = { v -> onUpdateScopeSensitivities(scopeSensitivities + (previewTier.name to v)) },
                valueRange = 0.1f..2.0f,
                colors = SliderDefaults.colors(thumbColor = tokens.secondaryAccent, activeTrackColor = tokens.secondaryAccent),
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("PERIPHERAL BLUR (ADAPTIVE)", color = ArmaxColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Switch(checked = customization.blurEnabled, onCheckedChange = { onUpdateCustomization(customization.copy(blurEnabled = it)) })
            }
        }
    }
}

@Composable
private fun ScopeChip(label: String, active: Boolean, onClick: () -> Unit) {
    val tokens = LocalArmaxUiTokens.current
    Text(
        text = label,
        color = if (active) ArmaxColors.Obsidian else ArmaxColors.TextPrimary,
        fontSize = 8.sp,
        fontWeight = FontWeight.Black,
        modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(if (active) ArmaxColors.Amber else tokens.elevated).border(1.dp, if (active) ArmaxColors.Amber else tokens.border, RoundedCornerShape(4.dp)).clickable { onClick() }.padding(horizontal = 8.dp, vertical = 4.dp),
    )
}
