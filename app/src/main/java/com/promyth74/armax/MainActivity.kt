package com.promyth74.armax

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.promyth74.armax.core.common.ArmaxIdentity
import com.promyth74.armax.core.common.DeviceProfile
import com.promyth74.armax.core.common.GameMode
import com.promyth74.armax.core.data.ArmaxSettings
import com.promyth74.armax.core.game.BlasterBuild
import com.promyth74.armax.core.game.WeaponCatalog
import com.promyth74.armax.core.theme.ArmaxColors
import com.promyth74.armax.core.theme.ArmaxTheme
import com.promyth74.armax.core.theme.TacticalTopoBackground
import com.promyth74.armax.core.tracking.DeviceCapabilityProbe
import com.promyth74.armax.feature.blaster.BlasterBuilderScreen
import com.promyth74.armax.feature.hud.TacticalHudPreviewScreen
import com.promyth74.armax.feature.lobby.LobbyScreen
import com.promyth74.armax.feature.settings.SettingsScreen

private enum class ArmaxDestination(val label: String) {
    PLAY("PLAY"),
    BLASTER("BLASTER"),
    SETTINGS("SETTINGS"),
    HUD_PREVIEW("HUD"),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableImmersiveLandscape()
        val deviceProfile = DeviceCapabilityProbe.inspect(this)

        setContent {
            ArmaxTheme {
                ArmaxAppRoot(deviceProfile = deviceProfile)
            }
        }
    }

    private fun enableImmersiveLandscape() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}

@Composable
private fun ArmaxAppRoot(deviceProfile: DeviceProfile) {
    var destination by remember { mutableStateOf(ArmaxDestination.PLAY) }
    var selectedMode by remember { mutableStateOf(GameMode.SOLO_OPS) }
    var activeBuild by remember { mutableStateOf(BlasterBuild(frameId = WeaponCatalog.weapons.first().id)) }
    var settings by remember {
        mutableStateOf(ArmaxSettings(qualityProfile = deviceProfile.recommendedQuality()))
    }

    val (effectiveStats, activeScope) = WeaponCatalog.computeEffectiveStats(activeBuild)
    val weaponName = WeaponCatalog.weaponById(activeBuild.frameId).name

    if (destination == ArmaxDestination.HUD_PREVIEW) {
        TacticalHudPreviewScreen(
            weaponName = weaponName,
            maxAmmo = effectiveStats.magCapacity,
            scopeTier = activeScope,
            onExit = { destination = ArmaxDestination.PLAY },
        )
        return
    }

    TacticalTopoBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Tactical Navigation Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ArmaxColors.Carbon.copy(alpha = 0.92f))
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    Text(
                        text = ArmaxIdentity.APP_NAME,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(ArmaxColors.Crimson)
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                    listOf(
                        ArmaxDestination.PLAY,
                        ArmaxDestination.BLASTER,
                        ArmaxDestination.SETTINGS,
                    ).forEach { nav ->
                        val active = nav == destination
                        Text(
                            text = nav.label,
                            color = if (active) ArmaxColors.Amber else ArmaxColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (active) ArmaxColors.SurfaceElevated else Color.Transparent)
                                .border(
                                    width = 1.dp,
                                    color = if (active) ArmaxColors.Amber.copy(alpha = 0.45f) else Color.Transparent,
                                    shape = RoundedCornerShape(3.dp),
                                )
                                .clickable { destination = nav }
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }
                Text(
                    text = "${ArmaxIdentity.DEVELOPER}  •  ${settings.callsign}",
                    color = ArmaxColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                )
            }

            when (destination) {
                ArmaxDestination.PLAY -> LobbyScreen(
                    selectedMode = selectedMode,
                    onSelectMode = { selectedMode = it },
                    activeWeaponName = weaponName,
                    deviceProfile = deviceProfile,
                    onOpenBlaster = { destination = ArmaxDestination.BLASTER },
                    onDeployPreview = { destination = ArmaxDestination.HUD_PREVIEW },
                )
                ArmaxDestination.BLASTER -> BlasterBuilderScreen(
                    build = activeBuild,
                    onUpdateBuild = { activeBuild = it },
                )
                ArmaxDestination.SETTINGS -> SettingsScreen(
                    settings = settings,
                    onUpdateSettings = { settings = it },
                )
                ArmaxDestination.HUD_PREVIEW -> Unit
            }
        }
    }
}
