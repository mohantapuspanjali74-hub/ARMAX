package com.promyth74.armax.core.render

import com.promyth74.armax.core.common.QualityProfile
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class ParticleKind {
    MUZZLE_SPARK,
    ENERGY_PROJECTILE,
    IMPACT_SPARK,
    SMOKE,
    EXPLOSION,
    MOTION_TRAIL,
}

/**
 * Pooled mutable particle slot (normalized screen-space 0..1 coordinates for 2.5D HUD/FX pass).
 * Zero per-frame allocations inside [ParticleSystemEngine.step].
 */
data class ParticleSlot(
    var active: Boolean = false,
    var kind: ParticleKind = ParticleKind.MUZZLE_SPARK,
    var x: Float = 0f,
    var y: Float = 0f,
    var prevX: Float = 0f,
    var prevY: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var ageSec: Float = 0f,
    var lifeSec: Float = 0.2f,
    var sizePx: Float = 4f,
    var endSizePx: Float = 1f,
    var argbColor: Long = 0xFFFFFFFFL,
    var gravityY: Float = 0f,
    var drag: Float = 2.0f,
) {
    val progress: Float get() = if (lifeSec <= 0f) 1f else (ageSec / lifeSec).coerceIn(0f, 1f)
    val alpha: Float get() = (1f - progress).coerceIn(0f, 1f)
    val currentSizePx: Float get() = sizePx + (endSizePx - sizePx) * progress
}

/**
 * Allocation-free pooled particle & energy projectile engine.
 * Strictly capped by [QualityProfile.maxParticles] so OPPO F11 stays smooth.
 */
