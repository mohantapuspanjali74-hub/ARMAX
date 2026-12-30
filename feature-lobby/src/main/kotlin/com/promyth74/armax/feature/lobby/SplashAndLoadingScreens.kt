package com.promyth74.armax.feature.lobby

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promyth74.armax.core.common.ArmaxIdentity
import com.promyth74.armax.core.theme.ArmaxColors
import com.promyth74.armax.core.theme.ArmaxGlassCard
import com.promyth74.armax.core.theme.LocalArmaxUiTokens
import com.promyth74.armax.core.theme.TacticalTopoBackground
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val tokens = LocalArmaxUiTokens.current
    val alpha = remember { Animatable(0f) }
    val inf = rememberInfiniteTransition(label = "splash")
    val pulse by inf.animateFloat(0.6f, 1.0f, infiniteRepeatable(tween(750), RepeatMode.Reverse), label = "pulse")

    LaunchedEffect(Unit) {
        alpha.animateTo(1f, animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing))
        delay(650)
        onFinished()
    }

    TacticalTopoBackground {
        Box(modifier = Modifier.fillMaxSize().alpha(alpha.value)) {
            // Subtle military targeting reticle backdrop
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = center
                drawCircle(tokens.accent.copy(alpha = 0.14f * pulse), radius = 155f, center = c, style = Stroke(2f))
                drawCircle(tokens.secondaryAccent.copy(alpha = 0.16f), radius = 210f, center = c, style = Stroke(1f))
                drawLine(tokens.secondaryAccent.copy(alpha = 0.18f), Offset(c.x - 240f, c.y), Offset(c.x - 165f, c.y), 1.5f)
                drawLine(tokens.secondaryAccent.copy(alpha = 0.18f), Offset(c.x + 165f, c.y), Offset(c.x + 240f, c.y), 1.5f)
            }
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(tokens.accent)
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = ArmaxIdentity.DEVELOPER,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 3.sp,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = ArmaxIdentity.APP_NAME,
                    color = ArmaxColors.TextPrimary,
                    fontSize = 58.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 12.sp,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "OFFLINE MARKERLESS AR FPS  •  LAN MULTIPLAYER",
                    color = tokens.secondaryAccent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.4.sp,
                )
            }
        }
    }
}

@Composable
fun LoadingScreen(
    progress: Float,
    statusMessage: String,
    warnings: List<String>,
) {
    val tokens = LocalArmaxUiTokens.current
    val inf = rememberInfiniteTransition(label = "boot")
    val sweep by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart), label = "sweep")
    val tips = listOf(
        "Customize buttons, opacity & left-handed layout in HUD Editor.",
        "ARCore is strictly optional — Universal AR works offline everywhere.",
        "Import safe custom .ttf/.otf fonts in Settings → Appearance.",
    )
    val tip = tips[(progress * tips.size).toInt().coerceIn(0, tips.lastIndex)]

    TacticalTopoBackground {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 48.dp, vertical = 32.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(26.dp),
        ) {
            Box(modifier = Modifier.size(132.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = size.minDimension * 0.45f
                    drawCircle(tokens.secondaryAccent.copy(alpha = 0.25f), r, center, style = Stroke(2f))
                    drawCircle(tokens.accent.copy(alpha = 0.22f), r * 0.65f, center, style = Stroke(1.5f))
                    val rad = (sweep * PI / 180.0).toFloat()
                    drawLine(tokens.accent, center, Offset(center.x + cos(rad) * r, center.y + sin(rad) * r), 3f)
                    drawCircle(tokens.secondaryAccent, 4f, center)
                }
                Text("ARMAX", color = ArmaxColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.6.sp)
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "INITIALIZING TACTICAL SYSTEMS",
                    color = ArmaxColors.Amber,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 3.sp,
                )
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                    color = tokens.accent,
                    trackColor = tokens.elevated,
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(statusMessage, color = ArmaxColors.TextSecondary, fontSize = 11.sp)
                    Text("${(progress * 100).toInt()}%", color = tokens.secondaryAccent, fontSize = 11.sp, fontWeight = FontWeight.Black)
                }
                Text("TIP: $tip", color = tokens.secondaryAccent.copy(alpha = 0.85f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                if (warnings.isNotEmpty()) {
                    ArmaxGlassCard(borderAccent = ArmaxColors.Amber.copy(alpha = 0.55f)) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("COMPATIBILITY NOTES", color = ArmaxColors.Amber, fontSize = 9.sp, fontWeight = FontWeight.Black)
                            warnings.take(2).forEach { note ->
                                Text("• $note", color = ArmaxColors.TextSecondary, fontSize = 9.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
