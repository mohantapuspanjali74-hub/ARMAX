package com.promyth74.armax.core.theme

import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promyth74.armax.core.common.ArmaxAccentColor
import com.promyth74.armax.core.common.ArmaxFontPreset
import com.promyth74.armax.core.common.ArmaxMenuTheme
import java.io.File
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

data class ArmaxUiTokens(
    val menuTheme: ArmaxMenuTheme = ArmaxMenuTheme.OBSIDIAN_TACTICAL,
    val accentPreset: ArmaxAccentColor = ArmaxAccentColor.CRIMSON,
    val fontPreset: ArmaxFontPreset = ArmaxFontPreset.TACTICAL_SANS,
    val background: Color = Color(ArmaxMenuTheme.OBSIDIAN_TACTICAL.bgHex),
    val surface: Color = Color(ArmaxMenuTheme.OBSIDIAN_TACTICAL.surfaceHex),
    val elevated: Color = Color(ArmaxMenuTheme.OBSIDIAN_TACTICAL.elevatedHex),
    val border: Color = Color(ArmaxMenuTheme.OBSIDIAN_TACTICAL.borderHex),
    val accent: Color = Color(ArmaxAccentColor.CRIMSON.hex),
    val secondaryAccent: Color = Color(ArmaxMenuTheme.OBSIDIAN_TACTICAL.secondaryAccentHex),
    val glassAlpha: Float = ArmaxMenuTheme.OBSIDIAN_TACTICAL.glassAlpha,
    val fontFamily: FontFamily = FontFamily.SansSerif,
    val fontScale: Float = 1.0f,
    val uiScale: Float = 1.0f,
)

val LocalArmaxUiTokens = staticCompositionLocalOf { ArmaxUiTokens() }

fun resolveArmaxFontFamily(preset: ArmaxFontPreset, customFontPath: String = ""): FontFamily {
    if (preset == ArmaxFontPreset.CUSTOM_IMPORTED && customFontPath.isNotBlank()) {
        val file = File(customFontPath)
        if (file.isFile && file.canRead() && file.extension.lowercase() in setOf("ttf", "otf")) {
            val loaded = runCatching { FontFamily(Typeface.createFromFile(file)) }.getOrNull()
            if (loaded != null) return loaded
        }
    }
    return when (preset) {
        ArmaxFontPreset.TACTICAL_SANS -> FontFamily.SansSerif
        ArmaxFontPreset.CYBER_MONO -> FontFamily.Monospace
        ArmaxFontPreset.COMMAND_SERIF -> FontFamily.Serif
        ArmaxFontPreset.COMPACT_CLEAN -> FontFamily.Default
        ArmaxFontPreset.CUSTOM_IMPORTED -> FontFamily.SansSerif
    }
}

private fun buildArmaxTypography(fontFamily: FontFamily, scale: Float): Typography {
    val s = scale.coerceIn(0.85f, 1.25f)
    return Typography(
        displayLarge = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Black, fontSize = (36f * s).sp, letterSpacing = 4.sp),
        headlineMedium = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Black, fontSize = (20f * s).sp, letterSpacing = 1.6.sp),
        titleMedium = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = (14f * s).sp, letterSpacing = 1.sp),
        bodyMedium = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Normal, fontSize = (12f * s).sp),
        bodySmall = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Normal, fontSize = (10f * s).sp),
        labelMedium = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = (10f * s).sp, letterSpacing = 0.8.sp),
        labelSmall = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Black, fontSize = (9f * s).sp, letterSpacing = 0.6.sp),
    )
}

@Composable
fun ArmaxTheme(
    menuTheme: ArmaxMenuTheme = ArmaxMenuTheme.OBSIDIAN_TACTICAL,
    accentColor: ArmaxAccentColor = ArmaxAccentColor.CRIMSON,
    fontPreset: ArmaxFontPreset = ArmaxFontPreset.TACTICAL_SANS,
    customFontPath: String = "",
    fontScale: Float = 1.0f,
    uiScale: Float = 1.0f,
    content: @Composable () -> Unit,
) {
    val fontFamily = resolveArmaxFontFamily(fontPreset, customFontPath)
    val tokens = ArmaxUiTokens(
        menuTheme = menuTheme,
        accentPreset = accentColor,
        fontPreset = fontPreset,
        background = Color(menuTheme.bgHex),
        surface = Color(menuTheme.surfaceHex),
        elevated = Color(menuTheme.elevatedHex),
        border = Color(menuTheme.borderHex),
        accent = Color(accentColor.hex),
        secondaryAccent = Color(menuTheme.secondaryAccentHex),
        glassAlpha = menuTheme.glassAlpha,
        fontFamily = fontFamily,
        fontScale = fontScale.coerceIn(0.85f, 1.25f),
        uiScale = uiScale.coerceIn(0.85f, 1.15f),
    )

    val scheme = darkColorScheme(
        primary = tokens.accent,
        onPrimary = ArmaxColors.TextPrimary,
        secondary = ArmaxColors.Amber,
        onSecondary = tokens.background,
        tertiary = tokens.secondaryAccent,
        background = tokens.background,
        onBackground = ArmaxColors.TextPrimary,
        surface = tokens.surface,
        onSurface = ArmaxColors.TextPrimary,
        surfaceVariant = tokens.elevated,
        onSurfaceVariant = ArmaxColors.TextSecondary,
        outline = tokens.border,
    )

    val currentDensity = LocalDensity.current
    val scaledDensity = Density(
        density = currentDensity.density * tokens.uiScale,
        fontScale = currentDensity.fontScale * tokens.fontScale,
    )

    CompositionLocalProvider(
        LocalArmaxUiTokens provides tokens,
        LocalDensity provides scaledDensity,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = buildArmaxTypography(fontFamily, 1.0f), // fontScale already applied via Density
            content = content,
        )
    }
}

/**
 * Original procedural topographic contour backdrop synced to active [ArmaxMenuTheme] & [ArmaxAccentColor].
 */
@Composable
fun TacticalTopoBackground(
    modifier: Modifier = Modifier,
    accentGlow: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val tokens = LocalArmaxUiTokens.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.background),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (accentGlow) {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            tokens.accent.copy(alpha = 0.16f),
                            Color.Transparent,
                            tokens.secondaryAccent.copy(alpha = 0.08f),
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
                    color = if (i % 4 == 0) tokens.secondaryAccent.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.032f),
                    style = Stroke(width = if (i % 3 == 0) 1.5f else 1.0f),
                )
            }
        }
        content()
    }
}

/**
 * Selective glassmorphic military container honoring active theme, accent & corner ticks.
 */
@Composable
fun ArmaxGlassCard(
    modifier: Modifier = Modifier,
    borderAccent: Color? = null,
    cornerRadius: Dp = 6.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val tokens = LocalArmaxUiTokens.current
    val strokeColor = borderAccent ?: tokens.border
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        tokens.elevated.copy(alpha = tokens.glassAlpha),
                        tokens.surface.copy(alpha = (tokens.glassAlpha + 0.08f).coerceAtMost(0.95f)),
                    ),
                ),
            )
            .border(1.dp, strokeColor.copy(alpha = 0.65f), shape),
        content = content,
    )
}

@Composable
fun ArmaxSectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalArmaxUiTokens.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(tokens.accent)
                .padding(vertical = 8.dp),
        )
        Text(title, color = ArmaxColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 1.6.sp)
        subtitle?.let {
            Text(it, color = tokens.secondaryAccent, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
        }
    }
}
