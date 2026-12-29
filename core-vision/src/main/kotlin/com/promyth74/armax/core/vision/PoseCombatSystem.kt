package com.promyth74.armax.core.vision

import com.promyth74.armax.core.common.TrackingSpace
import com.promyth74.armax.core.game.CombatHitEvent
import com.promyth74.armax.core.game.CombatHitZone
import com.promyth74.armax.core.game.HitboxConfig
import com.promyth74.armax.core.game.TeamHitPolicy
import com.promyth74.armax.core.game.TeamSide
import com.promyth74.armax.core.game.WeaponStats
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Standard 33 MediaPipe Pose Landmark indices.
 */
object PoseLandmarkIndex {
    const val NOSE = 0
    const val LEFT_EYE_INNER = 1
    const val LEFT_EYE = 2
    const val LEFT_EYE_OUTER = 3
    const val RIGHT_EYE_INNER = 4
    const val RIGHT_EYE = 5
    const val RIGHT_EYE_OUTER = 6
    const val LEFT_EAR = 7
    const val RIGHT_EAR = 8
    const val MOUTH_LEFT = 9
    const val MOUTH_RIGHT = 10
    const val LEFT_SHOULDER = 11
    const val RIGHT_SHOULDER = 12
    const val LEFT_ELBOW = 13
    const val RIGHT_ELBOW = 14
    const val LEFT_WRIST = 15
    const val RIGHT_WRIST = 16
    const val LEFT_PINKY = 17
    const val RIGHT_PINKY = 18
    const val LEFT_INDEX = 19
    const val RIGHT_INDEX = 20
    const val LEFT_THUMB = 21
    const val RIGHT_THUMB = 22
    const val LEFT_HIP = 23
    const val RIGHT_HIP = 24
    const val LEFT_KNEE = 25
    const val RIGHT_KNEE = 26
    const val LEFT_ANKLE = 27
    const val RIGHT_ANKLE = 28
    const val LEFT_HEEL = 29
    const val RIGHT_HEEL = 30
    const val LEFT_FOOT_INDEX = 31
    const val RIGHT_FOOT_INDEX = 32

    const val LANDMARK_COUNT = 33

    val SKELETON_EDGES: List<Pair<Int, Int>> = listOf(
        LEFT_SHOULDER to RIGHT_SHOULDER,
        LEFT_SHOULDER to LEFT_HIP,
        RIGHT_SHOULDER to RIGHT_HIP,
        LEFT_HIP to RIGHT_HIP,
        LEFT_SHOULDER to LEFT_ELBOW,
        LEFT_ELBOW to LEFT_WRIST,
        RIGHT_SHOULDER to RIGHT_ELBOW,
        RIGHT_ELBOW to RIGHT_WRIST,
        LEFT_HIP to LEFT_KNEE,
        LEFT_KNEE to LEFT_ANKLE,
        RIGHT_HIP to RIGHT_KNEE,
        RIGHT_KNEE to RIGHT_ANKLE,
        NOSE to LEFT_EYE,
        NOSE to RIGHT_EYE,
    )
}

/**
 * Single pose landmark in normalized SCREEN_SPACE_2D coordinates [0..1].
 * Note: `z` is relative MediaPipe model-space offset and is NOT metric world depth.
 */
data class NormalizedLandmark2D(
    val x: Float,
    val y: Float,
    val z: Float = 0f,
    val visibility: Float = 1f,
    val presence: Float = 1f,
) {
    val confidence: Float get() = min(visibility, presence)
}

data class PosePoint(val x: Float, val y: Float)
data class PoseCircle(val centerX: Float, val centerY: Float, val radius: Float, val confidence: Float)
data class PoseSegment(val ax: Float, val ay: Float, val bx: Float, val by: Float, val confidence: Float)
data class PoseRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val centerX: Float get() = (left + right) * 0.5f
    val centerY: Float get() = (top + bottom) * 0.5f
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)

    fun iou(other: PoseRect): Float {
        val il = max(left, other.left)
        val it = max(top, other.top)
        val ir = min(right, other.right)
        val ib = min(bottom, other.bottom)
        val inter = (ir - il).coerceAtLeast(0f) * (ib - it).coerceAtLeast(0f)
        val union = (width * height) + (other.width * other.height) - inter
        return if (union <= 0f) 0f else inter / union
    }
}

