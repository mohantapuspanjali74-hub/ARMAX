package com.promyth74.armax.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class SfxCue {
    FIRE_RIFLE,
    FIRE_SMG,
    FIRE_PISTOL,
    FIRE_SHOTGUN,
    FIRE_SNIPER,
    FIRE_LAUNCHER,
    FIRE_ENERGY,
    FIRE_PLASMA,
    FIRE_LASER,
    FIRE_RAIL,
    FIRE_HEAVY,
    RELOAD,
    WEAPON_SWITCH,
    DRY_FIRE,
    HIT_MARKER,
    HEADSHOT_PING,
    TAG_ELIMINATED,
    HEAL_COMPLETE,
    SCOPE_IN,
    SCOPE_OUT,
    SCOPE_ZOOM_TICK,
    UI_TAP,
}

interface ArmaxAudioEngine {
    fun playSfx(cue: SfxCue, volume: Float = 1.0f, pitchScale: Float = 1.0f)
    fun release()
}

/**
 * 100% offline procedural PCM sound engine for ARMAX.
 * Synthesizes crisp distinct effects for every weapon category, reload, switch, dry-fire, hit, and kill
 * with zero external audio files or quarantined packs. Safe on both OPPO F11 and iQOO Z10x.
 */
class ProceduralSoundPoolEngine(
    private val sampleRate: Int = 22_050,
) : ArmaxAudioEngine {
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "armax-sfx").apply { isDaemon = true }
    }
    private val cache = mutableMapOf<SfxCue, ShortArray>()

    @Volatile
    private var released = false

    override fun playSfx(cue: SfxCue, volume: Float, pitchScale: Float) {
        if (released || volume <= 0.01f) return
        val clampedVol = volume.coerceIn(0f, 1f)
        val clampedPitch = pitchScale.coerceIn(0.6f, 1.5f)
        runCatching {
            executor.execute {
                if (released) return@execute
                val pcm = synchronized(cache) {
                    cache.getOrPut(cue) { synthesize(cue, sampleRate) }
                }
                playPcm(pcm, clampedVol, (sampleRate * clampedPitch).toInt())
            }
        }
    }

    private fun playPcm(pcm: ShortArray, volume: Float, rate: Int) {
        runCatching {
            val bytesLen = pcm.size * 2
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(rate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(bytesLen.coerceAtLeast(1024))
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.setVolume(volume)
            track.play()
            val sleepMs = ((pcm.size * 1000L) / rate).coerceIn(20L, 450L) + 15L
            Thread.sleep(sleepMs)
            track.release()
        }
    }

    override fun release() {
        released = true
        runCatching { executor.shutdownNow() }
        synchronized(cache) { cache.clear() }
    }

    companion object {
        fun synthesize(cue: SfxCue, sr: Int = 22_050): ShortArray {
            val rng = Random(cue.ordinal * 741 + 17)
            val durSec = when (cue) {
                SfxCue.FIRE_SHOTGUN, SfxCue.FIRE_SNIPER, SfxCue.FIRE_LAUNCHER, SfxCue.FIRE_RAIL -> 0.24f
                SfxCue.RELOAD, SfxCue.TAG_ELIMINATED -> 0.22f
                SfxCue.FIRE_RIFLE, SfxCue.FIRE_HEAVY, SfxCue.FIRE_PLASMA -> 0.14f
                SfxCue.FIRE_SMG, SfxCue.FIRE_PISTOL, SfxCue.FIRE_ENERGY, SfxCue.FIRE_LASER -> 0.10f
                SfxCue.SCOPE_IN, SfxCue.SCOPE_OUT -> 0.09f
                SfxCue.SCOPE_ZOOM_TICK -> 0.05f
                else -> 0.08f
            }
            val len = (durSec * sr).toInt().coerceAtLeast(128)
            val out = ShortArray(len)
            for (i in 0 until len) {
                val t = i.toFloat() / sr
                val noise = (rng.nextFloat() * 2f - 1f)
                val sample = when (cue) {
                    SfxCue.FIRE_RIFLE -> (noise * 0.65f + sin(2f * PI.toFloat() * (190f - 110f * t) * t) * 0.45f) * exp(-28f * t)
                    SfxCue.FIRE_SMG -> (noise * 0.55f + sin(2f * PI.toFloat() * (320f - 160f * t) * t) * 0.40f) * exp(-42f * t)
                    SfxCue.FIRE_PISTOL -> (noise * 0.50f + sin(2f * PI.toFloat() * (250f - 140f * t) * t) * 0.55f) * exp(-36f * t)
                    SfxCue.FIRE_SHOTGUN -> (noise * 0.85f + sin(2f * PI.toFloat() * (105f - 65f * t) * t) * 0.70f) * exp(-14f * t)
                    SfxCue.FIRE_SNIPER -> (noise * 0.78f + sin(2f * PI.toFloat() * (145f - 95f * t) * t) * 0.65f) * exp(-15f * t)
                    SfxCue.FIRE_LAUNCHER -> (noise * 0.70f + sin(2f * PI.toFloat() * (72f + 35f * t) * t) * 0.60f) * exp(-9f * t)
                    SfxCue.FIRE_ENERGY -> sin(2f * PI.toFloat() * (880f - 520f * t) * t) * exp(-30f * t) * 0.75f
                    SfxCue.FIRE_PLASMA -> (sin(2f * PI.toFloat() * (460f - 280f * t) * t) * 0.6f + noise * 0.25f) * exp(-20f * t)
                    SfxCue.FIRE_LASER -> (sin(2f * PI.toFloat() * (1380f - 640f * t) * t) * 0.55f + sin(2f * PI.toFloat() * 720f * t) * 0.2f) * exp(-32f * t)
                    SfxCue.FIRE_RAIL -> (sin(2f * PI.toFloat() * (1600f - 1250f * t) * t) * 0.55f + noise * 0.45f) * exp(-18f * t)
                    SfxCue.FIRE_HEAVY -> (noise * 0.55f + sin(2f * PI.toFloat() * (130f - 70f * t) * t) * 0.70f) * exp(-22f * t)
                    SfxCue.RELOAD -> {
                        val c1 = if (t < 0.05f) sin(2f * PI.toFloat() * 520f * t) * exp(-60f * t) else 0f
                        val c2 = if (t > 0.11f) sin(2f * PI.toFloat() * 780f * (t - 0.11f)) * exp(-55f * (t - 0.11f)) else 0f
                        (c1 + c2) * 0.7f
                    }
                    SfxCue.WEAPON_SWITCH -> (sin(2f * PI.toFloat() * (340f + 260f * t) * t) * 0.45f + noise * 0.15f) * exp(-40f * t)
                    SfxCue.DRY_FIRE -> sin(2f * PI.toFloat() * 980f * t) * exp(-90f * t) * 0.45f
                    SfxCue.HIT_MARKER -> sin(2f * PI.toFloat() * 1450f * t) * exp(-65f * t) * 0.65f
                    SfxCue.HEADSHOT_PING -> (sin(2f * PI.toFloat() * 1880f * t) + 0.5f * sin(2f * PI.toFloat() * 2820f * t)) * exp(-35f * t) * 0.5f
                    SfxCue.TAG_ELIMINATED -> {
                        val note = if (t < 0.09f) 660f else 990f
                        sin(2f * PI.toFloat() * note * t) * exp(-14f * t) * 0.6f
                    }
                    SfxCue.HEAL_COMPLETE -> sin(2f * PI.toFloat() * (520f + 360f * t) * t) * exp(-18f * t) * 0.45f
                    SfxCue.SCOPE_IN -> (sin(2f * PI.toFloat() * (420f + 540f * t) * t) * 0.42f + noise * 0.12f) * exp(-34f * t)
                    SfxCue.SCOPE_OUT -> (sin(2f * PI.toFloat() * (680f - 360f * t) * t) * 0.36f + noise * 0.10f) * exp(-36f * t)
                    SfxCue.SCOPE_ZOOM_TICK -> sin(2f * PI.toFloat() * 1240f * t) * exp(-95f * t) * 0.40f
                    SfxCue.UI_TAP -> sin(2f * PI.toFloat() * 880f * t) * exp(-70f * t) * 0.35f
                }
                out[i] = (sample.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
            }
            return out
        }
    }
}

class ArmaxHapticsController(context: Context) {
    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    fun pulseFire(enabled: Boolean, strength: Float = 1.0f) {
        if (!enabled) return
        val amp = (150 * strength.coerceIn(0.4f, 1.7f)).toInt().coerceIn(50, 255)
        val ms = (14 + 12 * strength.coerceIn(0.4f, 1.8f)).toLong()
        vibrator?.vibrate(VibrationEffect.createOneShot(ms, amp))
    }

    fun pulseHit(enabled: Boolean, isHeadshot: Boolean) {
        if (!enabled) return
        val ms = if (isHeadshot) 45L else 28L
        vibrator?.vibrate(VibrationEffect.createOneShot(ms, if (isHeadshot) 255 else 180))
    }
}
