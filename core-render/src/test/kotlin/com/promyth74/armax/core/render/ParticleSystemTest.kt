package com.promyth74.armax.core.render

import com.promyth74.armax.core.common.QualityProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ParticleSystemTest {

    @Test
    fun `respects quality profile particle budget strictly`() {
        val engine = ParticleSystemEngine(QualityProfile.LOW.maxParticles)
        assertEquals(QualityProfile.LOW.maxParticles, engine.capacity)

        // Spam several explosions and shots well past LOW cap (16)
        repeat(5) {
            engine.spawnShot(0.7f, 0.8f, 0.5f, 0.5f)
            engine.spawnElimination(0.5f, 0.5f)
        }
        assertTrue(
            "Active count ${engine.activeCount} must not exceed LOW cap ${QualityProfile.LOW.maxParticles}",
            engine.activeCount <= QualityProfile.LOW.maxParticles,
        )

        engine.applyQualityProfile(QualityProfile.HIGH)
        assertEquals(QualityProfile.HIGH.maxParticles, engine.capacity)
    }

    @Test
    fun `steps energy projectile and expires particles cleanly`() {
        val engine = ParticleSystemEngine(QualityProfile.BALANCED.maxParticles)
        engine.spawnShot(muzzleX = 0.7f, muzzleY = 0.8f, targetX = 0.5f, targetY = 0.5f)
        val initial = engine.activeParticles().first { it.kind == ParticleKind.ENERGY_PROJECTILE }
        val startX = initial.x

        engine.step(0.05f)
        val after = engine.activeParticles().firstOrNull { it.kind == ParticleKind.ENERGY_PROJECTILE }
        assertTrue("Projectile should move toward reticle", after != null && after.x < startX)

        // Advance past maximum particle lifetime
        repeat(30) { engine.step(0.05f) }
        assertEquals(0, engine.activeCount)
    }

    @Test
    fun `crit hit spawns explosion shockwave on elimination`() {
        val engine = ParticleSystemEngine(QualityProfile.HIGH.maxParticles)
        engine.spawnElimination(0.5f, 0.48f)
        assertTrue(engine.activeParticles().any { it.kind == ParticleKind.EXPLOSION })
        assertTrue(engine.activeParticles().any { it.kind == ParticleKind.IMPACT_SPARK })
        assertTrue(engine.activeParticles().any { it.kind == ParticleKind.SMOKE })
    }
}