data class BodyRegions(
    val head: PoseCircle?,
    val shoulders: PoseSegment?,
    val hips: PoseSegment?,
    val torsoPolygon: List<PosePoint>,
    val limbSegments: List<PoseSegment>,
    val boundingBox: PoseRect,
    val overallConfidence: Float,
    val trackingSpace: TrackingSpace = TrackingSpace.SCREEN_SPACE_2D,
)

enum class InferenceDelegatePreference(val label: String) {
    AUTO("AUTO (GPU→CPU)"),
    CPU("CPU ONLY"),
    GPU("GPU PREFERRED"),
}

enum class PoseEngineStatus(val label: String) {
    IDLE("IDLE"),
    ACTIVE_GPU("LIVE • GPU"),
    ACTIVE_CPU("LIVE • CPU"),
    MODEL_MISSING("MODEL MISSING"),
    UNAVAILABLE("UNAVAILABLE"),
}

data class TrackedPersonPose(
    val trackId: Int,
    val landmarks: List<NormalizedLandmark2D>,
    val regions: BodyRegions,
    val explicitTeam: TeamSide = TeamSide.NONE,
    val hsvTeamHint: TeamSide = TeamSide.NONE,
    val torsoMedianHue: Float? = null,
    val lastSeenMs: Long = 0L,
    val ageFrames: Int = 1,
) {
    /**
     * Transforms raw camera-space landmarks and hitboxes into magnified scoped screen coordinates
     * matching the exact GLSL camera crop `centered = (vTexCoord - 0.5) / uZoom + 0.5`.
     */
    fun magnifiedForZoom(activeZoom: Float): TrackedPersonPose {
        val z = activeZoom.coerceAtLeast(1.0f)
        if (z <= 1.001f) return this
        fun mx(x: Float) = (x - 0.5f) * z + 0.5f
        fun my(y: Float) = (y - 0.5f) * z + 0.5f
        val newLandmarks = landmarks.map { it.copy(x = mx(it.x), y = my(it.y)) }
        val r = regions
        val newRegions = BodyRegions(
            head = r.head?.let { it.copy(centerX = mx(it.centerX), centerY = my(it.centerY), radius = it.radius * z) },
            shoulders = r.shoulders?.let { it.copy(ax = mx(it.ax), ay = my(it.ay), bx = mx(it.bx), by = my(it.by)) },
            hips = r.hips?.let { it.copy(ax = mx(it.ax), ay = my(it.ay), bx = mx(it.bx), by = my(it.by)) },
            torsoPolygon = r.torsoPolygon.map { PosePoint(mx(it.x), my(it.y)) },
            limbSegments = r.limbSegments.map { it.copy(ax = mx(it.ax), ay = my(it.ay), bx = mx(it.bx), by = my(it.by)) },
            boundingBox = PoseRect(
                left = mx(r.boundingBox.left),
                top = my(r.boundingBox.top),
                right = mx(r.boundingBox.right),
                bottom = my(r.boundingBox.bottom),
            ),
            overallConfidence = r.overallConfidence,
            trackingSpace = r.trackingSpace,
        )
        return copy(landmarks = newLandmarks, regions = newRegions)
    }
}

data class PosePipelineSnapshot(
    val status: PoseEngineStatus = PoseEngineStatus.IDLE,
    val activeDelegateLabel: String = "NONE",
    val modelBundled: Boolean = false,
    val modelAssetPath: String = "models/pose_landmarker_lite.task",
    val inferenceTimeMs: Long = 0L,
    val trackedPeople: List<TrackedPersonPose> = emptyList(),
    val trackingSpace: TrackingSpace = TrackingSpace.SCREEN_SPACE_2D,
    val statusDetail: String = "",
)

/**
 * Exponential moving average (EMA) smoother with jump-reset so rapid player movement doesn't lag.
 */
