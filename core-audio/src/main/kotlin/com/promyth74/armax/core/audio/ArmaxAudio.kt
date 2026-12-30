package com.promyth74.armax.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.promyth74.armax.core.common.AudioEventSlot
import com.promyth74.armax.core.common.AudioMixConfig
import com.promyth74.armax.core.common.GameMode
import com.promyth74.armax.core.common.HapticEvent
import com.promyth74.armax.core.common.HapticsConfig
import com.promyth74.armax.core.common.ModeAudioProfiles
import com.promyth74.armax.core.common.MusicSlot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.Collections
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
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
    FOOTSTEP,
    ENEMY_ALERT,
    ZOMBIE_GROWL,
    DRONE_HUM,
    EXPLOSION,
    COUNTDOWN_TICK,
    MATCH_START,
    MATCH_END,
    REVIVE_TICK,
    ITEM_PICKUP,
}

fun AudioEventSlot.defaultSfxCue(): SfxCue = when (this) {
    AudioEventSlot.WEAPON_FIRE -> SfxCue.FIRE_RIFLE
    AudioEventSlot.RELOAD -> SfxCue.RELOAD
    AudioEventSlot.WEAPON_SWITCH -> SfxCue.WEAPON_SWITCH
    AudioEventSlot.HIT_MARKER -> SfxCue.HIT_MARKER
    AudioEventSlot.HEADSHOT -> SfxCue.HEADSHOT_PING
    AudioEventSlot.KILL_NOTIFY -> SfxCue.TAG_ELIMINATED
    AudioEventSlot.FOOTSTEPS -> SfxCue.FOOTSTEP
    AudioEventSlot.ENEMY_SOUND -> SfxCue.ENEMY_ALERT
    AudioEventSlot.ZOMBIE_SOUND -> SfxCue.ZOMBIE_GROWL
    AudioEventSlot.DRONE_SOUND -> SfxCue.DRONE_HUM
    AudioEventSlot.EXPLOSION -> SfxCue.EXPLOSION
    AudioEventSlot.UI_INTERACTION -> SfxCue.UI_TAP
    AudioEventSlot.COUNTDOWN -> SfxCue.COUNTDOWN_TICK
    AudioEventSlot.MATCH_START -> SfxCue.MATCH_START
    AudioEventSlot.MATCH_END -> SfxCue.MATCH_END
    AudioEventSlot.HEALING -> SfxCue.HEAL_COMPLETE
    AudioEventSlot.REVIVING -> SfxCue.REVIVE_TICK
    AudioEventSlot.ITEM_PICKUP -> SfxCue.ITEM_PICKUP
}

interface ArmaxAudioEngine {
    fun playSfx(cue: SfxCue, volume: Float = 1.0f, pitchScale: Float = 1.0f)
    fun release()
}

/**
 * 100% offline hybrid audio engine for ARMAX:
 * - Synthesizes crisp procedural PCM fallback effects for every weapon category and all 18 SFX events.
 * - Supports user-imported custom SFX (MP3/WAV/OGG/FLAC where codec supported) via a bounded LRU SoundPool.
 * - Enforces [AudioMixConfig.MAX_CONCURRENT_SFX] voice cap and [AudioMixConfig.MAX_CACHED_CUSTOM_SFX] cache cap
 *   to prevent overlap distortion and excessive memory use on OPPO F11 and iQOO Z10x.
 */
