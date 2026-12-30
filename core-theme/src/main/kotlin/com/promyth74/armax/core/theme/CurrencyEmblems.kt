package com.promyth74.armax.core.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promyth74.armax.core.common.CurrencyType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Original ARMAX vector emblems for AR Coins, Diamonds, Blaster Tokens, and Passes.
 * Drawn via Compose Canvas so zero copyrighted icons or external bitmaps are needed.
 */
@Composable
fun CurrencyEmblem(
    type: CurrencyType,
    size: Dp = 18.dp,
    modifier: Modifier = Modifier,
) {
    when (type) {
        CurrencyType.AR_COINS -> ArCoinEmblem(size, modifier)
        CurrencyType.DIAMONDS -> DiamondEmblem(size, modifier)
        CurrencyType.BLASTER_TOKENS -> BlasterTokenEmblem(size, modifier)
    }
}

@Composable
fun ArCoinEmblem(size: Dp = 18.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val r = this.size.minDimension / 2f
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val hex = Path().apply {
            for (i in 0 until 6) {
                val angle = (PI / 3.0 * i - PI / 6.0).toFloat()
                val x = cx + cos(angle) * r * 0.92f
                val y = cy + sin(angle) * r * 0.92f
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(hex, Color(0xFFF5B942))
        drawPath(hex, Color(0xFFFFE59A), style = Stroke(r * 0.14f))
        // Inner tactical chevron
        val chev = Path().apply {
            moveTo(cx - r * 0.34f, cy + r * 0.18f)
            lineTo(cx, cy - r * 0.28f)
            lineTo(cx + r * 0.34f, cy + r * 0.18f)
        }
        drawPath(chev, Color(0xFF1A1405), style = Stroke(r * 0.22f))
    }
}

@Composable
fun DiamondEmblem(size: Dp = 18.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val outer = Path().apply {
            moveTo(w * 0.50f, h * 0.06f)
            lineTo(w * 0.90f, h * 0.38f)
            lineTo(w * 0.50f, h * 0.94f)
            lineTo(w * 0.10f, h * 0.38f)
            close()
        }
        drawPath(outer, Color(0xFF2CE6D6))
        val topFacet = Path().apply {
            moveTo(w * 0.50f, h * 0.06f)
            lineTo(w * 0.72f, h * 0.38f)
            lineTo(w * 0.28f, h * 0.38f)
            close()
        }
        drawPath(topFacet, Color(0xFFB5FFFA))
        val rightShadow = Path().apply {
            moveTo(w * 0.72f, h * 0.38f)
            lineTo(w * 0.90f, h * 0.38f)
            lineTo(w * 0.50f, h * 0.94f)
            close()
        }
        drawPath(rightShadow, Color(0xFF0E9390))
        drawPath(outer, Color(0xFFFFFFFF).copy(alpha = 0.75f), style = Stroke(w * 0.05f))
    }
}

@Composable
fun BlasterTokenEmblem(size: Dp = 18.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val r = this.size.minDimension / 2f
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        drawCircle(Color(0xFF2A1412), radius = r * 0.92f, center = Offset(cx, cy))
        drawCircle(Color(0xFFFF5A36), radius = r * 0.78f, center = Offset(cx, cy), style = Stroke(r * 0.18f))
        // Crosshair notches
        drawLine(Color(0xFFFFB28A), Offset(cx - r * 0.88f, cy), Offset(cx - r * 0.35f, cy), r * 0.16f)
        drawLine(Color(0xFFFFB28A), Offset(cx + r * 0.35f, cy), Offset(cx + r * 0.88f, cy), r * 0.16f)
        drawLine(Color(0xFFFFB28A), Offset(cx, cy - r * 0.88f), Offset(cx, cy - r * 0.35f), r * 0.16f)
        drawLine(Color(0xFFFFB28A), Offset(cx, cy + r * 0.35f), Offset(cx, cy + r * 0.88f), r * 0.16f)
        drawCircle(Color(0xFFFFD166), radius = r * 0.24f, center = Offset(cx, cy))
    }
}

@Composable
fun PassShieldEmblem(
    accentColor: Color,
    isArmaxPass: Boolean,
    size: Dp = 28.dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val shield = Path().apply {
            moveTo(w * 0.50f, h * 0.05f)
            lineTo(w * 0.90f, h * 0.22f)
            lineTo(w * 0.82f, h * 0.70f)
            lineTo(w * 0.50f, h * 0.95f)
            lineTo(w * 0.18f, h * 0.70f)
            lineTo(w * 0.10f, h * 0.22f)
            close()
        }
        drawPath(shield, accentColor.copy(alpha = 0.26f))
        drawPath(shield, accentColor, style = Stroke(w * 0.08f))
        if (isArmaxPass) {
            drawRect(accentColor, topLeft = Offset(w * 0.36f, h * 0.36f), size = Size(w * 0.28f, h * 0.28f))
        } else {
            val star = Path().apply {
                moveTo(w * 0.50f, h * 0.28f)
                lineTo(w * 0.66f, h * 0.64f)
                lineTo(w * 0.34f, h * 0.64f)
                close()
            }
            drawPath(star, accentColor)
        }
    }
}