class PoseLandmarkSmoother(
    private val alpha: Float = 0.45f,
    private val jumpResetThreshold: Float = 0.25f,
) {
    fun smooth(
        previous: List<NormalizedLandmark2D>?,
        current: List<NormalizedLandmark2D>,
    ): List<NormalizedLandmark2D> {
        if (previous == null || previous.size != current.size) return current
        return current.mapIndexed { idx, cur ->
            val prev = previous[idx]
            val dist = hypot((cur.x - prev.x).toDouble(), (cur.y - prev.y).toDouble()).toFloat()
            if (dist > jumpResetThreshold) {
                cur
            } else {
                val inv = 1f - alpha
                NormalizedLandmark2D(
                    x = prev.x * inv + cur.x * alpha,
                    y = prev.y * inv + cur.y * alpha,
                    z = prev.z * inv + cur.z * alpha,
                    visibility = prev.visibility * inv + cur.visibility * alpha,
                    presence = prev.presence * inv + cur.presence * alpha,
                )
            }
        }
    }
}

/**
 * Pure-Kotlin estimator building Head, Shoulders, Hips, Torso polygon, Limb segments, and Bounding Box.
 * Strictly SCREEN_SPACE_2D — never claims exact real-world depth or metric hitboxes.
 */
object BodyRegionEstimator {
    fun estimate(
        landmarks: List<NormalizedLandmark2D>,
        config: HitboxConfig = HitboxConfig(),
    ): BodyRegions? {
        if (landmarks.size < PoseLandmarkIndex.LANDMARK_COUNT) return null

        val valid = landmarks.filter { it.confidence >= config.minConfidence * 0.6f }
        if (valid.isEmpty()) return null

        var minX = 1f
        var minY = 1f
        var maxX = 0f
        var maxY = 0f
        for (lm in valid) {
            minX = min(minX, lm.x)
            minY = min(minY, lm.y)
            maxX = max(maxX, lm.x)
            maxY = max(maxY, lm.y)
        }
        val box = PoseRect(minX.coerceIn(0f, 1f), minY.coerceIn(0f, 1f), maxX.coerceIn(0f, 1f), maxY.coerceIn(0f, 1f))

        val ls = landmarks[PoseLandmarkIndex.LEFT_SHOULDER]
        val rs = landmarks[PoseLandmarkIndex.RIGHT_SHOULDER]
        val lh = landmarks[PoseLandmarkIndex.LEFT_HIP]
        val rh = landmarks[PoseLandmarkIndex.RIGHT_HIP]

        val shoulders = if (ls.confidence >= config.minConfidence && rs.confidence >= config.minConfidence) {
            PoseSegment(ls.x, ls.y, rs.x, rs.y, min(ls.confidence, rs.confidence))
        } else null

        val hips = if (lh.confidence >= config.minConfidence && rh.confidence >= config.minConfidence) {
            PoseSegment(lh.x, lh.y, rh.x, rh.y, min(lh.confidence, rh.confidence))
        } else null

        val shoulderWidth = if (shoulders != null) {
            hypot((shoulders.bx - shoulders.ax).toDouble(), (shoulders.by - shoulders.ay).toDouble()).toFloat()
        } else {
            (box.width * 0.45f).coerceAtLeast(0.06f)
        }

        // Head circle from face landmarks 0..10
        val headPts = (PoseLandmarkIndex.NOSE..PoseLandmarkIndex.MOUTH_RIGHT)
            .map { landmarks[it] }
            .filter { it.confidence >= config.minConfidence * 0.8f }
        val head = if (headPts.isNotEmpty()) {
            val hx = headPts.map { it.x }.average().toFloat()
            val hy = headPts.map { it.y }.average().toFloat()
            val hConf = headPts.map { it.confidence }.average().toFloat()
            val radius = (shoulderWidth * 0.42f * config.headRadiusScale).coerceIn(0.025f, 0.22f)
            PoseCircle(hx, hy, radius, hConf)
        } else null

        // Torso quad padded slightly for comfortable mobile AR aiming
        val torsoPoly = if (shoulders != null && hips != null) {
            val pad = config.torsoPadding
            val cx = (ls.x + rs.x + lh.x + rh.x) * 0.25f
            val cy = (ls.y + rs.y + lh.y + rh.y) * 0.25f
            listOf(ls, rs, rh, lh).map { pt ->
                val dx = pt.x - cx
                val dy = pt.y - cy
                val d = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(0.001f)
                PosePoint((pt.x + (dx / d) * pad).coerceIn(0f, 1f), (pt.y + (dy / d) * pad).coerceIn(0f, 1f))
            }
        } else {
            emptyList()
        }

        val limbPairs = listOf(
            PoseLandmarkIndex.LEFT_SHOULDER to PoseLandmarkIndex.LEFT_ELBOW,
            PoseLandmarkIndex.LEFT_ELBOW to PoseLandmarkIndex.LEFT_WRIST,
            PoseLandmarkIndex.RIGHT_SHOULDER to PoseLandmarkIndex.RIGHT_ELBOW,
            PoseLandmarkIndex.RIGHT_ELBOW to PoseLandmarkIndex.RIGHT_WRIST,
            PoseLandmarkIndex.LEFT_HIP to PoseLandmarkIndex.LEFT_KNEE,
            PoseLandmarkIndex.LEFT_KNEE to PoseLandmarkIndex.LEFT_ANKLE,
            PoseLandmarkIndex.RIGHT_HIP to PoseLandmarkIndex.RIGHT_KNEE,
            PoseLandmarkIndex.RIGHT_KNEE to PoseLandmarkIndex.RIGHT_ANKLE,
        )
        val limbs = if (config.includeLimbs) {
            limbPairs.mapNotNull { (aIdx, bIdx) ->
                val a = landmarks[aIdx]
                val b = landmarks[bIdx]
                val conf = min(a.confidence, b.confidence)
                if (conf >= config.minConfidence) PoseSegment(a.x, a.y, b.x, b.y, conf) else null
            }
        } else {
            emptyList()
        }

        val overallConf = valid.map { it.confidence }.average().toFloat()
        return BodyRegions(
            head = head,
            shoulders = shoulders,
            hips = hips,
            torsoPolygon = torsoPoly,
            limbSegments = limbs,
            boundingBox = box,
            overallConfidence = overallConf,
            trackingSpace = TrackingSpace.SCREEN_SPACE_2D,
        )
    }