class ProceduralSoundPoolEngine(
    private val sampleRate: Int = 22_050,
) : ArmaxAudioEngine {
    private val activeVoices = AtomicInteger(0)
    private val executor = Executors.newFixedThreadPool(3) { r ->
        Thread(r, "armax-sfx").apply { isDaemon = true }
    }
    private val pcmCache = mutableMapOf<SfxCue, ShortArray>()

    private val soundPool: SoundPool? = runCatching {
        SoundPool.Builder()
            .setMaxStreams(AudioMixConfig.MAX_CONCURRENT_SFX)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .build()
    }.getOrNull()

    private val loadedIds = Collections.synchronizedSet(mutableSetOf<Int>())
    private val failedPaths = Collections.synchronizedSet(mutableSetOf<String>())
    private val idToPath = Collections.synchronizedMap(mutableMapOf<Int, String>())
    private val customSampleLru: MutableMap<String, Int> = Collections.synchronizedMap(
        object : LinkedHashMap<String, Int>(AudioMixConfig.MAX_CACHED_CUSTOM_SFX, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Int>?): Boolean {
                val shouldEvict = size > AudioMixConfig.MAX_CACHED_CUSTOM_SFX
                if (shouldEvict && eldest != null) {
                    val sampleId = eldest.value
                    loadedIds.remove(sampleId)
                    idToPath.remove(sampleId)
                    runCatching { soundPool?.unload(sampleId) }
                }
                return shouldEvict
            }
        },
    )

    @Volatile
    private var released = false

    init {
        soundPool?.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                loadedIds.add(sampleId)
            } else {
                idToPath[sampleId]?.let { failedPaths.add(it) }
                loadedIds.remove(sampleId)
            }
        }
    }

    override fun playSfx(cue: SfxCue, volume: Float, pitchScale: Float) {
        if (released || volume <= 0.01f) return
        if (activeVoices.get() >= AudioMixConfig.MAX_CONCURRENT_SFX) return
        val clampedVol = volume.coerceIn(0f, 1f)
        val clampedPitch = pitchScale.coerceIn(0.6f, 1.5f)
        runCatching {
            executor.execute {
                if (released) return@execute
                if (activeVoices.incrementAndGet() > AudioMixConfig.MAX_CONCURRENT_SFX) {
                    activeVoices.decrementAndGet()
                    return@execute
                }
                try {
                    val pcm = synchronized(pcmCache) {
                        pcmCache.getOrPut(cue) { synthesize(cue, sampleRate) }
                    }
                    playPcm(pcm, clampedVol, (sampleRate * clampedPitch).toInt())
                } finally {
                    activeVoices.decrementAndGet()
                }
            }
        }
    }

    fun playEvent(
        slot: AudioEventSlot,
        mixConfig: AudioMixConfig,
        mode: GameMode? = null,
        fallbackCue: SfxCue? = null,
        pitchScale: Float = 1.0f,
    ) {
        if (released) return
        val effectiveVol = mixConfig.effectiveSfxVolume(slot, mode)
        if (effectiveVol <= 0.01f) return
        val modePitch = if (slot == AudioEventSlot.WEAPON_FIRE && mode != null) {
            ModeAudioProfiles.forMode(mode).weaponPitchScale
        } else {
            1.0f
        }
        val finalPitch = (pitchScale * modePitch).coerceIn(0.6f, 1.5f)
        val customCfg = mixConfig.sfxConfig(slot)
        if (customCfg.hasCustomFile) {
            val played = playCustomFile(customCfg.localPath, (effectiveVol * customCfg.volume).coerceIn(0f, 1f), finalPitch)
            if (played) return
        }
        playSfx(fallbackCue ?: slot.defaultSfxCue(), effectiveVol, finalPitch)
    }

    /**
     * Attempts to play an imported local audio file via the bounded LRU SoundPool.
     * Returns true if immediately dispatched, or false to signal procedural fallback.
     */
    fun playCustomFile(localPath: String, volume: Float, pitchScale: Float = 1.0f): Boolean {
        if (released || volume <= 0.01f || localPath.isBlank()) return false
        if (localPath in failedPaths) return false
        val pool = soundPool ?: return false
        val file = File(localPath)
        if (!file.exists() || !file.isFile || file.length() <= 0L) {
            failedPaths.add(localPath)
            return false
        }
        val existingId = synchronized(customSampleLru) { customSampleLru[localPath] }
        if (existingId != null) {
            if (existingId !in loadedIds) return false
            val streamId = runCatching {
                pool.play(existingId, volume.coerceIn(0f, 1f), volume.coerceIn(0f, 1f), 1, 0, pitchScale.coerceIn(0.6f, 1.5f))
            }.getOrDefault(0)
            return streamId != 0
        }
        // Async load for future plays; trigger procedural fallback right now so there is no silent gap.
        val sampleId = runCatching { pool.load(localPath, 1) }.getOrDefault(0)
        if (sampleId == 0) {
            failedPaths.add(localPath)
            return false
        }
        idToPath[sampleId] = localPath
        synchronized(customSampleLru) { customSampleLru[localPath] = sampleId }
        return false
    }

    fun clearFailedCache(localPath: String? = null) {
        if (localPath == null) failedPaths.clear() else failedPaths.remove(localPath)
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
            val sleepMs = ((pcm.size * 1000L) / rate).coerceIn(20L, 480L) + 15L
            Thread.sleep(sleepMs)
            track.release()
        }
    }

    override fun release() {
        released = true
        runCatching { executor.shutdownNow() }
        synchronized(pcmCache) { pcmCache.clear() }
        synchronized(customSampleLru) { customSampleLru.clear() }
        loadedIds.clear()
        idToPath.clear()
        failedPaths.clear()
        runCatching { soundPool?.release() }
    }

    companion object {
        fun synthesize(cue: SfxCue, sr: Int = 22_050): ShortArray {
            val rng = Random(cue.ordinal * 741 + 17)
            val durSec = when (cue) {
                SfxCue.EXPLOSION, SfxCue.MATCH_START, SfxCue.MATCH_END -> 0.34f
                SfxCue.ZOMBIE_GROWL -> 0.28f
                SfxCue.FIRE_SHOTGUN, SfxCue.FIRE_SNIPER, SfxCue.FIRE_LAUNCHER, SfxCue.FIRE_RAIL -> 0.24f
                SfxCue.RELOAD, SfxCue.TAG_ELIMINATED, SfxCue.DRONE_HUM -> 0.22f
                SfxCue.FIRE_RIFLE, SfxCue.FIRE_HEAVY, SfxCue.FIRE_PLASMA, SfxCue.ENEMY_ALERT -> 0.14f
                SfxCue.FIRE_SMG, SfxCue.FIRE_PISTOL, SfxCue.FIRE_ENERGY, SfxCue.FIRE_LASER, SfxCue.ITEM_PICKUP -> 0.10f
                SfxCue.SCOPE_IN, SfxCue.SCOPE_OUT, SfxCue.FOOTSTEP, SfxCue.REVIVE_TICK -> 0.09f
                SfxCue.SCOPE_ZOOM_TICK, SfxCue.COUNTDOWN_TICK -> 0.06f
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
                    SfxCue.FOOTSTEP -> (noise * 0.45f + sin(2f * PI.toFloat() * 95f * t) * 0.55f) * exp(-52f * t) * 0.45f
                    SfxCue.ENEMY_ALERT -> (sin(2f * PI.toFloat() * (620f + 220f * t) * t) * 0.5f) * exp(-20f * t)
                    SfxCue.ZOMBIE_GROWL -> (sin(2f * PI.toFloat() * (110f - 35f * t) * t) * 0.55f + noise * 0.35f) * exp(-6f * t) * 0.7f
                    SfxCue.DRONE_HUM -> (sin(2f * PI.toFloat() * (340f + 45f * sin(2f * PI.toFloat() * 18f * t)) * t) * 0.4f) * exp(-7f * t)
                    SfxCue.EXPLOSION -> (noise * 0.90f + sin(2f * PI.toFloat() * (65f - 30f * t) * t) * 0.75f) * exp(-8f * t)
                    SfxCue.COUNTDOWN_TICK -> sin(2f * PI.toFloat() * 1020f * t) * exp(-65f * t) * 0.5f
                    SfxCue.MATCH_START -> {
                        val f = when {
                            t < 0.10f -> 440f
                            t < 0.20f -> 554f
                            else -> 659f
                        }
                        sin(2f * PI.toFloat() * f * t) * exp(-9f * t) * 0.58f
                    }
                    SfxCue.MATCH_END -> {
                        val f = when {
                            t < 0.11f -> 659f
                            t < 0.22f -> 523f
                            else -> 392f
                        }
                        sin(2f * PI.toFloat() * f * t) * exp(-8f * t) * 0.55f
                    }
                    SfxCue.REVIVE_TICK -> sin(2f * PI.toFloat() * (480f + 240f * t) * t) * exp(-30f * t) * 0.45f
                    SfxCue.ITEM_PICKUP -> {
                        val f = if (t < 0.045f) 698f else 988f
                        sin(2f * PI.toFloat() * f * t) * exp(-28f * t) * 0.5f
                    }
                }
                out[i] = (sample.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
            }
            return out
        }
    }
}

