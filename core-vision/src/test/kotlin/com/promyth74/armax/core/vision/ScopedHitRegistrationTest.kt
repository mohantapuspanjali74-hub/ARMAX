package com.promyth74.armax.core.vision

import com.promyth74.armax.core.game.CombatHitZone
import com.promyth74.armax.core.game.HitboxConfig
import com.promyth74.armax.core.game.TeamSide
import com.promyth74.armax.core.game.WeaponCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScopedHitRegistrationTest {

    private fun buildCenteredPerson(headCenterX: Float = 0.50f, headCenterY: Float = 0.50f, headRadius: Float = 0.025f): TrackedPersonPose {
        val landmarks = List(PoseLandmarkIndex.LANDMARK_COUNT) { idx ->
            when (idx) {
                PoseLandmarkIndex.NOSE -> NormalizedLandmark2D(headCenterX, headCenterY, visibility = 0.99f, presence = 0.99f)
                PoseLandmarkIndex.LEFT_SHOULDER -> NormalizedLandmark2D(headCenterX - 0.05f, headCenterY + 0.07f, visibility = 0.95f, presence = 0.95f)
                PoseLandmarkIndex.RIGHT_SHOULDER -> NormalizedLandmark2D(headCenterX + 0.05f, headCenterY + 0.07f, visibility = 0.95f, presence = 0.95f)
                PoseLandmarkIndex.LEFT_HIP -> NormalizedLandmark2D(headCenterX - 0.04f, headCenterY + 0.22f, visibility = 0.95f, presence = 0.95f)
                PoseLandmarkIndex.RIGHT_HIP -> NormalizedLandmark2D(headCenterX + 0.04f, headCenterY + 0.22f, visibility = 0.95f, presence = 0.95f)
                else -> NormalizedLandmark2D(headCenterX, headCenterY + 0.1f, visibility = 0.1f, presence = 0.1f)
            }
        }
        val regions = BodyRegions(
            head = PoseCircle(headCenterX, headCenterY, headRadius, 0.98f),
            shoulders = PoseSegment(headCenterX - 0.05f, headCenterY + 0.07f, headCenterX + 0.05f, headCenterY + 0.07f, 0.95f),
            hips = PoseSegment(headCenterX - 0.04f, headCenterY + 0.22f, headCenterX + 0.04f, headCenterY + 0.22f, 0.95f),
            torsoPolygon = listOf(
                PosePoint(headCenterX - 0.05f, headCenterY + 0.07f),
                PosePoint(headCenterX + 0.05f, headCenterY + 0.07f),
                PosePoint(headCenterX + 0.04f, headCenterY + 0.22f),
                PosePoint(headCenterX - 0.04f, headCenterY + 0.22f),
            ),
            limbSegments = emptyList(),
            boundingBox = PoseRect(headCenterX - 0.06f, headCenterY - headRadius, headCenterX + 0.06f, headCenterY + 0.24f),
            overallConfidence = 0.96f,
        )
        return TrackedPersonPose(
            trackId = 1,
            landmarks = landmarks,
            regions = regions,
            explicitTeam = TeamSide.BLUE,
        )
    }

    @Test
    fun scopedMagnificationPreservesCenterHeadshotAndScalesOffCenterTarget() {
        val resolver = CombatHitResolver()
        val sniperStats = WeaponCatalog.weaponById("sn_awm").baseStats
        val cfg = HitboxConfig(minConfidence = 0.45f)

        // 1) Centered head stays locked at (0.5, 0.5) at 10x zoom and registers HEADSHOT
        val centered = buildCenteredPerson(headCenterX = 0.50f, headCenterY = 0.50f, headRadius = 0.015f)
        val zoomed10x = centered.magnifiedForZoom(10.0f)
        assertEquals(0.50f, zoomed10x.regions.head!!.centerX, 1e-4f)
        assertEquals(0.15f, zoomed10x.regions.head!!.radius, 1e-4f)

        val headshot = resolver.resolveShot(
            crosshairX = 0.50f,
            crosshairY = 0.50f,
            trackedPeople = listOf(zoomed10x),
            weaponStats = sniperStats,
            shooterId = "local",
            shooterTeam = TeamSide.RED,
            friendlyFireEnabled = false,
            config = cfg,
            nowMs = 1000L,
        )
        assertEquals(CombatHitZone.HEAD, headshot.hitZone)
        assertTrue(headshot.isCrit)

        // 2) Off-center target at raw (0.54, 0.50): at 1x zoom crosshair (0.50, 0.50) hits near edge/miss;
        //    at 4x zoom it magnifies away from center to (0.66, 0.50) so a center shot MUST miss cleanly!
        val offCenter = buildCenteredPerson(headCenterX = 0.54f, headCenterY = 0.50f, headRadius = 0.020f)
        val zoomed4x = offCenter.magnifiedForZoom(4.0f)
        assertEquals(0.66f, zoomed4x.regions.head!!.centerX, 1e-4f)

        val miss = resolver.resolveShot(
            crosshairX = 0.50f,
            crosshairY = 0.50f,
            trackedPeople = listOf(zoomed4x),
            weaponStats = sniperStats,
            shooterId = "local",
            shooterTeam = TeamSide.RED,
            friendlyFireEnabled = false,
            config = cfg,
            nowMs = 1100L,
        )
        assertEquals(CombatHitZone.MISS, miss.hitZone)
    }
}