    fun pointInCircle(px: Float, py: Float, c: PoseCircle): Boolean {
        return hypot((px - c.centerX).toDouble(), (py - c.centerY).toDouble()) <= c.radius
    }

    fun pointInPolygon(px: Float, py: Float, poly: List<PosePoint>): Boolean {
        if (poly.size < 3) return false
        var inside = false
        var j = poly.lastIndex
        for (i in poly.indices) {
            val xi = poly[i].x
            val yi = poly[i].y
            val xj = poly[j].x
            val yj = poly[j].y
            val intersects = ((yi > py) != (yj > py)) &&
                (px < (xj - xi) * (py - yi) / ((yj - yi).takeIf { abs(it) > 1e-6f } ?: 1e-6f) + xi)
            if (intersects) inside = !inside
            j = i
        }
        return inside
    }

    fun pointToSegmentDistance(px: Float, py: Float, s: PoseSegment): Float {
        val dx = s.bx - s.ax
        val dy = s.by - s.ay
        val lenSq = dx * dx + dy * dy
        if (lenSq <= 1e-6f) return hypot((px - s.ax).toDouble(), (py - s.ay).toDouble()).toFloat()
        val t = (((px - s.ax) * dx + (py - s.ay) * dy) / lenSq).coerceIn(0f, 1f)
        val projX = s.ax + t * dx
        val projY = s.ay + t * dy
        return hypot((px - projX).toDouble(), (py - projY).toDouble()).toFloat()
    }
}

/**
 * Multi-person cross-frame tracker with stable IDs and landmark smoothing.
 */
