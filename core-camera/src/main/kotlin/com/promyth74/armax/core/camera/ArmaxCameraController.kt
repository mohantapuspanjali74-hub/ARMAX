package com.promyth74.armax.core.camera

import android.content.Context
import android.graphics.SurfaceTexture
import android.hardware.display.DisplayManager
import android.util.Size
import android.view.Surface
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.promyth74.armax.core.common.ArmaxLogger
import com.promyth74.armax.core.common.QualityProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Adaptive CameraX stream configuration capped at 720p processing by default.
 */
data class CameraStreamConfig(
    val previewWidth: Int,
    val previewHeight: Int,
    val analysisWidth: Int,
    val analysisHeight: Int,
    val targetAnalysisHz: Int,
    val keepOnlyLatestFrame: Boolean = true,
) {
    companion object {
        const val DEFAULT_PROCESSING_CAP_HEIGHT = 720

        fun fromQuality(profile: QualityProfile): CameraStreamConfig = CameraStreamConfig(
            previewWidth = profile.cameraPreviewWidth.coerceAtMost(1280),
            previewHeight = profile.cameraPreviewHeight.coerceAtMost(DEFAULT_PROCESSING_CAP_HEIGHT),
            analysisWidth = profile.cameraAnalysisWidth.coerceAtMost(1280),
            analysisHeight = profile.cameraAnalysisHeight.coerceAtMost(DEFAULT_PROCESSING_CAP_HEIGHT),
            targetAnalysisHz = profile.poseInferenceHz.coerceIn(6, 30),
        )
    }
}

data class CameraRuntimeState(
    val isActive: Boolean = false,
    val hasTorch: Boolean = false,
    val torchEnabled: Boolean = false,
    val supportsExposureCompensation: Boolean = false,
    val exposureIndex: Int = 0,
    val minExposureIndex: Int = 0,
    val maxExposureIndex: Int = 0,
    val rotationDegrees: Int = 0,
    val processedFps: Float = 0f,
    val droppedFrames: Long = 0L,
    val lastError: String? = null,
)

/**
 * Pure-Kotlin monotonic frame throttle gate preventing CPU/thermal saturation on background CV.
 */
class FrameThrottleGate(private val maxHz: Int) {
    private val minIntervalNs: Long = if (maxHz <= 0) 0L else 1_000_000_000L / maxHz.toLong()
    private var lastAcceptedNs: Long = Long.MIN_VALUE
    var acceptedCount: Long = 0L
        private set
    var droppedCount: Long = 0L
        private set

    fun shouldProcess(nowNs: Long): Boolean {
        if (lastAcceptedNs == Long.MIN_VALUE || (nowNs - lastAcceptedNs) >= minIntervalNs) {
            lastAcceptedNs = nowNs
            acceptedCount += 1L
            return true
        }
        droppedCount += 1L
        return false
    }

    fun reset() {
        lastAcceptedNs = Long.MIN_VALUE
        acceptedCount = 0L
        droppedCount = 0L
    }
}

/**
 * Pure-Kotlin normalized coordinate transform mapping sensor-space [0..1] points
 * to landscape display-space [0..1] across rotation steps (0/90/180/270) and optional mirroring.
 */
object CoordinateTransform {
    fun sensorToDisplay(
        normX: Float,
        normY: Float,
        rotationDegrees: Int,
        mirrorHorizontal: Boolean = false,
    ): Pair<Float, Float> {
        val x = normX.coerceIn(0f, 1f)
        val y = normY.coerceIn(0f, 1f)
        val normalizedRot = ((rotationDegrees % 360) + 360) % 360
        val (rx, ry) = when (normalizedRot) {
            90 -> (1f - y) to x
            180 -> (1f - x) to (1f - y)
            270 -> y to (1f - x)
            else -> x to y
        }
        return (if (mirrorHorizontal) 1f - rx else rx) to ry
    }
}