class ParticleSystemEngine(
    initialMaxParticles: Int = QualityProfile.BALANCED.maxParticles,
    private val random: Random = Random(74L),
) {
    private var maxActive: Int = initialMaxParticles.coerceIn(4, 128)
    private val pool: Array<ParticleSlot> = Array(128) { ParticleSlot() }
    private var cursor: Int = 0

    val capacity: Int get() = maxActive

    val activeCount: Int
        get() {
            var count = 0
            for (slot in pool) if (slot.active) count++
            return count
        }

    fun applyQualityProfile(profile: QualityProfile) {
        maxActive = profile.maxParticles.coerceIn(4, pool.size)
        trimToBudget()
    }

    fun activeParticles(): List<ParticleSlot> = pool.filter { it.active }

    fun clear() {
        for (slot in pool) slot.active = false
        cursor = 0
    }

    private fun trimToBudget() {
        var count = 0
        for (slot in pool) {
            if (slot.active) {
                count++
                if (count > maxActive) slot.active = false
            }
        }
    }

    private fun allocate(): ParticleSlot {
        val current = activeCount
        if (current < maxActive) {
            for (attempt in pool.indices) {
                val idx = (cursor + attempt) % pool.size
                if (!pool[idx].active) {
                    cursor = (idx + 1) % pool.size
                    return pool[idx]
                }
            }
        }
        // Recycle oldest slot within pool when at budget
        var oldestIdx = 0
        var oldestAge = -1f
        for (i in pool.indices) {
            if (pool[i].active && pool[i].ageSec > oldestAge) {
                oldestAge = pool[i].ageSec
                oldestIdx = i
            }
        }
        cursor = (oldestIdx + 1) % pool.size
        return pool[oldestIdx]
    }

    private fun spawn(
        kind: ParticleKind,
        x: Float,
        y: Float,
        vx: Float,
        vy: Float,
        lifeSec: Float,
        sizePx: Float,
        endSizePx: Float,
        argbColor: Long,
        gravityY: Float = 0f,
        drag: Float = 2.0f,
    ) {
        val p = allocate()
        p.active = true
        p.kind = kind
        p.x = x
        p.y = y
        p.prevX = x
        p.prevY = y
        p.vx = vx
        p.vy = vy
        p.ageSec = 0f
        p.lifeSec = lifeSec.coerceAtLeast(0.04f)
        p.sizePx = sizePx
        p.endSizePx = endSizePx
        p.argbColor = argbColor
        p.gravityY = gravityY
        p.drag = drag
    }

    fun spawnShot(
        muzzleX: Float,
        muzzleY: Float,
        targetX: Float = 0.5f,
        targetY: Float = 0.5f,
        reducedFlash: Boolean = false,
        projectileColor: Long = 0xFF2CE6D6L,
    ) {
        // Fast energy projectile tracer traveling from muzzle toward reticle
        val dx = targetX - muzzleX
        val dy = targetY - muzzleY
        val flightSec = 0.14f
        spawn(
            kind = ParticleKind.ENERGY_PROJECTILE,
            x = muzzleX,
            y = muzzleY,
            vx = dx / flightSec,
            vy = dy / flightSec,
            lifeSec = flightSec,
            sizePx = if (reducedFlash) 5f else 8f,
            endSizePx = 3f,
            argbColor = projectileColor,
            gravityY = 0f,
            drag = 0.2f,
        )

        // Motion trail echo behind projectile
        spawn(
            kind = ParticleKind.MOTION_TRAIL,
            x = muzzleX,
            y = muzzleY,
            vx = dx / (flightSec * 1.15f),
            vy = dy / (flightSec * 1.15f),
            lifeSec = 0.18f,
            sizePx = 4f,
            endSizePx = 1f,
            argbColor = 0xFFF5B942L,
            gravityY = 0f,
            drag = 0.5f,
        )

        val sparkCount = (maxActive / 8).coerceIn(2, if (reducedFlash) 3 else 7)
        for (i in 0 until sparkCount) {
            val angle = (-PI * 0.85) + random.nextFloat() * (PI * 0.70)
            val speed = 0.18f + random.nextFloat() * 0.42f
            spawn(
                kind = ParticleKind.MUZZLE_SPARK,
                x = muzzleX,
                y = muzzleY,
                vx = cos(angle).toFloat() * speed,
                vy = sin(angle).toFloat() * speed,
                lifeSec = 0.12f + random.nextFloat() * 0.14f,
                sizePx = 5f + random.nextFloat() * 3f,
                endSizePx = 1f,
                argbColor = if (i % 2 == 0) 0xFFF5B942L else 0xFFFFFFFFL,
                gravityY = 0.55f,
                drag = 3.2f,
            )
        }
    }

    fun spawnHit(x: Float = 0.5f, y: Float = 0.5f, isCrit: Boolean = false) {
        val sparks = (maxActive / 6).coerceIn(3, if (isCrit) 12 else 8)
        for (i in 0 until sparks) {
            val angle = random.nextFloat() * (2.0 * PI).toFloat()
            val speed = (if (isCrit) 0.25f else 0.16f) + random.nextFloat() * 0.36f
            spawn(
                kind = ParticleKind.IMPACT_SPARK,
                x = x,
                y = y,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed,
                lifeSec = 0.18f + random.nextFloat() * 0.22f,
                sizePx = if (isCrit) 6.5f else 4.5f,
                endSizePx = 1f,
                argbColor = if (isCrit) 0xFFF5B942L else 0xFFFF3B47L,
                gravityY = 0.65f,
                drag = 2.8f,
            )
        }
        val smokeCount = (maxActive / 18).coerceIn(1, 3)
        repeat(smokeCount) {
            spawn(
                kind = ParticleKind.SMOKE,
                x = x + (random.nextFloat() - 0.5f) * 0.02f,
                y = y + (random.nextFloat() - 0.5f) * 0.02f,
                vx = (random.nextFloat() - 0.5f) * 0.06f,
                vy = -0.05f - random.nextFloat() * 0.05f,
                lifeSec = 0.45f + random.nextFloat() * 0.3f,
                sizePx = 14f,
                endSizePx = 42f,
                argbColor = 0xFF9AA3B5L,
                gravityY = -0.04f,
                drag = 1.4f,
            )
        }
    }

    fun spawnElimination(x: Float = 0.5f, y: Float = 0.48f) {
        // Expanding shockwave ring
        spawn(
            kind = ParticleKind.EXPLOSION,
            x = x,
            y = y,
            vx = 0f,
            vy = 0f,
            lifeSec = 0.45f,
            sizePx = 16f,
            endSizePx = 135f,
            argbColor = 0xFFFF3B47L,
            gravityY = 0f,
            drag = 0f,
        )
        spawnHit(x, y, isCrit = true)
    }

    fun step(dtSeconds: Float) {
        val dt = dtSeconds.coerceIn(0f, 0.05f)
        for (p in pool) {
            if (!p.active) continue
            p.ageSec += dt
            if (p.ageSec >= p.lifeSec) {
                p.active = false
                continue
            }
            p.prevX = p.x
            p.prevY = p.y
            val damping = (1f - p.drag * dt).coerceIn(0f, 1f)
            p.vx *= damping
            p.vy = (p.vy + p.gravityY * dt) * damping
            p.x += p.vx * dt
            p.y += p.vy * dt
        }
    }
}
