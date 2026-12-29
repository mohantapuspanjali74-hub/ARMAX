package com.promyth74.armax.core.tracking

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Build
import com.promyth74.armax.core.common.DeviceProfile
import com.promyth74.armax.core.common.TrackingSource

data class PoseState(
    val yawDeg: Float = 0f,
    val pitchDeg: Float = 0f,
    val rollDeg: Float = 0f,
    val source: TrackingSource = TrackingSource.TOUCH_ONLY,
    val confidence: Float = 1.0f,
)

/**
 * Tracking seam supporting 3DoF Rotation Vector, Accel+Mag fallback (for OPPO F11 variants
 * without hardware gyro), Touch Aim fallback, and strictly optional ARCore 6DoF.
 */
interface TrackingProvider {
    val activeSource: TrackingSource
    fun start()
    fun stop()
    fun currentPose(): PoseState
}

object DeviceCapabilityProbe {
    fun inspect(context: Context): DeviceProfile {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val hasGyro = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null
        val hasRotationVector = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) != null
        val refreshRate = runCatching {
            @Suppress("DEPRECATION")
            context.display?.refreshRate?.toInt() ?: 60
        }.getOrDefault(60)

        // ARCore availability check is wired dynamically in Phase 3 without requiring Play Services.
        val arCoreAvailable = false

        return DeviceProfile(
            modelName = "${Build.MANUFACTURER} ${Build.MODEL}",
            sdkInt = Build.VERSION.SDK_INT,
            hasGyroscope = hasGyro,
            hasRotationVector = hasRotationVector,
            arCoreAvailable = arCoreAvailable,
            refreshRateHz = refreshRate,
        )
    }
}
