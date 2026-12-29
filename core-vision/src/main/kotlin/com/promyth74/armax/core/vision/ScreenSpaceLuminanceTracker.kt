package com.promyth74.armax.core.vision

import com.promyth74.armax.core.common.TrackingSpace
import java.nio.ByteBuffer
import kotlin.math.abs

data class ScreenSpaceVisionFrame(
    val averageLuminance: Float = 0.5f,     // 0.0 dark -> 1.0 bright
    val centerContrast: Float = 0.0f,       // 0.0 flat -> 1.0 high contrast
    val peakSaliencyNormX: Float = 0.5f,    // 2D screen space ONLY
    val peakSaliencyNormY: Float = 0.5f,
    val peakSaliencyScore: Float = 0.0f,
    val isLowLight: Boolean = false,
    val trackingSpace: TrackingSpace = TrackingSpace.SCREEN_SPACE_2D,
)

/**
 * Lightweight, zero-dependency Y-plane (YUV luminance) computer vision analyzer.
 * Runs off the main UI thread inside CameraX ImageAnalysis.
 * Strictly reports 2D screen-space saliency and brightness (never claims 3D depth).
 */
class ScreenSpaceLuminanceTracker(
    private val gridCols: Int = 8,
    private val gridRows: Int = 4,
) {
    private var previousGrid: FloatArray? = null

    fun analyzeYPlane(
        yPlane: ByteBuffer,
        width: Int,
        height: Int,
        rowStride: Int,
        pixelStride: Int,
    ): ScreenSpaceVisionFrame {
        if (width <= 0 || height <= 0 || rowStride <= 0 || pixelStride <= 0) {
            return ScreenSpaceVisionFrame()
        }
        val buf = yPlane.duplicate()
        val sampleStepX = (width / 32).coerceAtLeast(1)
        val sampleStepY = (height / 18).coerceAtLeast(1)

        var totalLuma = 0f
        var totalSamples = 0
        var centerMin = 255
        var centerMax = 0

        val gridSum = FloatArray(gridCols * gridRows)
        val gridCount = IntArray(gridCols * gridRows)

        var y = 0
        while (y < height) {
            val rowOffset = y * rowStride
            val gy = ((y * gridRows) / height).coerceIn(0, gridRows - 1)
            var x = 0
            while (x < width) {
                val idx = rowOffset + x * pixelStride
                if (idx in 0 until buf.limit()) {
                    val lum = buf.get(idx).toInt() and 0xFF
                    totalLuma += lum
                    totalSamples += 1
                    val gx = ((x * gridCols) / width).coerceIn(0, gridCols - 1)
                    val cell = gy * gridCols + gx
                    gridSum[cell] += lum
                    gridCount[cell] += 1

                    if (x in (width * 2 / 5)..(width * 3 / 5) && y in (height * 2 / 5)..(height * 3 / 5)) {
                        if (lum < centerMin) centerMin = lum
                        if (lum > centerMax) centerMax = lum
                    }
                }
                x += sampleStepX
            }
            y += sampleStepY
        }

        if (totalSamples == 0) return ScreenSpaceVisionFrame()

        val currentGrid = FloatArray(gridCols * gridRows) { i ->
            if (gridCount[i] > 0) (gridSum[i] / gridCount[i]) / 255f else 0f
        }
        val prev = previousGrid
        var peakScore = 0f
        var peakCell = (gridRows / 2) * gridCols + (gridCols / 2)
        if (prev != null && prev.size == currentGrid.size) {
            for (i in currentGrid.indices) {
                val delta = abs(currentGrid[i] - prev[i])
                if (delta > peakScore) {
                    peakScore = delta
                    peakCell = i
                }
            }
        }
        previousGrid = currentGrid

        val avgNorm = (totalLuma / totalSamples) / 255f
        val contrast = if (centerMax >= centerMin) (centerMax - centerMin) / 255f else 0f
        val px = ((peakCell % gridCols) + 0.5f) / gridCols.toFloat()
        val py = ((peakCell / gridCols) + 0.5f) / gridRows.toFloat()

        return ScreenSpaceVisionFrame(
            averageLuminance = avgNorm.coerceIn(0f, 1f),
            centerContrast = contrast.coerceIn(0f, 1f),
            peakSaliencyNormX = px,
            peakSaliencyNormY = py,
            peakSaliencyScore = peakScore.coerceIn(0f, 1f),
            isLowLight = avgNorm < 0.22f,
            trackingSpace = TrackingSpace.SCREEN_SPACE_2D,
        )
    }

    fun reset() {
        previousGrid = null
    }
}
