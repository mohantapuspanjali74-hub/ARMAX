package com.promyth74.armax.feature.hud

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promyth74.armax.core.common.HudControlId
import com.promyth74.armax.core.common.HudHandedness
import com.promyth74.armax.core.common.HudLayoutConfig
import com.promyth74.armax.core.common.HudLayoutPreset
import com.promyth74.armax.core.theme.ArmaxColors
import com.promyth74.armax.core.theme.LocalArmaxUiTokens
import kotlin.math.roundToInt

/**
 * Full interactive landscape HUD Layout Editor supporting:
 * - Drag & drop for all 18 controls
 * - Resize (0.60x..1.60x), Opacity (20%..100%), fine X/Y position sliders, Visibility toggle
 * - Left-handed / Right-handed mirroring
 * - 4 built-in presets, custom layout save/load, and restore defaults
 */
@Composable
fun HudEditorScreen(
    initialLayout: HudLayoutConfig,
    savedLayouts: List<HudLayoutConfig>,
    onApplyLayout: (HudLayoutConfig) -> Unit,
    onSaveNamedLayout: (HudLayoutConfig) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalArmaxUiTokens.current
    var draft by remember { mutableStateOf(initialLayout) }
    var selectedId by remember { mutableStateOf(HudControlId.FIRE) }
    var customName by remember { mutableStateOf(initialLayout.name) }
    var feedback by remember { mutableStateOf("Drag any button or panel on the grid") }

    val selectedPlacement = draft.placementOf(selectedId)
    val density = LocalDensity.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.background)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Top Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(tokens.surface.copy(alpha = 0.94f))
                .border(1.dp, tokens.border, RoundedCornerShape(6.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("HUD EDITOR", color = tokens.accent, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.4.sp)
                Text("• $feedback", color = tokens.secondaryAccent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                HudEditorChip("RESTORE DEFAULT", false) {
                    draft = HudLayoutConfig.forPreset(HudLayoutPreset.TACTICAL_2_FINGER)
                    customName = draft.name
                    feedback = "Restored Tactical 2-Finger defaults"
                }
                HudEditorChip("SAVE & APPLY", true) {
                    val named = draft.copy(name = customName.trim().take(20).ifBlank { draft.preset.label })
                    onSaveNamedLayout(named)
                    onApplyLayout(named)
                    feedback = "Saved '${named.name}'"
                }
                HudEditorChip("DONE", false) {
                    onApplyLayout(draft)
                    onBack()
                }
            }
        }

        // Split Workspace: Draggable Landscape Preview + Side Inspector
        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // DRAG & DROP CANVAS (18 live controls)
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF0A0E14))
                    .border(1.5.dp, tokens.secondaryAccent.copy(alpha = 0.55f), RoundedCornerShape(6.dp)),
            ) {
                val canvasW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                val canvasH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

                // Alignment grid + center crosshair preview
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val step = 48f
                    var x = step
                    while (x < size.width) {
                        drawLine(Color.White.copy(alpha = 0.05f), Offset(x, 0f), Offset(x, size.height), 1f)
                        x += step
                    }
                    var y = step
                    while (y < size.height) {
                        drawLine(Color.White.copy(alpha = 0.05f), Offset(0f, y), Offset(size.width, y), 1f)
                        y += step
                    }
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    drawLine(tokens.secondaryAccent.copy(alpha = 0.25f), Offset(cx - 24f, cy), Offset(cx + 24f, cy), 1.5f)
                    drawLine(tokens.secondaryAccent.copy(alpha = 0.25f), Offset(cx, cy - 24f), Offset(cx, cy + 24f, ), 1.5f)
                }

                HudControlId.entries.forEach { controlId ->
                    val pl = draft.placementOf(controlId)
                    val isSelected = controlId == selectedId
                    val baseDp = if (controlId == HudControlId.FIRE) 54f else if (controlId.isInteractive) 42f else 36f
                    val boxSizePx = with(density) { (baseDp * pl.scale).dp.toPx() }
                    val wPx = if (controlId in setOf(HudControlId.COMPASS, HudControlId.KILL_FEED, HudControlId.HEALTH, HudControlId.SHIELD, HudControlId.AMMO, HudControlId.TEAM_SCORE)) boxSizePx * 1.9f else boxSizePx
                    val hPx = if (controlId in setOf(HudControlId.COMPASS, HudControlId.HEALTH, HudControlId.SHIELD, HudControlId.AMMO, HudControlId.TEAM_SCORE)) boxSizePx * 0.65f else boxSizePx
                    val pxX = (pl.xNorm * canvasW - wPx * 0.5f).roundToInt()
                    val pxY = (pl.yNorm * canvasH - hPx * 0.5f).roundToInt()
                    val shape = if (controlId == HudControlId.FIRE || controlId == HudControlId.RADAR) CircleShape else RoundedCornerShape(6.dp)
                    val bgColor = when {
                        controlId == HudControlId.FIRE -> tokens.accent
                        isSelected -> ArmaxColors.Amber
                        controlId.isInteractive -> tokens.elevated
                        else -> tokens.surface
                    }

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(pxX, pxY) }
                            .size(
                                width = with(density) { wPx.toDp() },
                                height = with(density) { hPx.toDp() },
                            )
                            .alpha(if (pl.visible) pl.opacity else 0.22f)
                            .clip(shape)
                            .background(bgColor.copy(alpha = 0.88f))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) Color.White else tokens.secondaryAccent.copy(alpha = 0.6f),
                                shape = shape,
                            )
                            .pointerInput(controlId, canvasW, canvasH) {
                                detectDragGestures(
                                    onDragStart = { selectedId = controlId },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        val cur = draft.placementOf(controlId)
                                        draft = draft.updatePlacement(
                                            controlId,
                                            cur.copy(
                                                xNorm = cur.xNorm + dragAmount.x / canvasW,
                                                yNorm = cur.yNorm + dragAmount.y / canvasH,
                                            ),
                                        )
                                    },
                                )
                            }
                            .clickable { selectedId = controlId },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = controlId.label,
                            color = if (isSelected && controlId != HudControlId.FIRE) ArmaxColors.Obsidian else Color.White,
                            fontSize = (8f * pl.scale).coerceIn(7f, 12f).sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }
            }

            // RIGHT INSPECTOR: Presets, Handedness, Selected Control Tuning, Save Slots
            Column(
                modifier = Modifier
                    .width(236.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(6.dp))
                    .background(tokens.surface.copy(alpha = 0.94f))
                    .border(1.dp, tokens.border, RoundedCornerShape(6.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Text("SELECTED: ${selectedId.label}", color = ArmaxColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Black)

                EditorSlider("SIZE SCALE", "${"%.2f".format(selectedPlacement.scale)}x", selectedPlacement.scale, 0.60f..1.60f) {
                    draft = draft.updatePlacement(selectedId, selectedPlacement.copy(scale = it))
                }
                EditorSlider("OPACITY", "${(selectedPlacement.opacity * 100).toInt()}%", selectedPlacement.opacity, 0.20f..1.00f) {
                    draft = draft.updatePlacement(selectedId, selectedPlacement.copy(opacity = it))
                }
                EditorSlider("POS X", "${(selectedPlacement.xNorm * 100).toInt()}%", selectedPlacement.xNorm, 0.05f..0.95f) {
                    draft = draft.updatePlacement(selectedId, selectedPlacement.copy(xNorm = it))
                }
                EditorSlider("POS Y", "${(selectedPlacement.yNorm * 100).toInt()}%", selectedPlacement.yNorm, 0.05f..0.95f) {
                    draft = draft.updatePlacement(selectedId, selectedPlacement.copy(yNorm = it))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("VISIBLE", color = ArmaxColors.TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Switch(
                        checked = selectedPlacement.visible,
                        onCheckedChange = { draft = draft.updatePlacement(selectedId, selectedPlacement.copy(visible = it)) },
                    )
                }

                // Handedness Mirror Toggle
                Text("HANDEDNESS", color = tokens.secondaryAccent, fontSize = 9.sp, fontWeight = FontWeight.Black)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    HudHandedness.entries.forEach { hand ->
                        HudEditorChip(hand.label.uppercase(), draft.handedness == hand) {
                            draft = draft.withHandedness(hand)
                            feedback = "Mirrored to ${hand.label}"
                        }
                    }
                }

                // 4 Built-in Presets
                Text("PRESET LAYOUTS", color = tokens.secondaryAccent, fontSize = 9.sp, fontWeight = FontWeight.Black)
                HudLayoutPreset.entries.forEach { preset ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (draft.preset == preset) tokens.accent.copy(alpha = 0.22f) else tokens.elevated)
                            .border(1.dp, if (draft.preset == preset) tokens.accent else tokens.border, RoundedCornerShape(4.dp))
                            .clickable {
                                draft = HudLayoutConfig.forPreset(preset)
                                customName = preset.label
                                feedback = "Loaded ${preset.label}"
                            }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(preset.label, color = ArmaxColors.TextPrimary, fontSize = 9.sp, fontWeight = FontWeight.Black)
                            Text(preset.subtitle, color = ArmaxColors.TextSecondary, fontSize = 7.sp)
                        }
                    }
                }

                // Save Layout Name
                OutlinedTextField(
                    value = customName,
                    onValueChange = { customName = it.take(20) },
                    label = { Text("Layout Name", fontSize = 9.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                // Saved Layouts
                if (savedLayouts.isNotEmpty()) {
                    Text("SAVED LAYOUTS", color = tokens.secondaryAccent, fontSize = 9.sp, fontWeight = FontWeight.Black)
                    savedLayouts.forEach { saved ->
                        HudEditorChip("LOAD: ${saved.name}", false) {
                            draft = saved
                            customName = saved.name
                            feedback = "Loaded '${saved.name}'"
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorSlider(label: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    val tokens = LocalArmaxUiTokens.current
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = ArmaxColors.TextSecondary, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            Text(valueText, color = tokens.secondaryAccent, fontSize = 8.sp, fontWeight = FontWeight.Black)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = ArmaxColors.Amber, activeTrackColor = tokens.accent),
        )
    }
}

@Composable
private fun HudEditorChip(label: String, active: Boolean, onClick: () -> Unit) {
    val tokens = LocalArmaxUiTokens.current
    Text(
        text = label,
        color = if (active) ArmaxColors.Obsidian else ArmaxColors.TextPrimary,
        fontSize = 8.sp,
        fontWeight = FontWeight.Black,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (active) ArmaxColors.Amber else tokens.elevated)
            .border(1.dp, if (active) ArmaxColors.Amber else tokens.border, RoundedCornerShape(4.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 5.dp),
    )
}