interface ArmaxCameraController {
    val runtimeState: StateFlow<CameraRuntimeState>
    fun configure(config: CameraStreamConfig)
    fun bindToSurfaceTexture(
        lifecycleOwner: LifecycleOwner,
        surfaceTexture: SurfaceTexture,
        onFrameAnalyzed: (ImageProxy, Int) -> Unit,
    )
    fun tapToFocus(normX: Float, normY: Float)
    fun setExposureDelta(delta: Int)
    fun setTorchEnabled(enabled: Boolean)
    fun release()
}

/**
 * Real rear-camera CameraX controller delivering zero-copy Preview frames directly to a
 * GL_TEXTURE_EXTERNAL_OES SurfaceTexture + throttled async YUV_420_888 ImageAnalysis.
 */
class CameraXArmaxController(private val context: Context) : ArmaxCameraController {
    private val _runtimeState = MutableStateFlow(CameraRuntimeState())
    override val runtimeState: StateFlow<CameraRuntimeState> = _runtimeState.asStateFlow()

    private var config: CameraStreamConfig = CameraStreamConfig.fromQuality(QualityProfile.BALANCED)
    private var cameraProvider: ProcessCameraProvider? = null
    private var activeCamera: Camera? = null
    private var previewSurface: Surface? = null
    private var analysisExecutor: ExecutorService? = null
    private var throttleGate = FrameThrottleGate(config.targetAnalysisHz)

    private var fpsWindowStartNs: Long = 0L
    private var fpsWindowFrames: Int = 0

    override fun configure(config: CameraStreamConfig) {
        this.config = config
        this.throttleGate = FrameThrottleGate(config.targetAnalysisHz)
        ArmaxLogger.i(
            "CAMERA",
            "Configured CameraX preview=${config.previewWidth}x${config.previewHeight} analysis=${config.analysisWidth}x${config.analysisHeight}@${config.targetAnalysisHz}Hz",
        )
    }

    override fun bindToSurfaceTexture(
        lifecycleOwner: LifecycleOwner,
        surfaceTexture: SurfaceTexture,
        onFrameAnalyzed: (ImageProxy, Int) -> Unit,
    ) {
        if (!ArmaxPermissionHelper.hasCameraPermission(context)) {
            _runtimeState.value = _runtimeState.value.copy(
                isActive = false,
                lastError = "Camera permission not granted.",
            )
            return
        }

        val executor = analysisExecutor ?: Executors.newSingleThreadExecutor().also { analysisExecutor = it }
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            runCatching {
                val provider = future.get()
                cameraProvider = provider
                provider.unbindAll()

                val rotation = currentDisplayRotation()
                val previewSelector = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(config.previewWidth, config.previewHeight),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER,
                        ),
                    )
                    .build()

                val preview = Preview.Builder()
                    .setResolutionSelector(previewSelector)
                    .setTargetRotation(rotation)
                    .build()

                surfaceTexture.setDefaultBufferSize(config.previewWidth, config.previewHeight)
                previewSurface?.release()
                val targetSurface = Surface(surfaceTexture)
                previewSurface = targetSurface

                preview.setSurfaceProvider { request ->
                    val surface = previewSurface ?: targetSurface
                    request.provideSurface(surface, ContextCompat.getMainExecutor(context)) {
                        // Surface release managed in release() / next bind.
                    }
                }

