package com.promyth74.armax.feature.hud

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promyth74.armax.core.game.ScopeTier
import com.promyth74.armax.core.theme.ArmaxColors

@Composable
fun TacticalHudPreviewScreen(
    weaponName: String,
    maxAmmo: Int,
    scopeTier: ScopeTier,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var ammo by remember(maxAmmo) { mutableIntStateOf(maxAmmo) }
    var adsActive by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0C0F)),
    ) {
        // Center Reticle (placeholder before live CameraX + GLES 3.0 feed in Phase 1)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = center
            val gap = if (adsActive) 8f else 18f
            val len = if (adsActive) 22f else 16f
            val col = if (adsActive) ArmaxColors.Amber else ArmaxColors.Cyan
            drawLine(col, Offset(c.x - gap - len, c.y), Offset(c.x - gap, c.y), strokeWidth = 3f)
            drawLine(col, Offset(c.x + gap, c.y), Offset(c.x + gap + len, c.y), strokeWidth = 3f)
            drawLine(col, Offset(c.x, c.y - gap - len), Offset(c.x, c.y - gap), strokeWidth = 3f)
            drawLine(col, Offset(c.x, c.y + gap), Offset(c.x, c.y + gap + len), strokeWidth = 3f)
            drawCircle(ArmaxColors.Crimson, radius = 3f, center = c)
            if (adsActive && scopeTier != ScopeTier.IRON) {
                drawCircle(col.copy(alpha = 0.45f), radius = size.minDimension * 0.32f, center = c, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f))
            }
        }

        // Top HUD bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("HUD PREVIEW — PHASE 0", color = ArmaxColors.Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Text("CameraX + GLES 3.0 bind scheduled for Phase 1", color = ArmaxColors.TextSecondary, fontSize = 10.sp)
            }
            Text(
                text = "EXIT",
                color = ArmaxColors.TextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(ArmaxColors.Carbon)
                    .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                    .clickable { onExit() }
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }

        // Bottom left: Vitals
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(20.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(ArmaxColors.Carbon.copy(alpha = 0.85f))
                .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                .padding(12.dp),
        ) {
            Text("HP 100  •  ARMOR 50", color = ArmaxColors.Cyan, fontSize = 11.sp, fontWeight = FontWeight.Black)
            Text("$weaponName  •  ${scopeTier.label}", color = ArmaxColors.TextSecondary, fontSize = 10.sp)
        }

        // Bottom right: Fire, ADS & Reload controls
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "RELOAD",
                color = ArmaxColors.TextPrimary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(ArmaxColors.SurfaceElevated)
                    .clickable { ammo = maxAmmo }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            )
            Text(
                text = if (adsActive) "ADS ON" else "ADS",
                color = if (adsActive) ArmaxColors.Obsidian else ArmaxColors.TextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (adsActive) ArmaxColors.Amber else ArmaxColors.Carbon)
                    .border(1.dp, ArmaxColors.Amber, RoundedCornerShape(4.dp))
                    .clickable { adsActive = !adsActive }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(ArmaxColors.Crimson.copy(alpha = 0.88f))
                    .border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                    .clickable { if (ammo > 0) ammo -= 1 },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("FIRE", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
                    Text("$ammo/$maxAmmo", color = Color.White.copy(alpha = 0.9f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
