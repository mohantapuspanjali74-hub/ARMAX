package com.promyth74.armax.core.tracking

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.promyth74.armax.core.common.ArBackendCapabilities
import com.promyth74.armax.core.common.ArBackendResolver
import com.promyth74.armax.core.common.ArMode
import com.promyth74.armax.core.common.ArmaxLogger
import com.promyth74.armax.core.common.DeviceProfile
import com.promyth74.armax.core.common.ResolvedArBackend
import com.promyth74.armax.core.common.TrackingSource
import com.promyth74.armax.core.common.TrackingSpace
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Real Android 3DoF IMU tracking provider with graceful hardware fallback:
 * 1) Sensor.TYPE_ROTATION_VECTOR (landscape remapped)
 * 2) Sensor.TYPE_ACCELEROMETER + Sensor.TYPE_MAGNETIC_FIELD (OPPO F11 variants without gyro)
 * 3) Touch-drag fallback
 */
class ImuTrackingProvider(context: Context) : TrackingProvider, SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accelSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    private val rotationMatrix = FloatArray(9)
    private val remappedMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)
    private val accelData = FloatArray(3)
    private val magData = FloatArray(3)
    private var hasAccel = false
    private var hasMag = false

    @Volatile
    private var pose = PoseState(source = TrackingSource.TOUCH_ONLY)

    @Volatile
    private var touchYawOffsetDeg = 0f

    @Volatile
    private var touchPitchOffsetDeg = 0f

    override val activeSource: TrackingSource
        get() = when {
            rotationSensor != null -> TrackingSource.IMU_ROTATION_VECTOR
            accelSensor != null && magSensor != null -> TrackingSource.IMU_ACCEL_MAG_FALLBACK
            else -> TrackingSource.TOUCH_ONLY
        }

    override fun start() {
        val sm = sensorManager ?: return
        when {
            rotationSensor != null -> {
                sm.registerListener(this, rotationSensor, SensorManager.SENSOR_DELAY_GAME)
                ArmaxLogger.i("TRACKING", "Started 3DoF TYPE_ROTATION_VECTOR IMU tracking")
            }
            accelSensor != null && magSensor != null -> {
                sm.registerListener(this, accelSensor, SensorManager.SENSOR_DELAY_GAME)
                sm.registerListener(this, magSensor, SensorManager.SENSOR_DELAY_GAME)
                ArmaxLogger.i("TRACKING", "Gyro/RotVec missing; started Accel+Mag 3DoF fallback")
            }
            else -> {
                ArmaxLogger.w("TRACKING", "Orientation sensors unavailable; using touch aim fallback")
            }
        }
    }

    override fun stop() {
        sensorManager?.unregisterListener(this)
    }

    fun applyTouchDelta(deltaYawDeg: Float, deltaPitchDeg: Float) {
        touchYawOffsetDeg = wrapDegrees(touchYawOffsetDeg + deltaYawDeg)
        touchPitchOffsetDeg = (touchPitchOffsetDeg + deltaPitchDeg).coerceIn(-65f, 65f)
    }

    override fun currentPose(): PoseState = pose.copy(
        yawDeg = wrapDegrees(pose.yawDeg + touchYawOffsetDeg),
        pitchDeg = (pose.pitchDeg + touchPitchOffsetDeg).coerceIn(-80f, 80f),
        source = activeSource,
    )

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                updateOrientationFromMatrix(rotationMatrix, TrackingSource.IMU_ROTATION_VECTOR)
            }
            Sensor.TYPE_ACCELEROMETER -> {
                lowPassFilter(event.values, accelData, alpha = 0.22f)
                hasAccel = true
                if (hasMag && SensorManager.getRotationMatrix(rotationMatrix, null, accelData, magData)) {
                    updateOrientationFromMatrix(rotationMatrix, TrackingSource.IMU_ACCEL_MAG_FALLBACK)
                }
            }
            Sensor.TYPE_MAGNETIC_FIELD -> {
                lowPassFilter(event.values, magData, alpha = 0.22f)
                hasMag = true
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun updateOrientationFromMatrix(matrix: FloatArray, src: TrackingSource) {
        // Landscape sensor remap for rear-facing AR aiming.
        SensorManager.remapCoordinateSystem(
            matrix,
            SensorManager.AXIS_Y,
            SensorManager.AXIS_MINUS_X,
            remappedMatrix,
        )
        SensorManager.getOrientation(remappedMatrix, orientationAngles)
        val yaw = Math.toDegrees(orientationAngles[0].toDouble()).toFloat()
        val pitch = Math.toDegrees(orientationAngles[1].toDouble()).toFloat()
        val roll = Math.toDegrees(orientationAngles[2].toDouble()).toFloat()
        pose = PoseState(yawDeg = yaw, pitchDeg = pitch, rollDeg = roll, source = src, confidence = 1.0f)
    }

    private fun lowPassFilter(input: FloatArray, output: FloatArray, alpha: Float) {
        for (i in 0 until minOf(input.size, output.size)) {
            output[i] = output[i] + alpha * (input[i] - output[i])
        }
    }
}

/**
 * Camera-relative 2D/2.5D target descriptor used by Universal AR.
 * Explicitly defined in angular offsets (NOT metric 3D meters).
 */
data class AngularTarget(
    val id: String,
    val label: String,
    val bearingDeg: Float,
    val elevationDeg: Float,
    val hp: Int = 100,
    val maxHp: Int = 100,
    val isHostile: Boolean = true,
)