/**
 * Monitors Android audio focus interruptions and physical output device routing
 * (Speaker, Wired Headset, Bluetooth A2DP/SCO, USB Audio).
 */
class ArmaxAudioRouterAndFocus(
    context: Context,
    private val onFocusStateChanged: (hasFocus: Boolean, ducked: Boolean) -> Unit = { _, _ -> },
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val _outputRouteLabel = MutableStateFlow(detectCurrentRoute())
    val outputRouteLabel: StateFlow<String> = _outputRouteLabel.asStateFlow()

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> onFocusStateChanged(true, false)
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> onFocusStateChanged(true, true)
            AudioManager.AUDIOFOCUS_LOSS, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> onFocusStateChanged(false, false)
        }
    }

    private val focusRequest: AudioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build(),
        )
        .setWillPauseWhenDucked(false)
        .setOnAudioFocusChangeListener(focusListener, mainHandler)
        .build()

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            _outputRouteLabel.value = detectCurrentRoute()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            _outputRouteLabel.value = detectCurrentRoute()
        }
    }

    init {
        runCatching { audioManager?.registerAudioDeviceCallback(deviceCallback, mainHandler) }
    }

    fun requestFocus(): Boolean = runCatching {
        audioManager?.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }.getOrDefault(false)

    fun abandonFocus() {
        runCatching { audioManager?.abandonAudioFocusRequest(focusRequest) }
    }

    fun detectCurrentRoute(): String {
        val devices = runCatching { audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }.getOrNull()
            ?: return "SPEAKER"
        var hasWired = false
        var hasUsb = false
        for (dev in devices) {
            when (dev.type) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                AudioDeviceInfo.TYPE_BLE_HEADSET,
                AudioDeviceInfo.TYPE_BLE_SPEAKER,
                -> return "BLUETOOTH"
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                -> hasWired = true
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_USB_DEVICE,
                -> hasUsb = true
            }
        }
        return when {
            hasWired -> "HEADPHONES"
            hasUsb -> "USB AUDIO"
            else -> "SPEAKER"
        }
    }

    fun release() {
        abandonFocus()
        runCatching { audioManager?.unregisterAudioDeviceCallback(deviceCallback) }
    }
}

