package com.promyth74.armax.core.audio

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

enum class SfxCue {
    FIRE_RIFLE,
    FIRE_SMG,
    FIRE_SHOTGUN,
    FIRE_SNIPER,
    RELOAD,
    HIT_MARKER,
    HEADSHOT_PING,
    TAG_ELIMINATED,
    HEAL_COMPLETE,
    UI_TAP,
}

interface ArmaxAudioEngine {
    fun playSfx(cue: SfxCue, volume: Float = 1.0f)
    fun release()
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

    fun pulseFire(enabled: Boolean) {
        if (!enabled) return
        vibrator?.vibrate(VibrationEffect.createOneShot(18L, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    fun pulseHit(enabled: Boolean, isHeadshot: Boolean) {
        if (!enabled) return
        val ms = if (isHeadshot) 45L else 28L
        vibrator?.vibrate(VibrationEffect.createOneShot(ms, if (isHeadshot) 255 else 180))
    }
}
