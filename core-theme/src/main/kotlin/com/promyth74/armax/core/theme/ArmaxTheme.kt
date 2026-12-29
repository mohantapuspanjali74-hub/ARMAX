package com.promyth74.armax.core.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.sin

object ArmaxColors {
    val Obsidian = Color(0xFF0D0E11)
    val Carbon = Color(0xFF15181E)
    val SurfaceElevated = Color(0xFF1E222A)
    val SurfaceBorder = Color(0xFF2D3340)

    val Crimson = Color(0xFFFF3B47)
    val CrimsonDark = Color(0xFF8C1922)
    val Amber = Color(0xFFF5B942)
    val Cyan = Color(0xFF2CE6D6)

    val TextPrimary = Color(0xFFF4F6FA)
    val TextSecondary = Color(0xFF9AA3B5)
    val TextMuted = Color(0xFF667085)
}

private val ArmaxDarkColorScheme = darkColorScheme(
    primary = ArmaxColors.Crimson,
    onPrimary = ArmaxColors.TextPrimary,
    secondary = ArmaxColors.Amber,
    onSecondary = ArmaxColors.Obsidian,
    tertiary = ArmaxColors.Cyan,
    background = ArmaxColors.Obsidian,
    onBackground = ArmaxColors.TextPrimary,
    surface = ArmaxColors.Carbon,
    onSurface = ArmaxColors.TextPrimary,
    surfaceVariant = ArmaxColors.SurfaceElevated,
    onSurfaceVariant = ArmaxColors.TextSecondary,
    outline = ArmaxColors.SurfaceBorder,
)

@Composable
fun ArmaxTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ArmaxDarkColorScheme,
        content = content,
    )
}

/**
 * Original procedural topographic contour backdrop drawn with Compose Canvas.
 * Replaces third-party background bitmaps with zero APK bloat and crisp rendering at any DPI.
 */
@Composable
fun TacticalTopoBackground(
    modifier: Modifier = Modifier,
    accentGlow: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ArmaxColors.Obsidian),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (accentGlow) {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            ArmaxColors.Crimson.copy(alpha = 0.14f),
                            Color.Transparent,
                            ArmaxColors.Cyan.copy(alpha = 0.05f),
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height),
                    ),
                )
            }
            val lines = 14
            val stepY = size.height / (lines + 1)
            for (i in 1..lines) {
                val path = Path()
                val baseY = i * stepY
                val phase = i * 0.65f
                val segments = 32
                for (s in 0..segments) {
                    val x = (s.toFloat() / segments) * size.width
                    val wave = sin((s.toFloat() / segments) * 2.4f * PI.toFloat() + phase) * 18f +
                        sin((s.toFloat() / segments) * 5.0f * PI.toFloat() - phase * 0.5f) * 6f
                    val y = baseY + wave
                    if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = Color.White.copy(alpha = if (i % 3 == 0) 0.06f else 0.03f),
                    style = Stroke(width = if (i % 3 == 0) 1.5f else 1.0f),
                )
            }
        }
        content()
    }
}
