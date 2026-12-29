package com.promyth74.armax.core.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 2.5D layered parallax container driven by normalized aim/tilt coordinates (-1..1).
 * Uses GPU-only translation via [graphicsLayer] so OPPO F11 stays allocation-free.
 */
@Composable
fun TacticalParallaxLayer(
    normX: Float,
    normY: Float,
    depthPx: Float,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.graphicsLayer {
            translationX = -normX.coerceIn(-1f, 1f) * depthPx
            translationY = -normY.coerceIn(-1f, 1f) * depthPx
        },
        content = content,
    )
}

/**
 * 2.5D holographic panel with subtle glass tint, scanline overlay, and tactical corner ticks.
 * Automatically simplifies to a flat bordered container when [lowEndMode] is true.
 */
@Composable
fun HolographicPanel(
    modifier: Modifier = Modifier,
    accentColor: Color = ArmaxColors.Cyan,
    cornerRadius: Dp = 4.dp,
    lowEndMode: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                if (lowEndMode) {
                    ArmaxColors.Carbon.copy(alpha = 0.88f)
                } else {
                    ArmaxColors.Carbon.copy(alpha = 0.78f)
                },
            )
            .border(1.dp, accentColor.copy(alpha = if (lowEndMode) 0.45f else 0.55f), shape),
    ) {
        if (!lowEndMode) {
            Canvas(modifier = Modifier.matchParentSize()) {
                // Diagonal subtle holo sheen
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.10f),
                            Color.Transparent,
                            accentColor.copy(alpha = 0.04f),
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height),
                    ),
                )
                // Lightweight horizontal scanlines
                val step = 12f
                var y = 4f
                while (y < size.height) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.025f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1f,
                    )
                    y += step
                }
                // Corner bracket ticks
                val tick = 10f
                drawLine(accentColor, Offset(0f, 0f), Offset(tick, 0f), 2.5f)
                drawLine(accentColor, Offset(0f, 0f), Offset(0f, tick), 2.5f)
                drawLine(accentColor, Offset(size.width, 0f), Offset(size.width - tick, 0f), 2.5f)
                drawLine(accentColor, Offset(size.width, 0f), Offset(size.width, tick), 2.5f)
                drawLine(accentColor, Offset(0f, size.height), Offset(tick, size.height), 2.5f)
                drawLine(accentColor, Offset(0f, size.height), Offset(0f, size.height - tick), 2.5f)
                drawLine(accentColor, Offset(size.width, size.height), Offset(size.width - tick, size.height), 2.5f)
                drawLine(accentColor, Offset(size.width, size.height), Offset(size.width, size.height - tick), 2.5f)
            }
        }
        content()
    }
}

/**
 * 2.5D perspective horizon grid backdrop for turntable previews and no-camera fallback arenas.
 */
@Composable
fun DepthGridFloor(
    modifier: Modifier = Modifier,
    lineColor: Color = ArmaxColors.Cyan.copy(alpha = 0.14f),
    horizonRatio: Float = 0.52f,
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val horizonY = h * horizonRatio.coerceIn(0.25f, 0.8f)

        // Subtle atmospheric horizon glow
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, lineColor.copy(alpha = 0.10f), Color.Transparent),
                startY = horizonY - 40f,
                endY = h,
            ),
        )

        // Converging perspective rays
        val rays = 12
        for (i in 0..rays) {
            val bottomX = (i.toFloat() / rays) * w * 1.4f - w * 0.2f
            drawLine(
                color = lineColor,
                start = Offset(w * 0.5f, horizonY),
                end = Offset(bottomX, h),
                strokeWidth = 1.2f,
            )
        }
        // Exponential horizontal depth rungs
        val rungs = 7
        for (r in 1..rungs) {
            val t = (r.toFloat() / rungs)
            val y = horizonY + (h - horizonY) * (t * t)
            drawLine(
                color = lineColor.copy(alpha = (0.08f + t * 0.14f)),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1f,
            )
        }
    }
}
