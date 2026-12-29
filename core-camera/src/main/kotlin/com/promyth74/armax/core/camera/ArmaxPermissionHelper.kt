package com.promyth74.armax.core.camera

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

enum class PermissionState {
    GRANTED,
    DENIED,
    NOT_REQUESTED,
}

data class ArmaxPermissionSnapshot(
    val camera: PermissionState = PermissionState.NOT_REQUESTED,
    val nearbyLan: PermissionState = PermissionState.NOT_REQUESTED,
)

/**
 * On-demand permission policy for ARMAX:
 * - NEVER requests unnecessary permissions at startup.
 * - Camera is requested ONLY when entering AR viewfinder or QR scanning.
 * - Nearby Wi-Fi / Location is requested ONLY when entering offline LAN / Wi-Fi Direct.
 * - Storage uses modern SAF document picker (zero legacy storage permissions).
 */
object ArmaxPermissionHelper {
    fun cameraPermissions(): Array<String> = arrayOf(Manifest.permission.CAMERA)

    fun lanDiscoveryPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

    fun hasCameraPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    fun hasLanPermissions(context: Context): Boolean =
        lanDiscoveryPermissions().all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }

    fun snapshot(context: Context): ArmaxPermissionSnapshot = ArmaxPermissionSnapshot(
        camera = if (hasCameraPermission(context)) PermissionState.GRANTED else PermissionState.NOT_REQUESTED,
        nearbyLan = if (hasLanPermissions(context)) PermissionState.GRANTED else PermissionState.NOT_REQUESTED,
    )
}
