package com.promyth74.armax.core.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.os.SystemClock
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult
import com.promyth74.armax.core.common.ArmaxLogger
import com.promyth74.armax.core.common.QualityProfile
import com.promyth74.armax.core.common.TrackingSpace
import com.promyth74.armax.core.game.HitboxConfig
import com.promyth74.armax.core.game.TeamSide
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Completely offline MediaPipe Tasks Vision Pose Landmarker engine.
 * - Loads bundled `models/pose_landmarker_lite.task` directly from APK assets (zero network).
 * - Uses RunningMode.LIVE_STREAM asynchronous inference.
 * - Evaluates GPU delegate with automatic fallback to CPU for OPPO F11 / Mali-G72 MP3 stability.
 * - Estimates SCREEN_SPACE_2D landmarks ONLY (never claims real-world metric depth).
 */
class MediaPipePoseLandmarkerEngine(
    private val context: Context,
    private val modelAssetPath: String = DEFAULT_MODEL_PATH,
) {
    private val _snapshot = MutableStateFlow(
        PosePipelineSnapshot(modelBundled = isModelBundled(), modelAssetPath = modelAssetPath),
    )
    val snapshot: StateFlow<PosePipelineSnapshot> = _snapshot.asStateFlow()

    private var landmarker: PoseLandmarker? = null
    private var tracker = MultiPersonPoseTracker(maxTracks = 2)
    private var activeConfig = HitboxConfig()
    private val isBusy = AtomicBoolean(false)

    @Volatile
    private var lastFrameStartMs: Long = 0L

    @Volatile
    private var latestBitmapForColorSample: Bitmap? = null

    fun isModelBundled(): Boolean = runCatching {
        context.assets.open(modelAssetPath).use { it.available() > 0 }
    }.getOrDefault(false)

    fun start(
        qualityProfile: QualityProfile,
        delegatePreference: InferenceDelegatePreference,
        hitboxConfig: HitboxConfig,
    ) {
        stop()
        activeConfig = hitboxConfig
        val maxPoses = when (qualityProfile) {
            QualityProfile.LOW -> 1
            QualityProfile.BALANCED -> 2
            QualityProfile.HIGH -> 3
        }
        tracker = MultiPersonPoseTracker(maxTracks = maxPoses)

        if (!isModelBundled()) {
            _snapshot.value = PosePipelineSnapshot(
                status = PoseEngineStatus.MODEL_MISSING,
                activeDelegateLabel = "NONE",
                modelBundled = false,
                modelAssetPath = modelAssetPath,
                statusDetail = "Bundled model $modelAssetPath not found in APK assets.",
            )
            ArmaxLogger.e("VISION", "Bundled MediaPipe model missing: $modelAssetPath")
            return
        }

        val tryOrder = when (delegatePreference) {
            InferenceDelegatePreference.CPU -> listOf(Delegate.CPU)
            InferenceDelegatePreference.GPU -> listOf(Delegate.GPU, Delegate.CPU)
            InferenceDelegatePreference.AUTO -> {
                // On LOW profile (e.g., OPPO F11 Mali-G72 MP3), prefer predictable CPU delegate.
                if (qualityProfile == QualityProfile.LOW) listOf(Delegate.CPU, Delegate.GPU)
                else listOf(Delegate.GPU, Delegate.CPU)
            }
        }

        for (delegate in tryOrder) {
            val initialized = runCatching {
                val baseOptions = BaseOptions.builder()
                    .setModelAssetPath(modelAssetPath)
                    .setDelegate(delegate)
                    .build()
                val options = PoseLandmarker.PoseLandmarkerOptions.builder()
                    .setBaseOptions(baseOptions)
                    .setRunningMode(RunningMode.LIVE_STREAM)
                    .setNumPoses(maxPoses)
                    .setMinPoseDetectionConfidence(hitboxConfig.minConfidence.coerceIn(0.25f, 0.9f))
                    .setMinPosePresenceConfidence(hitboxConfig.minConfidence.coerceIn(0.25f, 0.9f))
                    .setMinTrackingConfidence(hitboxConfig.minConfidence.coerceIn(0.25f, 0.9f))
                    .setResultListener { result, _ -> onPoseResult(result) }
                    .setErrorListener { err ->
                        ArmaxLogger.e("VISION", "MediaPipe runtime error (${delegate.name}): ${err.message}")
                        isBusy.set(false)
                    }
                    .build()
                PoseLandmarker.createFromOptions(context, options)
            }.onFailure { err ->
                ArmaxLogger.w("VISION", "Delegate ${delegate.name} init failed: ${err.message}")
            }.getOrNull()

            if (initialized != null) {
                landmarker = initialized
                val status = if (delegate == Delegate.GPU) PoseEngineStatus.ACTIVE_GPU else PoseEngineStatus.ACTIVE_CPU
                _snapshot.value = PosePipelineSnapshot(
                    status = status,
                    activeDelegateLabel = delegate.name,
                    modelBundled = true,
                    modelAssetPath = modelAssetPath,
                    trackingSpace = TrackingSpace.SCREEN_SPACE_2D,
                    statusDetail = "Offline Lite model • maxPoses=$maxPoses • delegate=${delegate.name}",
                )
                ArmaxLogger.i("VISION", "MediaPipe PoseLandmarker started offline (delegate=${delegate.name}, maxPoses=$maxPoses)")
                return
            }
        }

        _snapshot.value = PosePipelineSnapshot(
            status = PoseEngineStatus.UNAVAILABLE,
            activeDelegateLabel = "NONE",
            modelBundled = true,
            modelAssetPath = modelAssetPath,
            statusDetail = "Unable to initialize CPU or GPU PoseLandmarker delegate.",
        )
    }

    fun updateHitboxConfig(config: HitboxConfig) {
        activeConfig = config
    }

    /**
     * Submits a rotated landscape ARGB Bitmap for asynchronous non-blocking inference.
     * Drops frames silently if the previous frame is still running.
     */
    fun processAsync(bitmap: Bitmap) {
        val engine = landmarker ?: return
        if (!isBusy.compareAndSet(false, true)) return
        val nowMs = SystemClock.uptimeMillis()
        lastFrameStartMs = nowMs
        latestBitmapForColorSample = bitmap

        runCatching {
            val mpImage = BitmapImageBuilder(bitmap).build()
            engine.detectAsync(mpImage, nowMs)
        }.onFailure { err ->
            ArmaxLogger.w("VISION", "detectAsync failed: ${err.message}")
            isBusy.set(false)
        }
    }

    private fun onPoseResult(result: PoseLandmarkerResult) {
        val elapsedMs = (SystemClock.uptimeMillis() - lastFrameStartMs).coerceAtLeast(0L)
        val bmp = latestBitmapForColorSample
        val detections = mutableListOf<Pair<List<NormalizedLandmark2D>, TeamSide>>()
        val hsvHints = mutableListOf<Pair<TeamSide, Float?>>()

        for (pose in result.landmarks()) {
            val converted = pose.map { lm ->
                NormalizedLandmark2D(
                    x = lm.x().coerceIn(0f, 1f),
                    y = lm.y().coerceIn(0f, 1f),
                    z = lm.z(),
                    visibility = lm.visibility().orElse(1f),
                    presence = lm.presence().orElse(1f),
                )
            }
            detections += converted to TeamSide.NONE
            val regions = BodyRegionEstimator.estimate(converted, activeConfig)
            val hint = if (bmp != null && !bmp.isRecycled && regions != null && regions.torsoPolygon.isNotEmpty()) {
                sampleTorsoHsv(bmp, regions.torsoPolygon)
            } else {
                TeamSide.NONE to null
            }
            hsvHints += hint
        }

        val tracked = tracker.update(
            detections = detections,
            nowMs = System.currentTimeMillis(),
            config = activeConfig,
            hsvHints = hsvHints,
        )

        _snapshot.value = _snapshot.value.copy(
            inferenceTimeMs = elapsedMs,
            trackedPeople = tracked,
            trackingSpace = TrackingSpace.SCREEN_SPACE_2D,
        )
        isBusy.set(false)
    }

    private fun sampleTorsoHsv(bitmap: Bitmap, poly: List<PosePoint>): Pair<TeamSide, Float?> {
        val cx = poly.map { it.x }.average().toFloat()
        val cy = poly.map { it.y }.average().toFloat()
        val w = bitmap.width
        val h = bitmap.height
        val samples = IntArray(25)
        var idx = 0
        for (dy in -2..2) {
            for (dx in -2..2) {
                val px = ((cx + dx * 0.015f) * w).toInt().coerceIn(0, w - 1)
                val py = ((cy + dy * 0.015f) * h).toInt().coerceIn(0, h - 1)
                samples[idx++] = bitmap.getPixel(px, py)
            }
        }
        return TorsoColorClassifier.classifySamples(samples)
    }

    fun assignExplicitTeam(trackId: Int, team: TeamSide) {
        tracker.assignExplicitTeam(trackId, team)
    }

    fun stop() {
        runCatching { landmarker?.close() }
        landmarker = null
        latestBitmapForColorSample = null
        tracker.clear()
        isBusy.set(false)
    }

    companion object {
        const val DEFAULT_MODEL_PATH = "models/pose_landmarker_lite.task"

        /**
         * Fast subsampled YUV_420_888 (Y + U + V planes) -> landscape ARGB Bitmap converter
         * suitable for background CameraX ImageAnalysis threads.
         */
        fun yuvPlanesToBitmap(
            yBuf: ByteBuffer,
            uBuf: ByteBuffer,
            vBuf: ByteBuffer,
            width: Int,
            height: Int,
            yRowStride: Int,
            uvRowStride: Int,
            uvPixelStride: Int,
            rotationDegrees: Int,
            downsample: Int = 2,
        ): Bitmap {
            val outW = (width / downsample).coerceAtLeast(1)
            val outH = (height / downsample).coerceAtLeast(1)
            val pixels = IntArray(outW * outH)
            val yd = yBuf.duplicate()
            val ud = uBuf.duplicate()
            val vd = vBuf.duplicate()

            for (oy in 0 until outH) {
                val sy = oy * downsample
                val yRow = sy * yRowStride
                val uvRow = (sy / 2) * uvRowStride
                for (ox in 0 until outW) {
                    val sx = ox * downsample
                    val yIdx = yRow + sx
                    val uvIdx = uvRow + (sx / 2) * uvPixelStride
                    val y = if (yIdx in 0 until yd.limit()) (yd.get(yIdx).toInt() and 0xFF) else 0
                    val u = if (uvIdx in 0 until ud.limit()) (ud.get(uvIdx).toInt() and 0xFF) - 128 else 0
                    val v = if (uvIdx in 0 until vd.limit()) (vd.get(uvIdx).toInt() and 0xFF) - 128 else 0

                    val r = (y + 1.402f * v).toInt().coerceIn(0, 255)
                    val g = (y - 0.344136f * u - 0.714136f * v).toInt().coerceIn(0, 255)
                    val b = (y + 1.772f * u).toInt().coerceIn(0, 255)
                    pixels[oy * outW + ox] = Color.rgb(r, g, b)
                }
            }

            val raw = Bitmap.createBitmap(pixels, outW, outH, Bitmap.Config.ARGB_8888)
            if (rotationDegrees % 360 == 0) return raw
            val mat = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
            val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, mat, false)
            raw.recycle()
            return rotated
        }
    }
}