/**
 * Offline MediaPlayer manager for the 5 custom music slots (Main Menu, Lobby, Match BGM, Victory, Defeat).
 * Handles preview, play, pause, resume, loop, volume updates, audio focus ducking/pausing, and graceful
 * fallback when a file is missing, corrupt, or uses an unsupported device codec (e.g., older FLAC builds).
 */
class ArmaxMusicPlayer(
    private val onErrorMessage: (String) -> Unit = {},
) {
    private var player: MediaPlayer? = null
    private var currentPath: String? = null
    var activeSlot: MusicSlot? = null
        private set
    private var desiredVolume: Float = 0.5f
    private var isDucked: Boolean = false
    private var pausedByLifecycle: Boolean = false
    private var pausedByFocus: Boolean = false
    private var manuallyPaused: Boolean = false

    val isPlaying: Boolean
        get() = runCatching { player?.isPlaying == true }.getOrDefault(false)

    fun playSlot(
        slot: MusicSlot,
        mixConfig: AudioMixConfig,
        mode: GameMode? = null,
        isPreview: Boolean = false,
    ) {
        val cfg = mixConfig.musicConfig(slot)
        val effVol = mixConfig.effectiveMusicVolume(slot, mode)
        desiredVolume = effVol
        if (!cfg.hasCustomFile) {
            if (activeSlot == slot || !isPreview) stop()
            return
        }
        val file = File(cfg.localPath)
        if (!file.exists() || !file.isFile || file.length() <= 0L) {
            if (!isPreview) stop()
            onErrorMessage("Custom music file missing for ${slot.label}.")
            return
        }
        if (currentPath == cfg.localPath && activeSlot == slot && player != null && !isPreview) {
            setLooping(cfg.loop)
            applyVolume()
            if (!isPlaying && !pausedByLifecycle && !pausedByFocus && !manuallyPaused) {
                runCatching { player?.start() }
            }
            return
        }
        stop()
        manuallyPaused = false
        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                setDataSource(cfg.localPath)
                isLooping = if (isPreview) false else cfg.loop
                setOnErrorListener { _, what, extra ->
                    onErrorMessage("Unsupported or corrupt audio for ${slot.label} (code $what/$extra).")
                    stop()
                    true
                }
                setOnPreparedListener { ready ->
                    player = ready
                    currentPath = cfg.localPath
                    activeSlot = slot
                    applyVolume()
                    if (!pausedByLifecycle && !pausedByFocus && !manuallyPaused) {
                        runCatching { ready.start() }
                    }
                }
                prepareAsync()
            }
            player = mp
            currentPath = cfg.localPath
            activeSlot = slot
        }.onFailure { err ->
            stop()
            onErrorMessage("Could not play ${slot.label}: ${err.message ?: "unsupported codec"}")
        }
    }

    fun updateVolume(slot: MusicSlot, mixConfig: AudioMixConfig, mode: GameMode? = null) {
        if (activeSlot != slot) return
        desiredVolume = mixConfig.effectiveMusicVolume(slot, mode)
        setLooping(mixConfig.musicConfig(slot).loop)
        applyVolume()
    }

    fun setLooping(loop: Boolean) {
        runCatching { player?.isLooping = loop }
    }

    fun pause(manual: Boolean = true) {
        if (manual) manuallyPaused = true
        runCatching { if (player?.isPlaying == true) player?.pause() }
    }

    fun resume() {
        manuallyPaused = false
        if (!pausedByLifecycle && !pausedByFocus) {
            runCatching { player?.start() }
        }
    }

    fun onHostPause() {
        pausedByLifecycle = true
        runCatching { if (player?.isPlaying == true) player?.pause() }
    }

    fun onHostResume() {
        pausedByLifecycle = false
        if (!pausedByFocus && !manuallyPaused) {
            runCatching { player?.start() }
        }
    }

    fun onAudioFocusChanged(hasFocus: Boolean, ducked: Boolean) {
        pausedByFocus = !hasFocus
        isDucked = ducked
        applyVolume()
        if (!hasFocus) {
            runCatching { if (player?.isPlaying == true) player?.pause() }
        } else if (!pausedByLifecycle && !manuallyPaused) {
            runCatching { player?.start() }
        }
    }

    private fun applyVolume() {
        val v = (if (isDucked) desiredVolume * 0.25f else desiredVolume).coerceIn(0f, 1f)
        runCatching { player?.setVolume(v, v) }
    }

    fun stop() {
        runCatching {
            player?.stop()
            player?.reset()
            player?.release()
        }
        player = null
        currentPath = null
        activeSlot = null
    }

    fun release() {
        stop()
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

    val hasVibrator: Boolean
        get() = runCatching { vibrator?.hasVibrator() == true }.getOrDefault(false)

    val hasAmplitudeControl: Boolean
        get() = runCatching { vibrator?.hasAmplitudeControl() == true }.getOrDefault(false)

    fun pulseFire(enabled: Boolean, strength: Float = 1.0f) {
        if (!enabled || !hasVibrator) return
        val amp = (150 * strength.coerceIn(0.4f, 1.7f)).toInt().coerceIn(50, 255)
        val ms = (14 + 12 * strength.coerceIn(0.4f, 1.8f)).toLong()
        runCatching {
            if (hasAmplitudeControl) {
                vibrator?.vibrate(VibrationEffect.createOneShot(ms, amp))
            } else {
                vibrator?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }

    fun pulseHit(enabled: Boolean, isHeadshot: Boolean) {
        if (!enabled || !hasVibrator) return
        val ms = if (isHeadshot) 45L else 28L
        val amp = if (isHeadshot) 255 else 180
        runCatching {
            if (hasAmplitudeControl) {
                vibrator?.vibrate(VibrationEffect.createOneShot(ms, amp))
            } else {
                vibrator?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }

    fun pulseEvent(event: HapticEvent, config: HapticsConfig, strengthMultiplier: Float = 1.0f) {
        if (!hasVibrator || !config.isEnabled(event)) return
        val spec = config.waveformFor(event, strengthMultiplier)
        runCatching {
            if (hasAmplitudeControl) {
                vibrator?.vibrate(VibrationEffect.createWaveform(spec.timingsMs, spec.amplitudes, -1))
            } else {
                vibrator?.vibrate(VibrationEffect.createWaveform(spec.timingsMs, -1))
            }
        }
    }
}