class MultiPersonPoseTracker(
    private val maxTracks: Int = 3,
    private val ttlMs: Long = 450L,
    private val smoother: PoseLandmarkSmoother = PoseLandmarkSmoother(),
) {
    private var nextTrackId = 1
    private val tracks = mutableMapOf<Int, TrackedPersonPose>()

    fun update(
        detections: List<Pair<List<NormalizedLandmark2D>, TeamSide>>,
        nowMs: Long,
        config: HitboxConfig = HitboxConfig(),
        hsvHints: List<Pair<TeamSide, Float?>> = emptyList(),
    ): List<TrackedPersonPose> {
        tracks.entries.removeAll { (_, t) -> nowMs - t.lastSeenMs > ttlMs }

        val matchedIds = mutableSetOf<Int>()
        val result = mutableListOf<TrackedPersonPose>()

        detections.take(maxTracks).forEachIndexed { idx, (rawLandmarks, explicitTeam) ->
            val rawRegions = BodyRegionEstimator.estimate(rawLandmarks, config) ?: return@forEachIndexed
            val candidate = tracks.values
                .filter { it.trackId !in matchedIds }
                .maxByOrNull { it.regions.boundingBox.iou(rawRegions.boundingBox) }
            val iou = candidate?.regions?.boundingBox?.iou(rawRegions.boundingBox) ?: 0f

            val useExisting = candidate != null && iou >= 0.2f
            val id = if (useExisting) candidate!!.trackId else nextTrackId++
            if (useExisting) matchedIds += id

            val smoothed = smoother.smooth(if (useExisting) candidate?.landmarks else null, rawLandmarks)
            val regions = BodyRegionEstimator.estimate(smoothed, config) ?: rawRegions
            val hintPair = hsvHints.getOrNull(idx)
            val tracked = TrackedPersonPose(
                trackId = id,
                landmarks = smoothed,
                regions = regions,
                explicitTeam = if (explicitTeam != TeamSide.NONE) explicitTeam else (if (useExisting) candidate!!.explicitTeam else TeamSide.NONE),
                hsvTeamHint = hintPair?.first ?: TeamSide.NONE,
                torsoMedianHue = hintPair?.second,
                lastSeenMs = nowMs,
                ageFrames = if (useExisting) candidate!!.ageFrames + 1 else 1,
            )
            tracks[id] = tracked
            result += tracked
        }
        return result
    }

    fun assignExplicitTeam(trackId: Int, team: TeamSide) {
        tracks[trackId]?.let { tracks[trackId] = it.copy(explicitTeam = team) }
    }

    fun clear() {
        tracks.clear()
        nextTrackId = 1
    }
}

/**
 * Secondary HSV torso-color heuristic (lighting/saturation gated).
 * Rejects grey/black/white/overexposed clothing instead of guessing from raw RGB.
 */
