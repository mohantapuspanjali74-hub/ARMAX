package com.promyth74.armax.core.tracking

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.PowerManager
import com.promyth74.armax.core.common.ArmaxLogger
import com.promyth74.armax.core.common.CameraCapabilitySnapshot
import com.promyth74.armax.core.common.DeviceProfile
import com.promyth74.armax.core.common.GpuSnapshot
import com.promyth74.armax.core.common.MemorySnapshot
import com.promyth74.armax.core.common.ThermalStateLevel
import com.promyth74.armax.core.common.TrackingSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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

/**
 * Runtime hardware probe & thermal/memory monitor tailored for Android 11 (OPPO F11)
 * through Android 15 (iQOO Z10x). Never crashes when sensors, cameras, or ARCore are absent.
 */
class HardwareCapabilityMonitor(private val context: Context) {
    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager

    private val _profile = MutableStateFlow(inspectSnapshot())
    val profile: StateFlow<DeviceProfile> = _profile.asStateFlow()

    private var thermalListener: PowerManager.OnThermalStatusChangedListener? = null

    fun startMonitoring() {
        refresh()
        if (thermalListener != null) return
        val pm = powerManager ?: return
        val listener = PowerManager.OnThermalStatusChangedListener { status ->
            val mapped = mapThermalStatus(status)
            ArmaxLogger.i("THERMAL", "Thermal status changed: ${mapped.label}")
            _profile.value = _profile.value.copy(
                thermalState = mapped,
                memory = readMemory(),
            )
        }
        runCatching {
            pm.addThermalStatusListener(context.mainExecutor, listener)
            thermalListener = listener
        }.onFailure { err ->
            ArmaxLogger.w("THERMAL", "Thermal listener unavailable: ${err.message}")
        }
    }

    fun stopMonitoring() {
        val listener = thermalListener ?: return
        runCatching { powerManager?.removeThermalStatusListener(listener) }
        thermalListener = null
    }

    fun refresh(): DeviceProfile {
        val fresh = inspectSnapshot()
        _profile.value = fresh
        return fresh
    }

    private fun inspectSnapshot(): DeviceProfile {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val hasGyro = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null
        val hasRotationVector = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) != null
        val hasAccel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
        val hasMag = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) != null

        val refreshRate = runCatching {
            @Suppress("DEPRECATION")
            context.display?.refreshRate?.toInt() ?: 60
        }.getOrDefault(60)

        val arCoreAvailable = checkArCorePackageOptional()
        val memory = readMemory()
        val gpu = readGpu()
        val camera = readCamera()
        val thermal = mapThermalStatus(
            runCatching { powerManager?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE }
                .getOrDefault(PowerManager.THERMAL_STATUS_NONE),
        )

        return DeviceProfile(
            modelName = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
            sdkInt = Build.VERSION.SDK_INT,
            hasGyroscope = hasGyro,
            hasRotationVector = hasRotationVector,
            hasAccelerometer = hasAccel,
            hasMagnetometer = hasMag,
            arCoreAvailable = arCoreAvailable,
            refreshRateHz = refreshRate,
            memory = memory,
            gpu = gpu,
            camera = camera,
            thermalState = thermal,
        )
    }

    private fun readMemory(): MemorySnapshot = runCatching {
        val info = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(info)
        MemorySnapshot(
            totalRamMb = info.totalMem / (1024L * 1024L),
            availableRamMb = info.availMem / (1024L * 1024L),
            isLowMemory = info.lowMemory,
        )
    }.getOrDefault(MemorySnapshot())

    private fun readGpu(): GpuSnapshot = runCatching {
        val req = activityManager?.deviceConfigurationInfo?.reqGlEsVersion ?: 0x00030000
        val major = (req and -0x10000) shr 16
        val minor = req and 0xFFFF
        GpuSnapshot(
            glesMajorVersion = major,
            glesMinorVersion = minor,
            supportsGles30 = major >= 3,
            rendererHint = "OpenGL ES $major.$minor",
        )
    }.getOrDefault(GpuSnapshot())

    private fun readCamera(): CameraCapabilitySnapshot = runCatching {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return@runCatching CameraCapabilitySnapshot()
        var hasRear = false
        var hasFront = false
        var hwLevel = "LEGACY"
        var maxW = 0
        var maxH = 0
        for (id in manager.cameraIdList) {
            val chars = manager.getCameraCharacteristics(id)
            val facing = chars.get(CameraCharacteristics.LENS_FACING)
            if (facing == CameraCharacteristics.LENS_FACING_BACK) {
                hasRear = true
                hwLevel = when (chars.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)) {
                    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL_3"
                    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
                    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED"
                    else -> "LEGACY"
                }
                val streamMap = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                val sizes = streamMap?.getOutputSizes(android.graphics.SurfaceTexture::class.java)
                val best = sizes?.maxByOrNull { it.width * it.height }
                if (best != null) {
                    maxW = best.width
                    maxH = best.height
                }
            } else if (facing == CameraCharacteristics.LENS_FACING_FRONT) {
                hasFront = true
            }
        }
        CameraCapabilitySnapshot(hasRear, hasFront, hwLevel, maxW, maxH)
    }.getOrDefault(CameraCapabilitySnapshot())

    private fun checkArCorePackageOptional(): Boolean = runCatching {
        val pm = context.packageManager
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo("com.google.ar.core", PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo("com.google.ar.core", 0)
        }
        info != null
    }.getOrDefault(false)

    private fun mapThermalStatus(status: Int): ThermalStateLevel = when (status) {
        PowerManager.THERMAL_STATUS_NONE -> ThermalStateLevel.NONE
        PowerManager.THERMAL_STATUS_LIGHT -> ThermalStateLevel.LIGHT
        PowerManager.THERMAL_STATUS_MODERATE -> ThermalStateLevel.MODERATE
        PowerManager.THERMAL_STATUS_SEVERE -> ThermalStateLevel.SEVERE
        PowerManager.THERMAL_STATUS_CRITICAL,
        PowerManager.THERMAL_STATUS_EMERGENCY,
        PowerManager.THERMAL_STATUS_SHUTDOWN,
        -> ThermalStateLevel.CRITICAL
        else -> ThermalStateLevel.UNKNOWN
    }
}

object DeviceCapabilityProbe {
    fun inspect(context: Context): DeviceProfile = HardwareCapabilityMonitor(context).refresh()
}
