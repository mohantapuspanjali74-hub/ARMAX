package com.promyth74.armax.feature.lobby

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promyth74.armax.core.common.ArmaxIdentity
import com.promyth74.armax.core.theme.ArmaxColors
import com.promyth74.armax.core.theme.TacticalTopoBackground
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        alpha.animateTo(1f, animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing))
        delay(650)
        onFinished()
    }

    TacticalTopoBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .alpha(alpha.value),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(ArmaxColors.Crimson)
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
                fontSize = 56.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 12.sp,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "OFFLINE MARKERLESS AR FPS  •  LAN MULTIPLAYER",
                color = ArmaxColors.Cyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.4.sp,
            )
        }
    }
}

@Composable
fun LoadingScreen(
    progress: Float,
    statusMessage: String,
    warnings: List<String>,
) {
    TacticalTopoBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 56.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "INITIALIZING SYSTEMS",
                color = ArmaxColors.Amber,
                fontSize = 14.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 3.sp,
            )
            Spacer(modifier = Modifier.height(18.dp))
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .width(440.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = ArmaxColors.Crimson,
                trackColor = ArmaxColors.SurfaceElevated,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.width(440.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(statusMessage, color = ArmaxColors.TextSecondary, fontSize = 11.sp)
                Text("${(progress * 100).toInt()}%", color = ArmaxColors.Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            if (warnings.isNotEmpty()) {
                Spacer(modifier = Modifier.height(18.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .clip(RoundedCornerShape(4.dp))
                        .background(ArmaxColors.Carbon.copy(alpha = 0.9f))
                        .border(1.dp, ArmaxColors.Amber.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text("COMPATIBILITY NOTES", color = ArmaxColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    warnings.take(3).forEach { note ->
                        Text("• $note", color = ArmaxColors.TextSecondary, fontSize = 10.sp)
                    }
                }
            }
        }
    }
}