data class ProjectedTarget(
    val target: AngularTarget,
    val screenX: Float,           // Normalized 0..1 (clamped when offscreen)
    val screenY: Float,
    val isVisible: Boolean,
    val edgeArrowAngleRad: Float, // Direction chevron angle when offscreen
    val angularDistanceDeg: Float,
)

/**
 * Pure-Kotlin angular FOV projector for Universal AR 2D/2.5D camera-relative placement.
 */
object AngularTargetProjector {
    fun project(
        target: AngularTarget,
        cameraYawDeg: Float,
        cameraPitchDeg: Float,
        horizontalFovDeg: Float = 66f,
        verticalFovDeg: Float = 40f,
    ): ProjectedTarget {
        val dYaw = shortestAngleDeltaDeg(target.bearingDeg, cameraYawDeg)
        val dPitch = target.elevationDeg - cameraPitchDeg
        val rawX = 0.5f + (dYaw / horizontalFovDeg)
        val rawY = 0.5f - (dPitch / verticalFovDeg)
        val visible = rawX in 0.03f..0.97f && rawY in 0.05f..0.95f && abs(dYaw) <= horizontalFovDeg * 0.65f
        val arrowAngle = atan2((rawY - 0.5f).toDouble(), (rawX - 0.5f).toDouble()).toFloat()
        val angDist = hypot(dYaw.toDouble(), dPitch.toDouble()).toFloat()
        return ProjectedTarget(
            target = target,
            screenX = rawX.coerceIn(0.06f, 0.94f),
            screenY = rawY.coerceIn(0.09f, 0.91f),
            isVisible = visible,
            edgeArrowAngleRad = arrowAngle,
            angularDistanceDeg = angDist,
        )
    }

    fun isWithinHitReticle(projected: ProjectedTarget, reticleX: Float = 0.5f, reticleY: Float = 0.5f, radius: Float = 0.09f): Boolean {
        if (!projected.isVisible) return false
        return hypot((projected.screenX - reticleX).toDouble(), (projected.screenY - reticleY).toDouble()) <= radius
    }

    fun shortestAngleDeltaDeg(targetDeg: Float, currentDeg: Float): Float {
        var delta = (targetDeg - currentDeg) % 360f
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        return delta
    }
}

private fun wrapDegrees(deg: Float): Float {
    var d = deg % 360f
    if (d > 180f) d -= 360f
    if (d < -180f) d += 360f
    return d
}

/**
 * Unified backend contract separating Universal AR (2D/3DoF) from Optional Enhanced ARCore (6DoF).
 */
interface ArSessionBackend {
    val capabilities: ArBackendCapabilities
    fun start(): Boolean
    fun stop()
}

class UniversalArBackend(
    private val trackingProvider: TrackingProvider,
) : ArSessionBackend {
    override val capabilities: ArBackendCapabilities
        get() = ArBackendCapabilities.universalDefault(trackingProvider.activeSource)

    override fun start(): Boolean {
        trackingProvider.start()
        return true
    }

    override fun stop() {
        trackingProvider.stop()
    }
}

/**
 * Separate optional Enhanced ARCore backend seam.
 * Uses zero mandatory ARCore SDK dependency; checks runtime availability safely and
 * immediately delegates fallback to Universal AR whenever missing or initialization fails.
 */
class OptionalArCoreBackend(
    private val deviceProfile: DeviceProfile,
) : ArSessionBackend {
    @Volatile
    var lastInitFailed: Boolean = false
        private set

    override val capabilities: ArBackendCapabilities
        get() = ArBackendCapabilities.enhancedArCore(depthSupported = deviceProfile.sdkInt >= 33 && deviceProfile.arCoreAvailable)

    override fun start(): Boolean {
        if (!deviceProfile.arCoreAvailable) {
            lastInitFailed = true
            ArmaxLogger.i("ARCORE", "ARCore absent; immediate fallback to Universal AR")
            return false
        }
        // Optional ARCore native Session AAR wiring is pluggable here without forcing install.
        lastInitFailed = true
        ArmaxLogger.i("ARCORE", "Optional ARCore Session module not bundled in this build; using Universal AR fallback.")
        return false
    }

    override fun stop() = Unit
}

class ArBackendManager(
    deviceProfile: DeviceProfile,
    trackingProvider: TrackingProvider,
) {
    private val universal = UniversalArBackend(trackingProvider)
    private val arCore = OptionalArCoreBackend(deviceProfile)
    private var device = deviceProfile

    fun updateDevice(profile: DeviceProfile) {
        device = profile
    }

    fun activate(requestedMode: ArMode): ResolvedArBackend {
        val wantArCore = requestedMode != ArMode.UNIVERSAL_AR
        val arCoreStarted = if (wantArCore && device.arCoreAvailable) arCore.start() else false
        val resolved = ArBackendResolver.resolve(
            requested = requestedMode,
            device = device,
            arCoreRuntimeReady = arCoreStarted,
            arCoreFailed = wantArCore && device.arCoreAvailable && !arCoreStarted,
            depthApiSupported = arCoreStarted && arCore.capabilities.supportsDepthApi,
        )
        if (resolved.activeMode == ArMode.UNIVERSAL_AR) {
            universal.start()
        }
        ArmaxLogger.i("AR", "Active backend=${resolved.activeMode.label}, space=${resolved.capabilities.trackingSpace.badge}, fallback=${resolved.fellBackToUniversal}")
        return resolved
    }

    fun stop() {
        universal.stop()
        arCore.stop()
    }
}
