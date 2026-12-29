package com.promyth74.armax.feature.hud

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.promyth74.armax.core.common.QualityProfile
import com.promyth74.armax.core.game.ReticleStyle
import com.promyth74.armax.core.game.ScopeCatalog
import com.promyth74.armax.core.game.ScopeCustomization
import com.promyth74.armax.core.game.ScopeTier
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Custom Canvas optical scope & reticle renderer for all 11 ARMAX scope tiers.
 * Scales visual fidelity cleanly between OPPO F11 (LOW) and iQOO Z10x (HIGH).
 */
object ScopeOverlayRenderer {

    fun DrawScope.drawScopeOverlay(
        scopeTier: ScopeTier,
        customization: ScopeCustomization,
        adsBlend: Float,
        activeZoom: Float,
        recoilKick: Float,
        qualityProfile: QualityProfile,
    ) {
        val blend = adsBlend.coerceIn(0f, 1f)
        if (blend <= 0.04f || scopeTier == ScopeTier.IRON) return

        val def = ScopeCatalog.forTier(scopeTier)
        val skin = customization.scopeSkin
        val reticleStyle = customization.reticleStyle ?: def.defaultReticle
        val brightness = customization.brightness.coerceIn(0.4f, 1.4f)
        val baseReticleCol = Color(customization.reticleColor.argb)
        val reticleColor = Color(
            red = (baseReticleCol.red * brightness).coerceIn(0f, 1f),
            green = (baseReticleCol.green * brightness).coerceIn(0f, 1f),
            blue = (baseReticleCol.blue * brightness).coerceIn(0f, 1f),
            alpha = (0.95f * blend).coerceIn(0f, 1f),
        )
        val housingColor = Color(skin.housingArgb).copy(alpha = (0.96f * blend).coerceIn(0f, 1f))
        val bezelColor = Color(skin.bezelArgb).copy(alpha = (0.95f * blend).coerceIn(0f, 1f))
        val accentColor = Color(skin.accentArgb).copy(alpha = (0.90f * blend).coerceIn(0f, 1f))
        val c = center
        val minDim = size.minDimension
        val rSize = customization.reticleSize.coerceIn(0.6f, 1.6f)
        val lowEnd = qualityProfile == QualityProfile.LOW

        // Subtle animated scale-in as scope lifts to eye
        val enterScale = 1.18f - 0.18f * blend

        when (scopeTier) {
            ScopeTier.IRON -> Unit
            ScopeTier.RED_DOT -> {
                val frameW = minDim * 0.44f * enterScale
                val frameH = minDim * 0.34f * enterScale
                val topLeft = Offset(c.x - frameW / 2f, c.y - frameH / 2f)
                // Open low-profile reflex frame
                drawRoundRect(
                    color = bezelColor,
                    topLeft = topLeft,
                    size = Size(frameW, frameH),
                    cornerRadius = CornerRadius(18f, 18f),
                    style = Stroke(width = 7f),
                )
                drawRoundRect(
                    color = accentColor.copy(alpha = 0.55f * blend),
                    topLeft = Offset(topLeft.x + 5f, topLeft.y + 5f),
                    size = Size(frameW - 10f, frameH - 10f),
                    cornerRadius = CornerRadius(14f, 14f),
                    style = Stroke(width = 1.8f),
                )
                // Subtle bottom mounting rail
                drawRect(
                    color = housingColor,
                    topLeft = Offset(c.x - frameW * 0.36f, topLeft.y + frameH + 2f),
                    size = Size(frameW * 0.72f, 12f),
                )
            }

            ScopeTier.HOLO -> {
                val frameW = minDim * 0.52f * enterScale
                val frameH = minDim * 0.40f * enterScale
                val topLeft = Offset(c.x - frameW / 2f, c.y - frameH / 2f)
                // Thick armored holographic housing
                drawRoundRect(
                    color = housingColor,
                    topLeft = Offset(topLeft.x - 10f, topLeft.y - 10f),
                    size = Size(frameW + 20f, frameH + 20f),
                    cornerRadius = CornerRadius(14f, 14f),
                    style = Stroke(width = 18f),
                )
                drawRoundRect(
                    color = bezelColor,
                    topLeft = topLeft,
                    size = Size(frameW, frameH),
                    cornerRadius = CornerRadius(8f, 8f),
                    style = Stroke(width = 3f),
                )
                // Corner telemetry brackets
                val tick = 18f
                listOf(
                    Offset(topLeft.x + 8f, topLeft.y + 8f) to Offset(1f, 1f),
                    Offset(topLeft.x + frameW - 8f, topLeft.y + 8f) to Offset(-1f, 1f),
                    Offset(topLeft.x + 8f, topLeft.y + frameH - 8f) to Offset(1f, -1f),
                    Offset(topLeft.x + frameW - 8f, topLeft.y + frameH - 8f) to Offset(-1f, -1f),
                ).forEach { (pt, dir) ->
                    drawLine(accentColor, pt, Offset(pt.x + dir.x * tick, pt.y), 2.5f)
                    drawLine(accentColor, pt, Offset(pt.x, pt.y + dir.y * tick), 2.5f)
                }
            }

            ScopeTier.SCOPE_2X -> {
                val radius = minDim * 0.36f * enterScale
                drawCircle(housingColor.copy(alpha = 0.72f * blend), radius = radius + 12f, center = c, style = Stroke(22f))
                drawCircle(bezelColor, radius = radius, center = c, style = Stroke(5f))
                drawCircle(accentColor.copy(alpha = 0.45f * blend), radius = radius - 5f, center = c, style = Stroke(1.8f))
            }

            ScopeTier.SCOPE_3X,
            ScopeTier.SCOPE_4X,
            ScopeTier.SCOPE_6X,
            ScopeTier.SCOPE_8X,
            ScopeTier.SNIPER,
            -> {
                val radiusFactor = when (scopeTier) {
                    ScopeTier.SCOPE_3X -> 0.41f
                    ScopeTier.SCOPE_4X -> 0.39f
                    ScopeTier.SCOPE_6X -> 0.38f
                    ScopeTier.SCOPE_8X -> 0.37f
                    else -> 0.36f
                }
                val radius = minDim * radiusFactor * enterScale

                // Full-screen matte tube mask (even-odd hole cutout)
                val maskPath = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
                    addOval(androidx.compose.ui.geometry.Rect(c.x - radius, c.y - radius, c.x + radius, c.y + radius))
                }
                drawPath(maskPath, color = housingColor)

                // Optical bezel ring & inner shadow
                drawCircle(bezelColor, radius = radius + 5f, center = c, style = Stroke(10f))
                if (!lowEnd) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f * blend)),
                            center = c,
                            radius = radius,
                        ),
                        radius = radius,
                        center = c,
                    )
                    // Subtle glass glint arc on HIGH/BALANCED
                    drawArc(
                        color = accentColor.copy(alpha = 0.22f * blend),
                        startAngle = 205f,
                        sweepAngle = 48f,
                        useCenter = false,
                        topLeft = Offset(c.x - radius + 12f, c.y - radius + 12f),
                        size = Size((radius - 12f) * 2f, (radius - 12f) * 2f),
                        style = Stroke(width = 3f),
                    )
                }

                // Sniper/High-zoom stadia hairlines extending to tube edge
                val hairCol = Color.Black.copy(alpha = 0.85f * blend)
                drawLine(hairCol, Offset(c.x - radius, c.y), Offset(c.x - 24f * rSize, c.y), 2.2f)
                drawLine(hairCol, Offset(c.x + 24f * rSize, c.y), Offset(c.x + radius, c.y), 2.2f)
                drawLine(hairCol, Offset(c.x, c.y - radius), Offset(c.x, c.y - 24f * rSize), 2.2f)
                drawLine(hairCol, Offset(c.x, c.y + 24f * rSize), Offset(c.x, c.y + radius), 2.2f)

                // Mildot tick marks scaled with zoom
                val tickStep = (radius / 5.5f)
                for (i in 1..4) {
                    val d = tickStep * i
                    val half = if (i % 2 == 0) 8f else 5f
                    drawLine(hairCol, Offset(c.x - d, c.y - half), Offset(c.x - d, c.y + half), 2f)
                    drawLine(hairCol, Offset(c.x + d, c.y - half), Offset(c.x + d, c.y + half), 2f)
                    drawLine(hairCol, Offset(c.x - half, c.y + d), Offset(c.x + half, c.y + d), 2f)
                }

                // Rangefinder arcs for 6x/8x/10x
                if (activeZoom >= 4.0f) {
                    drawCircle(accentColor.copy(alpha = 0.35f * blend), radius = radius * 0.65f, center = c, style = Stroke(1.2f))
                }
            }

            ScopeTier.CYBER_PULSE,
            ScopeTier.THERMAL_MONO,
            -> {
                val radius = minDim * 0.40f * enterScale
                val hexMask = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
                    val sides = if (scopeTier == ScopeTier.CYBER_PULSE) 8 else 6
                    for (i in 0 until sides) {
                        val a = (2.0 * PI * i / sides) - PI / sides
                        val px = c.x + cos(a).toFloat() * radius
                        val py = c.y + sin(a).toFloat() * radius
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }
                drawPath(hexMask, housingColor.copy(alpha = 0.90f * blend))

                // Outer glowing futuristic frame
                val borderPath = Path().apply {
                    val sides = if (scopeTier == ScopeTier.CYBER_PULSE) 8 else 6
                    for (i in 0 until sides) {
                        val a = (2.0 * PI * i / sides) - PI / sides
                        val px = c.x + cos(a).toFloat() * radius
                        val py = c.y + sin(a).toFloat() * radius
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }
                drawPath(borderPath, bezelColor, style = Stroke(6f))
                drawPath(borderPath, accentColor, style = Stroke(2f))

                // Telemetry compass ticks (reduced on LOW)
                val step = if (lowEnd) 30 else 15
                for (deg in 0 until 360 step step) {
                    val rad = deg * PI.toFloat() / 180f
                    val inner = radius * if (deg % 90 == 0) 0.80f else 0.88f
                    val outer = radius * 0.94f
                    drawLine(
                        accentColor.copy(alpha = if (deg % 90 == 0) 0.85f * blend else 0.4f * blend),
                        Offset(c.x + cos(rad) * inner, c.y + sin(rad) * inner),
                        Offset(c.x + cos(rad) * outer, c.y + sin(rad) * outer),
                        if (deg % 90 == 0) 2.5f else 1.2f,
                    )
                }

                // Futuristic horizontal scanlines inside Ion Visor (skipped on LOW)
                if (scopeTier == ScopeTier.THERMAL_MONO && !lowEnd) {
                    var y = c.y - radius * 0.7f
                    while (y < c.y + radius * 0.7f) {
                        drawLine(
                            accentColor.copy(alpha = 0.08f * blend),
                            Offset(c.x - radius * 0.65f, y),
                            Offset(c.x + radius * 0.65f, y),
                            1f,
                        )
                        y += 14f
                    }
                }
            }
        }

        // Draw crisp illuminated reticle centered over the magnified feed
        drawReticle(
            style = reticleStyle,
            color = reticleColor,
            sizeScale = rSize,
            recoilOffset = recoilKick * 12f,
            glowEnabled = !lowEnd,
        )
    }

    private fun DrawScope.drawReticle(
        style: ReticleStyle,
        color: Color,
        sizeScale: Float,
        recoilOffset: Float,
        glowEnabled: Boolean,
    ) {
        val c = center
        val s = sizeScale.coerceIn(0.6f, 1.6f)
        val glowCol = color.copy(alpha = color.alpha * 0.28f)

        when (style) {
            ReticleStyle.DOT -> {
                if (glowEnabled) drawCircle(glowCol, radius = 10f * s, center = c)
                drawCircle(color, radius = 4.2f * s, center = c)
            }

            ReticleStyle.CROSS -> {
                val gap = 7f * s + recoilOffset
                val len = 18f * s
                val stroke = 2.6f * s.coerceAtMost(1.3f)
                drawLine(color, Offset(c.x - gap - len, c.y), Offset(c.x - gap, c.y), stroke)
                drawLine(color, Offset(c.x + gap, c.y), Offset(c.x + gap + len, c.y), stroke)
                drawLine(color, Offset(c.x, c.y - gap - len), Offset(c.x, c.y - gap), stroke)
                drawLine(color, Offset(c.x, c.y + gap), Offset(c.x, c.y + gap + len), stroke)
                drawCircle(color, radius = 2.2f * s, center = c)
            }

            ReticleStyle.CHEVRON -> {
                val w = 13f * s
                val h = 11f * s
                val chevron = Path().apply {
                    moveTo(c.x - w, c.y + h)
                    lineTo(c.x, c.y)
                    lineTo(c.x + w, c.y + h)
                }
                if (glowEnabled) drawPath(chevron, glowCol, style = Stroke(width = 6f))
                drawPath(chevron, color, style = Stroke(width = 2.8f))
                // Bullet drop compensation ticks below apex
                for (i in 1..3) {
                    val y = c.y + h + i * 11f * s
                    val half = (7f - i) * s
                    drawLine(color, Offset(c.x - half, y), Offset(c.x + half, y), 2f)
                }
            }

            ReticleStyle.RING_DOT -> {
                val r = 22f * s + recoilOffset * 0.5f
                if (glowEnabled) drawCircle(glowCol, radius = r, center = c, style = Stroke(6f))
                drawCircle(color, radius = r, center = c, style = Stroke(2.2f))
                drawCircle(color, radius = 3.2f * s, center = c)
                val tick = 7f * s
                drawLine(color, Offset(c.x - r - tick, c.y), Offset(c.x - r + 2f, c.y), 2.2f)
                drawLine(color, Offset(c.x + r - 2f, c.y), Offset(c.x + r + tick, c.y), 2.2f)
                drawLine(color, Offset(c.x, c.y - r - tick), Offset(c.x, c.y - r + 2f), 2.2f)
                drawLine(color, Offset(c.x, c.y + r - 2f), Offset(c.x, c.y + r + tick), 2.2f)
            }

            ReticleStyle.MIL_DOT -> {
                val len = 38f * s
                drawLine(color, Offset(c.x - len, c.y), Offset(c.x + len, c.y), 1.8f)
                drawLine(color, Offset(c.x, c.y - len), Offset(c.x, c.y + len), 1.8f)
                for (i in 1..3) {
                    val d = 11f * i * s
                    drawCircle(color, radius = 2.4f * s, center = Offset(c.x - d, c.y))
                    drawCircle(color, radius = 2.4f * s, center = Offset(c.x + d, c.y))
                    drawCircle(color, radius = 2.4f * s, center = Offset(c.x, c.y + d))
                }
                if (glowEnabled) drawCircle(glowCol, radius = 6f * s, center = c)
                drawCircle(color, radius = 3.0f * s, center = c)
            }

            ReticleStyle.CYBER_HEX -> {
                val r = 20f * s + recoilOffset * 0.4f
                val hex = Path().apply {
                    for (i in 0 until 6) {
                        val a = (2.0 * PI * i / 6.0) - PI / 2.0
                        val px = c.x + cos(a).toFloat() * r
                        val py = c.y + sin(a).toFloat() * r
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }
                if (glowEnabled) drawPath(hex, glowCol, style = Stroke(5.5f))
                drawPath(hex, color, style = Stroke(2.2f))
                drawCircle(color, radius = 3.0f * s, center = c)
                drawLine(color, Offset(c.x - r - 12f, c.y), Offset(c.x - r + 4f, c.y), 2f)
                drawLine(color, Offset(c.x + r - 4f, c.y), Offset(c.x + r + 12f, c.y), 2f)
            }
        }
    }
}