object TorsoColorClassifier {
    fun rgbToHsv(r: Int, g: Int, b: Int): Triple<Float, Float, Float> {
        val rf = (r and 0xFF) / 255f
        val gf = (g and 0xFF) / 255f
        val bf = (b and 0xFF) / 255f
        val cMax = max(rf, max(gf, bf))
        val cMin = min(rf, min(gf, bf))
        val delta = cMax - cMin

        val hue = when {
            delta < 1e-4f -> 0f
            cMax == rf -> 60f * (((gf - bf) / delta) % 6f)
            cMax == gf -> 60f * (((bf - rf) / delta) + 2f)
            else -> 60f * (((rf - gf) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }

        val sat = if (cMax < 1e-4f) 0f else delta / cMax
        return Triple(hue, sat, cMax)
    }

    fun classifySamples(argbSamples: IntArray): Pair<TeamSide, Float?> {
        if (argbSamples.isEmpty()) return TeamSide.NONE to null
        var redVotes = 0
        var blueVotes = 0
        val validHues = mutableListOf<Float>()

        for (pixel in argbSamples) {
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            val (h, s, v) = rgbToHsv(r, g, b)
            // Require clear saturation and non-extreme brightness to reduce false positives.
            if (s < 0.35f || v < 0.22f || v > 0.96f) continue
            validHues += h
            when {
                h <= 22f || h >= 338f -> redVotes += 1
                h in 195f..255f -> blueVotes += 1
            }
        }
        if (validHues.isEmpty()) return TeamSide.NONE to null
        val medianHue = validHues.sorted()[validHues.size / 2]
        val minVotes = (argbSamples.size * 0.30f).toInt().coerceAtLeast(1)
        val side = when {
            redVotes >= minVotes && redVotes > blueVotes -> TeamSide.RED
            blueVotes >= minVotes && blueVotes > redVotes -> TeamSide.BLUE
            else -> TeamSide.NONE
        }
        return side to medianHue
    }
}

/**
 * 9-step screen-space combat hit registration resolver.
 */
class CombatHitResolver(
    private var eventSeq: Long = 0L,
) {
    fun resolveShot(
        crosshairX: Float,
        crosshairY: Float,
        trackedPeople: List<TrackedPersonPose>,
        weaponStats: WeaponStats,
        shooterId: String,
        shooterTeam: TeamSide,
        friendlyFireEnabled: Boolean,
        config: HitboxConfig,
        nowMs: Long,
    ): CombatHitEvent {
        eventSeq += 1L

        // Check closest/highest-priority hit across tracked people: HEAD > TORSO > LIMB
        var bestPerson: TrackedPersonPose? = null
        var bestZone = CombatHitZone.MISS
        var bestConf = 0f

        for (person in trackedPeople) {
            val r = person.regions
            val head = r.head
            if (head != null && head.confidence >= config.minConfidence && BodyRegionEstimator.pointInCircle(crosshairX, crosshairY, head)) {
                bestPerson = person
                bestZone = CombatHitZone.HEAD
                bestConf = head.confidence
                break
            }
            if (r.torsoPolygon.isNotEmpty() && r.overallConfidence >= config.minConfidence &&
                BodyRegionEstimator.pointInPolygon(crosshairX, crosshairY, r.torsoPolygon)
            ) {
                if (bestZone == CombatHitZone.MISS || bestZone == CombatHitZone.LIMB) {
                    bestPerson = person
                    bestZone = CombatHitZone.TORSO
                    bestConf = r.overallConfidence
                }
            }
            if (config.includeLimbs && bestZone == CombatHitZone.MISS) {
                val limbHit = r.limbSegments.firstOrNull { seg ->
                    seg.confidence >= config.minConfidence &&
                        BodyRegionEstimator.pointToSegmentDistance(crosshairX, crosshairY, seg) <= config.limbRadius
                }
                if (limbHit != null) {
                    bestPerson = person
                    bestZone = CombatHitZone.LIMB
                    bestConf = limbHit.confidence
                }
            }
        }

        if (bestPerson == null || bestZone == CombatHitZone.MISS) {
            return CombatHitEvent(
                eventId = eventSeq,
                timestampMs = nowMs,
                shooterId = shooterId,
                shooterTeam = shooterTeam,
                targetTrackId = null,
                targetTeam = TeamSide.NONE,
                teamDecisionSource = com.promyth74.armax.core.game.TeamDecisionSource.UNASSIGNED,
                hitZone = CombatHitZone.MISS,
                isCrit = false,
                damage = 0,
                blockedByFriendlyFire = false,
                crosshairX = crosshairX,
                crosshairY = crosshairY,
                confidence = 0f,
                trackingSpace = TrackingSpace.SCREEN_SPACE_2D,
            )
        }

        val multiplier = if (bestZone == CombatHitZone.HEAD) weaponStats.headshotMultiplier else bestZone.defaultMultiplier
        val teamDecision = TeamHitPolicy.evaluate(
            shooterTeam = shooterTeam,
            explicitTargetTeam = bestPerson.explicitTeam,
            hsvColorHint = bestPerson.hsvTeamHint,
            friendlyFireEnabled = friendlyFireEnabled,
            allowColorHeuristicFallback = config.useColorHeuristicFallback,
        )
        val finalDamage = if (teamDecision.friendlyFireBlocked) 0 else (weaponStats.damage * multiplier).roundToInt().coerceAtLeast(1)

        return CombatHitEvent(
            eventId = eventSeq,
            timestampMs = nowMs,
            shooterId = shooterId,
            shooterTeam = shooterTeam,
            targetTrackId = bestPerson.trackId,
            targetTeam = teamDecision.effectiveTeam,
            teamDecisionSource = teamDecision.source,
            hitZone = bestZone,
            isCrit = bestZone.isCrit,
            damage = finalDamage,
            blockedByFriendlyFire = teamDecision.friendlyFireBlocked,
            crosshairX = crosshairX,
            crosshairY = crosshairY,
            confidence = bestConf,
            trackingSpace = TrackingSpace.SCREEN_SPACE_2D,
        )
    }
}