                val analysisSelector = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(config.analysisWidth, config.analysisHeight),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER,
                        ),
                    )
                    .build()

                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(analysisSelector)
                    .setTargetRotation(rotation)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                throttleGate.reset()
                fpsWindowStartNs = System.nanoTime()
                fpsWindowFrames = 0

                analysis.setAnalyzer(executor) { proxy ->
                    val nowNs = System.nanoTime()
                    if (throttleGate.shouldProcess(nowNs)) {
                        val rotDeg = proxy.imageInfo.rotationDegrees
                        try {
                            onFrameAnalyzed(proxy, rotDeg)
                        } finally {
                            proxy.close()
                        }
                        fpsWindowFrames += 1
                        val elapsedNs = nowNs - fpsWindowStartNs
                        if (elapsedNs >= 1_000_000_000L) {
                            val fps = fpsWindowFrames * 1_000_000_000f / elapsedNs.toFloat()
                            _runtimeState.value = _runtimeState.value.copy(
                                processedFps = fps,
                                droppedFrames = throttleGate.droppedCount,
                                rotationDegrees = rotDeg,
                            )
                            fpsWindowStartNs = nowNs
                            fpsWindowFrames = 0
                        }
                    } else {
                        proxy.close()
                    }
                }

                val camera = provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis,
                )
                activeCamera = camera
                val exposure = camera.cameraInfo.exposureState
                val range = exposure.exposureCompensationRange
                _runtimeState.value = CameraRuntimeState(
                    isActive = true,
                    hasTorch = camera.cameraInfo.hasFlashUnit(),
                    torchEnabled = false,
                    supportsExposureCompensation = exposure.isExposureCompensationSupported,
                    exposureIndex = exposure.exposureCompensationIndex,
                    minExposureIndex = range.lower,
                    maxExposureIndex = range.upper,
                    rotationDegrees = currentDisplayRotationDegrees(),
                )
                ArmaxLogger.i("CAMERA", "CameraX rear camera bound (torch=${camera.cameraInfo.hasFlashUnit()}, exposure=${exposure.isExposureCompensationSupported})")
            }.onFailure { err ->
                ArmaxLogger.e("CAMERA", "Failed to bind CameraX", err)
                _runtimeState.value = _runtimeState.value.copy(
                    isActive = false,
                    lastError = err.message ?: "Camera bind failed.",
                )
            }
        }, ContextCompat.getMainExecutor(context))
    }

    override fun tapToFocus(normX: Float, normY: Float) {
        val cam = activeCamera ?: return
        runCatching {
            val factory = SurfaceOrientedMeteringPointFactory(1f, 1f)
            val point = factory.createPoint(normX.coerceIn(0f, 1f), normY.coerceIn(0f, 1f))
            val action = FocusMeteringAction.Builder(
                point,
                FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE,
            ).setAutoCancelDuration(3, TimeUnit.SECONDS).build()
            cam.cameraControl.startFocusAndMetering(action)
        }.onFailure { err ->
            ArmaxLogger.w("CAMERA", "Focus action failed: ${err.message}")
        }
    }

    override fun setExposureDelta(delta: Int) {
        val cam = activeCamera ?: return
        val state = cam.cameraInfo.exposureState
        if (!state.isExposureCompensationSupported) return
        val target = (state.exposureCompensationIndex + delta)
            .coerceIn(state.exposureCompensationRange.lower, state.exposureCompensationRange.upper)
        cam.cameraControl.setExposureCompensationIndex(target)
        _runtimeState.value = _runtimeState.value.copy(exposureIndex = target)
    }

    override fun setTorchEnabled(enabled: Boolean) {
        val cam = activeCamera ?: return
        if (!cam.cameraInfo.hasFlashUnit()) return
        cam.cameraControl.enableTorch(enabled)
        _runtimeState.value = _runtimeState.value.copy(torchEnabled = enabled)
    }

    override fun release() {
        runCatching { cameraProvider?.unbindAll() }
        activeCamera = null
        previewSurface?.release()
        previewSurface = null
        analysisExecutor?.shutdownNow()
        analysisExecutor = null
        _runtimeState.value = _runtimeState.value.copy(isActive = false, torchEnabled = false)
        ArmaxLogger.i("CAMERA", "CameraX released")
    }

    private fun currentDisplayRotation(): Int = runCatching {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        dm?.getDisplay(android.view.Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_90
    }.getOrDefault(Surface.ROTATION_90)

    private fun currentDisplayRotationDegrees(): Int = when (currentDisplayRotation()) {
        Surface.ROTATION_0 -> 0
        Surface.ROTATION_90 -> 90
        Surface.ROTATION_180 -> 180
        Surface.ROTATION_270 -> 270
        else -> 90
    }
}
