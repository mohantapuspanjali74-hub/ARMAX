package com.promyth74.armax.core.vision

import com.promyth74.armax.core.common.TrackingSpace
import com.promyth74.armax.core.game.CombatHitZone
import com.promyth74.armax.core.game.HitboxConfig
import com.promyth74.armax.core.game.TeamSide
import com.promyth74.armax.core.game.WeaponStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PoseCombatSystemTest {

    private fun syntheticStandingPose(offsetX: Float = 0f, conf: Float = 0.92f): List<NormalizedLandmark2D> {
        val list = MutableList(PoseLandmarkIndex.LANDMARK_COUNT) {
            NormalizedLandmark2D(0.5f + offsetX, 0.5f, 0f, conf, conf)
        }
        // Head 0..10 centered around (0.5, 0.25)
        for (i in 0..10) list[i] = NormalizedLandmark2D(0.5f + offsetX, 0.25f, 0f, conf, conf)
        // Shoulders & hips
        list[PoseLandmarkIndex.LEFT_SHOULDER] = NormalizedLandmark2D(0.42f + offsetX, 0.36f, 0f, conf, conf)
        list[PoseLandmarkIndex.RIGHT_SHOULDER] = NormalizedLandmark2D(0.58f + offsetX, 0.36f, 0f, conf, conf)
        list[PoseLandmarkIndex.LEFT_HIP] = NormalizedLandmark2D(0.44f + offsetX, 0.62f, 0f, conf, conf)
        list[PoseLandmarkIndex.RIGHT_HIP] = NormalizedLandmark2D(0.56f + offsetX, 0.62f, 0f, conf, conf)
        // Left arm extended out
        list[PoseLandmarkIndex.LEFT_ELBOW] = NormalizedLandmark2D(0.32f + offsetX, 0.42f, 0f, conf, conf)
        list[PoseLandmarkIndex.LEFT_WRIST] = NormalizedLandmark2D(0.24f + offsetX, 0.42f, 0f, conf, conf)
        // Legs
        list[PoseLandmarkIndex.LEFT_KNEE] = NormalizedLandmark2D(0.44f + offsetX, 0.78f, 0f, conf, conf)
        list[PoseLandmarkIndex.LEFT_ANKLE] = NormalizedLandmark2D(0.44f + offsetX, 0.92f, 0f, conf, conf)
        list[PoseLandmarkIndex.RIGHT_KNEE] = NormalizedLandmark2D(0.56f + offsetX, 0.78f, 0f, conf, conf)
        list[PoseLandmarkIndex.RIGHT_ANKLE] = NormalizedLandmark2D(0.56f + offsetX, 0.92f, 0f, conf, conf)
        return list
    }

    @Test
    fun `hit resolver classifies headshot body limb miss and confidence`() {
        val tracker = MultiPersonPoseTracker(maxTracks = 2)
        val cfg = HitboxConfig(minConfidence = 0.5f, includeLimbs = true)
        val tracked = tracker.update(
            detections = listOf(syntheticStandingPose() to TeamSide.BLUE),
            nowMs = 1000L,
            config = cfg,
        )
        val stats = WeaponStats(40, 600, 30, 2.0f, 0.4f, 2.0f, 200, 80, headshotMultiplier = 2.0f)
        val resolver = CombatHitResolver()

        val head = resolver.resolveShot(0.5f, 0.25f, tracked, stats, "p1", TeamSide.RED, false, cfg, 1001L)
        assertEquals(CombatHitZone.HEAD, head.hitZone)
        assertTrue(head.isCrit)
        assertEquals(80, head.damage)
        assertEquals(TrackingSpace.SCREEN_SPACE_2D, head.trackingSpace)
        assertFalse(head.trackingSpace.isMetricWorldSpace)

        val body = resolver.resolveShot(0.5f, 0.48f, tracked, stats, "p1", TeamSide.RED, false, cfg, 1002L)
        assertEquals(CombatHitZone.TORSO, body.hitZone)
        assertEquals(40, body.damage)

        val limb = resolver.resolveShot(0.28f, 0.42f, tracked, stats, "p1", TeamSide.RED, false, cfg, 1003L)
        assertEquals(CombatHitZone.LIMB, limb.hitZone)
        assertEquals(30, limb.damage)

        val miss = resolver.resolveShot(0.05f, 0.05f, tracked, stats, "p1", TeamSide.RED, false, cfg, 1004L)
        assertEquals(CombatHitZone.MISS, miss.hitZone)
        assertEquals(0, miss.damage)

        // Low-confidence pose must miss cleanly
        val lowConf = tracker.update(
            detections = listOf(syntheticStandingPose(conf = 0.2f) to TeamSide.BLUE),
            nowMs = 1100L,
            config = cfg,
        )
        val rejected = resolver.resolveShot(0.5f, 0.25f, lowConf, stats, "p1", TeamSide.RED, false, cfg, 1101L)
        assertEquals(CombatHitZone.MISS, rejected.hitZone)
    }

    @Test
    fun `multi-person tracker preserves track IDs and smooths landmarks`() {
        val tracker = MultiPersonPoseTracker(maxTracks = 3, ttlMs = 500L)
        val f1 = tracker.update(
            listOf(
                syntheticStandingPose(offsetX = -0.2f) to TeamSide.RED,
                syntheticStandingPose(offsetX = 0.2f) to TeamSide.BLUE,
            ),
            nowMs = 1000L,
        )
        assertEquals(2, f1.size)
        val ids1 = f1.map { it.trackId }.toSet()

        val f2 = tracker.update(
            listOf(
                syntheticStandingPose(offsetX = -0.19f) to TeamSide.RED,
                syntheticStandingPose(offsetX = 0.21f) to TeamSide.BLUE,
            ),
            nowMs = 1050L,
        )
        assertEquals(ids1, f2.map { it.trackId }.toSet())
        assertTrue(f2.all { it.ageFrames == 2 })
    }

    @Test
    fun `hsv classifier detects vivid red and blue and rejects grey dark shirts`() {
        val redShirt = IntArray(20) { 0xFFD92626.toInt() }
        assertEquals(TeamSide.RED, TorsoColorClassifier.classifySamples(redShirt).first)

        val blueShirt = IntArray(20) { 0xFF1F6FEB.toInt() }
        assertEquals(TeamSide.BLUE, TorsoColorClassifier.classifySamples(blueShirt).first)

        val darkGrey = IntArray(20) { 0xFF2B2D30.toInt() }
        assertEquals(TeamSide.NONE, TorsoColorClassifier.classifySamples(darkGrey).first)
    }
}
