package com.promyth74.armax.core.common

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioAndHapticsModelsTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `all 5 music slots and 18 sfx slots exist with valid defaults`() {
        assertEquals(5, MusicSlot.entries.size)
        assertTrue(MusicSlot.MAIN_MENU.defaultLoop)
        assertTrue(MusicSlot.LOBBY.defaultLoop)
        assertTrue(MusicSlot.MATCH_BGM.defaultLoop)
        assertFalse(MusicSlot.VICTORY.defaultLoop)
        assertFalse(MusicSlot.DEFEAT.defaultLoop)

        assertEquals(18, AudioEventSlot.entries.size)
        val mix = AudioMixConfig()
        AudioEventSlot.entries.forEach { slot ->
            assertEquals(1.0f, mix.eventVolume(slot), 0.0001f)
            assertTrue(mix.effectiveSfxVolume(slot) in 0f..1f)
        }
        assertEquals(6, AudioMixConfig.MAX_CONCURRENT_SFX)
        assertEquals(16, AudioMixConfig.MAX_CACHED_CUSTOM_SFX)
    }

    @Test
    fun `bus volume math and game mode audio profiles scale properly`() {
        val mix = AudioMixConfig(
            masterVolume = 0.8f,
            musicVolume = 0.5f,
            sfxVolume = 0.9f,
            uiVolume = 0.6f,
            weaponVolume = 1.0f,
            envVolume = 0.5f,
            perEventVolumes = mapOf(
                AudioEventSlot.FOOTSTEPS.name to 0.8f,
                AudioEventSlot.WEAPON_FIRE.name to 0.5f,
            ),
            customMusicSlots = mapOf(
                MusicSlot.MATCH_BGM.name to CustomMusicSlotConfig(volume = 0.5f, loop = true),
            ),
        )
        // Weapon: 0.8 * 1.0 * 0.5 = 0.4
        assertEquals(0.4f, mix.effectiveSfxVolume(AudioEventSlot.WEAPON_FIRE), 0.001f)
        // Env footsteps in BR (1.25x boost): 0.8 * 0.5 * 0.8 * 1.25 = 0.4
        assertEquals(0.4f, mix.effectiveSfxVolume(AudioEventSlot.FOOTSTEPS, GameMode.BATTLE_ROYALE), 0.001f)
        // Match BGM in BR (0.70x scale): 0.8 * 0.5 * 0.5 * 0.7 = 0.14
        assertEquals(0.14f, mix.effectiveMusicVolume(MusicSlot.MATCH_BGM, GameMode.BATTLE_ROYALE), 0.001f)
        // Every GameMode has a valid profile
        GameMode.entries.forEach { mode ->
            val profile = ModeAudioProfiles.forMode(mode)
            assertEquals(mode, profile.mode)
            assertTrue(profile.musicGainScale in 0.5f..1.2f)
            assertTrue(profile.envGainScale in 0.8f..1.5f)
            assertTrue(profile.weaponPitchScale in 0.8f..1.2f)
        }
    }

    @Test
    fun `clamping and json round-trip preserve audio mix settings`() {
        val raw = AudioMixConfig(
            masterVolume = 1.8f,
            musicVolume = -0.5f,
            sfxVolume = 0.7f,
            uiVolume = 0.4f,
            weaponVolume = 0.9f,
            envVolume = 0.6f,
            customMusicSlots = mapOf(
                MusicSlot.MAIN_MENU.name to CustomMusicSlotConfig(
                    localPath = "/data/user/0/com.promyth74.armax/files/custom_assets/audio/audio/theme.ogg",
                    displayName = "theme.ogg",
                    volume = 1.5f,
                    loop = false,
                ),
            ),
            customSfxSlots = mapOf(
                AudioEventSlot.HEADSHOT.name to CustomSfxSlotConfig(
                    localPath = "/data/user/0/com.promyth74.armax/files/custom_assets/audio/audio/ding.wav",
                    displayName = "ding.wav",
                    volume = -0.2f,
                ),
            ),
        ).clamped()

        assertEquals(1.0f, raw.masterVolume, 0.0001f)
        assertEquals(0.0f, raw.musicVolume, 0.0001f)
        assertEquals(1.0f, raw.musicConfig(MusicSlot.MAIN_MENU).volume, 0.0001f)
        assertEquals(0.0f, raw.sfxConfig(AudioEventSlot.HEADSHOT).volume, 0.0001f)

        val encoded = json.encodeToString(raw)
        val decoded = json.decodeFromString<AudioMixConfig>(encoded)
        assertEquals(raw, decoded)
    }

    @Test
    fun `all 10 haptic events and 6 waveform patterns generate valid specs`() {
        assertEquals(10, HapticEvent.entries.size)
        assertEquals(6, HapticPatternStyle.entries.size)

        val cfg = HapticsConfig(
            masterEnabled = true,
            intensity = 0.5f,
            eventEnabled = HapticEvent.entries.associate { it.name to (it != HapticEvent.UI_BUTTON) },
            eventPatterns = mapOf(HapticEvent.WEAPON_FIRE.name to HapticPatternStyle.DOUBLE_TAP),
        )
        assertFalse(cfg.isEnabled(HapticEvent.UI_BUTTON))
        assertTrue(cfg.isEnabled(HapticEvent.WEAPON_FIRE))
        assertEquals(HapticPatternStyle.DOUBLE_TAP, cfg.patternFor(HapticEvent.WEAPON_FIRE))

        HapticEvent.entries.forEach { ev ->
            val wf = cfg.waveformFor(ev, 1.0f)
            assertEquals(wf.timingsMs.size, wf.amplitudes.size)
            assertTrue(wf.timingsMs.size >= 2)
            assertEquals(0L, wf.timingsMs.first())
            wf.amplitudes.drop(1).forEachIndexed { idx, amp ->
                if (idx % 2 == 0) {
                    assertTrue("Pulse amplitude must be in 30..255", amp in 30..255)
                }
            }
        }

        val disabledAll = cfg.copy(masterEnabled = false)
        HapticEvent.entries.forEach { assertFalse(disabledAll.isEnabled(it)) }

        val encoded = json.encodeToString(cfg)
        val decoded = json.decodeFromString<HapticsConfig>(encoded)
        assertEquals(cfg, decoded)
    }

    @Test
    fun `asset security validator accepts mp3 wav ogg flac and rejects scripts`() {
        listOf("fire.wav", "lobby.mp3", "ambient.ogg", "lossless.flac").forEach { name ->
            val res = AssetSecurityValidator.validateFileName(name, sizeBytes = 4096L)
            assertTrue("Expected $name to be accepted", res.accepted)
            assertEquals(AssetCategory.AUDIO, res.category)
            if (name.endsWith(".flac")) {
                assertTrue("FLAC should warn about device codec support", res.warnings.isNotEmpty())
            }
        }
        listOf("evil.js", "exploit.sh", "payload.exe", "mod.lua").forEach { bad ->
            val res = AssetSecurityValidator.validateFileName(bad, sizeBytes = 1024L)
            assertFalse("Expected $bad to be blocked", res.accepted)
        }
    }
}
