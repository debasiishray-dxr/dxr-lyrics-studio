package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import com.example.data.ProjectStorage
import com.example.engine.drawKineticPresetThumbnail
import com.example.engine.drawLyricFrame
import com.example.engine.drawParticleEffectThumbnail
import com.example.engine.drawParticleEffectsLayer
import com.example.engine.drawVisualEffectThumbnail
import com.example.engine.drawVisualEffectsLayer
import com.example.model.AspectRatioPreset
import com.example.model.AudioReactiveSettings
import com.example.model.AudioReactivityBand
import com.example.model.AudioSyncMode
import com.example.model.AudioTrackInfo
import com.example.model.BackgroundAssignmentMode
import com.example.model.BackgroundMode
import com.example.model.BackgroundTransitionStyle
import com.example.model.ContinuousAnimationStyle
import com.example.model.EffectDirection
import com.example.model.EffectLayerScope
import com.example.model.EntranceAnimationStyle
import com.example.model.ExitAnimationStyle
import com.example.model.InspectorTab
import com.example.model.KineticPresetCategory
import com.example.model.KineticPresetRole
import com.example.model.KineticScope
import com.example.model.KineticTextConfig
import com.example.model.LyricBlock
import com.example.model.LyricFont
import com.example.model.LyricProjectState
import com.example.model.PREBUILT_KINETIC_PRESETS
import com.example.model.ParticleCategory
import com.example.model.ParticleEffectType
import com.example.model.ProjectEffectsState
import com.example.model.TypographyStyle
import com.example.model.VisualEffectType
import com.example.model.VisualStyle
import com.example.model.containsComplexIndicScript
import com.example.model.createDefaultParticleEffect
import com.example.model.createDefaultVisualEffect
import com.example.model.findKineticPresetById
import com.example.model.formatHexColor
import com.example.model.parseHexColor
import com.example.model.resolveAudioFrameMetrics
import com.example.model.resolveBlockBackgroundSlots
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DxrStudioVerificationTest {

    private fun context(): Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `branding resources and adaptive DXR icon layers resolve`() {
        val ctx = context()
        assertEquals("DXR Lyric Studio", ctx.getString(R.string.app_name))
        assertEquals("Effects", ctx.getString(R.string.tab_effects))
        assertNotNull(ContextCompat.getDrawable(ctx, R.mipmap.ic_launcher))
        assertNotNull(ContextCompat.getDrawable(ctx, R.mipmap.ic_launcher_round))
        assertNotNull(ContextCompat.getDrawable(ctx, R.drawable.ic_launcher_background))
        assertNotNull(ContextCompat.getDrawable(ctx, R.drawable.ic_launcher_foreground))
        assertNotNull(ContextCompat.getDrawable(ctx, R.drawable.ic_launcher_monochrome))
        assertNotNull(ContextCompat.getDrawable(ctx, R.drawable.ic_dxr_launcher_art))
        assertEquals(7, InspectorTab.entries.size)
    }

    @Test
    fun `all 70 bundled fonts and license asset exist`() {
        val ctx = context()
        assertEquals(70, LyricFont.entries.size)
        LyricFont.entries.forEach { font ->
            if (!font.assetPath.isNullOrBlank()) {
                val available = ctx.assets.open(font.assetPath).use { it.available() }
                assertTrue("Missing asset font ${font.assetPath} for ${font.name}", available > 0)
            } else {
                assertTrue("Missing font res id for ${font.name}", font.fontResId != 0)
                val resName = ctx.resources.getResourceEntryName(font.fontResId)
                assertTrue("Empty resource name for ${font.name}", resName.isNotBlank())
            }
        }
        val licenseText = ctx.assets.open("FONT_LICENSES.txt").bufferedReader().use { it.readText() }
        assertTrue(licenseText.contains("FN Ahasan Nilanjona Unicode"))
        assertTrue(licenseText.contains("Noto Sans Devanagari"))
    }

    @Test
    fun `complex Indic script detection protects Bengali and Hindi shaping`() {
        assertTrue(containsComplexIndicScript("আমার সোনার বাংলা"))
        assertTrue(containsComplexIndicScript("আমি *তোমায়* ভালোবাসি"))
        assertTrue(containsComplexIndicScript("दिल से *हिंदी* गीत"))
        assertTrue(containsComplexIndicScript("ध्वनि"))
        assertFalse(containsComplexIndicScript("DXR Lyric Studio 2026"))
        assertFalse(containsComplexIndicScript("*HOCHE* Lateee"))
    }

    @Test
    fun `multi background slot assignment respects 2 3 4 slots and manual override`() {
        val blocks = listOf(
            LyricBlock("b1", "One", 0L, 1000L),
            LyricBlock("b2", "Two", 1000L, 2000L),
            LyricBlock("b3", "Three", 2000L, 3000L, backgroundSlotIndex = 0),
            LyricBlock("b4", "Four", 3000L, 4000L),
            LyricBlock("b5", "Five", 4000L, 5000L)
        )
        val visual4 = VisualStyle(
            backgroundMode = BackgroundMode.ALTERNATING_DUO,
            activeBackgroundCount = 4,
            bgAssignmentMode = BackgroundAssignmentMode.AUTO_ROTATION
        )
        val resolved4 = resolveBlockBackgroundSlots(blocks, visual4)
        assertEquals(0, resolved4["b1"])
        assertEquals(1, resolved4["b2"])
        assertEquals(0, resolved4["b3"]) // manual override wins
        assertEquals(3, resolved4["b4"])
        assertEquals(0, resolved4["b5"])

        val visual2 = visual4.copy(activeBackgroundCount = 2)
        val resolved2 = resolveBlockBackgroundSlots(blocks, visual2)
        assertTrue(resolved2.values.all { it in 0..1 })

        val solid = visual4.copy(backgroundMode = BackgroundMode.SOLID)
        assertEquals(0, resolveBlockBackgroundSlots(blocks, solid)["b2"])
        assertEquals("#160C0D", formatHexColor(parseHexColor("#160C0D")!!))
    }

    @Test
    fun `phase 26 prebuilt kinetic preset library has 33 unique presets with role-safe merging`() {
        assertEquals(33, PREBUILT_KINETIC_PRESETS.size)
        assertEquals(33, PREBUILT_KINETIC_PRESETS.map { it.id }.toSet().size)

        assertEquals(6, PREBUILT_KINETIC_PRESETS.count { it.category == KineticPresetCategory.IMPACT })
        assertEquals(6, PREBUILT_KINETIC_PRESETS.count { it.category == KineticPresetCategory.CINEMATIC })
        assertEquals(6, PREBUILT_KINETIC_PRESETS.count { it.category == KineticPresetCategory.DYNAMIC })
        assertEquals(5, PREBUILT_KINETIC_PRESETS.count { it.category == KineticPresetCategory.GLITCH })
        assertEquals(5, PREBUILT_KINETIC_PRESETS.count { it.category == KineticPresetCategory.FLOW })
        assertEquals(5, PREBUILT_KINETIC_PRESETS.count { it.category == KineticPresetCategory.MUSIC_NEON })

        PREBUILT_KINETIC_PRESETS.forEach { preset ->
            assertEquals(preset, findKineticPresetById(preset.id))
            val preview = preset.buildPreviewConfig()
            assertTrue("Preview config must be enabled for ${preset.id}", preview.enabled)
        }
        assertNull(findKineticPresetById("non_existent_id"))

        // Verify role-safe combining: continuous preset preserves entrance & exit
        val base = KineticTextConfig(
            enabled = true,
            entranceStyle = EntranceAnimationStyle.ELASTIC,
            continuousStyle = ContinuousAnimationStyle.NONE,
            exitStyle = ExitAnimationStyle.ZOOM_OUT
        )
        val continuousPreset = PREBUILT_KINETIC_PRESETS.first { it.role == KineticPresetRole.CONTINUOUS }
        val merged = continuousPreset.applyTo(base)
        assertEquals(EntranceAnimationStyle.ELASTIC, merged.entranceStyle)
        assertEquals(ExitAnimationStyle.ZOOM_OUT, merged.exitStyle)
        assertEquals(continuousPreset.id, merged.activePresetId)
    }

    @Test
    fun `phase 3 effects library counts timeline gating and honest audio reactivity`() {
        assertEquals(25, ParticleEffectType.entries.size)
        ParticleCategory.entries.forEach { cat ->
            assertEquals(5, ParticleEffectType.entries.count { it.category == cat })
        }
        assertEquals(13, VisualEffectType.entries.size)

        val scoped = createDefaultParticleEffect(ParticleEffectType.RAIN, 10000L).copy(
            useFullTimeline = false,
            startMs = 2000L,
            durationMs = 3000L
        )
        assertFalse(scoped.isActiveAt(1500L))
        assertTrue(scoped.isActiveAt(2500L))
        assertTrue(scoped.isActiveAt(5000L))
        assertFalse(scoped.isActiveAt(5200L))

        // Without audio loaded -> explicitly reports isRealAudio = false (manual BPM fallback)
        val noAudioProject = LyricProjectState()
        val fallbackMetrics = resolveAudioFrameMetrics(1000L, noAudioProject)
        assertFalse(fallbackMetrics.isRealAudio)
        assertEquals(16, fallbackMetrics.spectrum.size)

        // With real extracted peaks -> reports isRealAudio = true
        val realAudioProject = LyricProjectState(
            audio = AudioTrackInfo(
                uriString = "content://dxr/sample.mp3",
                displayName = "sample.mp3",
                durationMs = 10000L,
                waveformPeaks = List(20) { 0.7f },
                bassPeaks = List(20) { 0.85f },
                midPeaks = List(20) { 0.6f },
                treblePeaks = List(20) { 0.4f },
                beatTimesMs = listOf(1000L, 2000L, 3000L)
            )
        )
        val realMetrics = resolveAudioFrameMetrics(1020L, realAudioProject)
        assertTrue(realMetrics.isRealAudio)
        assertTrue(realMetrics.beatPulse > 0.5f)
    }

    @Test
    fun `project storage round-trip persists phases 1 to 3 and loads legacy json safely`() {
        val ctx = context()
        val storage = ProjectStorage(ctx)
        val fxParticle = createDefaultParticleEffect(ParticleEffectType.SNOWFALL, 12000L).copy(
            intensity = 0.82f,
            layer = EffectLayerScope.LYRICS_ONLY,
            useFullTimeline = false,
            startMs = 1000L,
            durationMs = 4500L,
            direction = EffectDirection.DOWN,
            audioReactive = true,
            audioBand = AudioReactivityBand.BASS
        )
        val fxVisual = createDefaultVisualEffect(VisualEffectType.CHROMATIC_ABERRATION, 12000L).copy(
            intensity = 0.66f,
            layer = EffectLayerScope.FULL_FRAME
        )
        val savedProject = LyricProjectState(
            projectTitle = "DXR Final Test",
            aspectRatio = AspectRatioPreset.VERTICAL_9_16,
            audio = AudioTrackInfo(
                uriString = "content://dxr/track.wav",
                displayName = "track.wav",
                durationMs = 12000L,
                waveformPeaks = listOf(0.2f, 0.8f, 0.5f),
                bassPeaks = listOf(0.3f, 0.9f, 0.4f),
                midPeaks = listOf(0.2f, 0.6f, 0.5f),
                treblePeaks = listOf(0.1f, 0.4f, 0.6f),
                beatTimesMs = listOf(500L, 1500L)
            ),
            blocks = listOf(
                LyricBlock("b1", "আমার *বাংলা*", 0L, 4000L, backgroundSlotIndex = 2),
                LyricBlock("b2", "दिल *हिंदी*", 4000L, 8000L, backgroundSlotIndex = 3)
            ),
            typography = TypographyStyle(
                primaryFont = LyricFont.FN_MAHIN_SAMEYA_REGULAR,
                highlightFont = LyricFont.NOTO_SERIF_DEVANAGARI,
                kinetic = KineticTextConfig(
                    enabled = true,
                    scope = KineticScope.WORD,
                    entranceStyle = EntranceAnimationStyle.SPLIT_REVEAL,
                    staggerInterval = 0.44f,
                    activePresetId = "dynamic_split_reveal"
                )
            ),
            visual = VisualStyle(
                activeBackgroundCount = 4,
                bgTransitionEnabled = true,
                bgTransitionStyle = BackgroundTransitionStyle.SLIDE,
                backgroundAccentEnabled = listOf(true, false, true, false)
            ),
            effects = ProjectEffectsState(
                particleEffects = listOf(fxParticle),
                visualEffects = listOf(fxVisual),
                audioReactive = AudioReactiveSettings(
                    syncMode = AudioSyncMode.MANUAL_BPM,
                    manualBpm = 128f,
                    manualBeatOffsetMs = 120L,
                    globalSensitivity = 1.25f
                )
            )
        )

        storage.save(savedProject)
        val reloaded = storage.load()
        assertNotNull(reloaded)
        reloaded!!
        assertEquals("DXR Final Test", reloaded.projectTitle)
        assertEquals(AspectRatioPreset.VERTICAL_9_16, reloaded.aspectRatio)
        assertEquals(4, reloaded.visual.activeBackgroundCount)
        assertEquals(listOf(true, false, true, false), reloaded.visual.backgroundAccentEnabled)
        assertEquals(0.44f, reloaded.typography.kinetic.staggerInterval, 0.001f)
        assertEquals("dynamic_split_reveal", reloaded.typography.kinetic.activePresetId)
        assertEquals(listOf(500L, 1500L), reloaded.audio.beatTimesMs)
        assertEquals(1, reloaded.effects.particleEffects.size)
        assertEquals(ParticleEffectType.SNOWFALL, reloaded.effects.particleEffects[0].type)
        assertEquals(EffectLayerScope.LYRICS_ONLY, reloaded.effects.particleEffects[0].layer)
        assertEquals(1, reloaded.effects.visualEffects.size)
        assertEquals(VisualEffectType.CHROMATIC_ABERRATION, reloaded.effects.visualEffects[0].type)
        assertEquals(128f, reloaded.effects.audioReactive.manualBpm, 0.01f)
        assertEquals(120L, reloaded.effects.audioReactive.manualBeatOffsetMs)

        // Legacy v2 compatibility: file without effects or new Phase 2/3 fields loads safely
        val legacyFile = File(ctx.filesDir, "dxr_lyric_project_v2.json")
        legacyFile.writeText(
            """{"projectTitle":"Legacy","aspectRatio":"SQUARE_1_1","blocks":[{"id":"l1","text":"Hello","startMs":0,"endMs":2000}]}"""
        )
        val legacyLoaded = storage.load()
        assertNotNull(legacyLoaded)
        assertEquals("Legacy", legacyLoaded!!.projectTitle)
        assertTrue(legacyLoaded.effects.particleEffects.isEmpty())
        assertTrue(legacyLoaded.effects.visualEffects.isEmpty())
        assertEquals(2, legacyLoaded.visual.activeBackgroundCount)
    }

    @Test
    fun `all 25 particles 13 visual effects and 33 presets render cleanly without crashing`() {
        val baseProject = LyricProjectState()
        val audio = resolveAudioFrameMetrics(1200L, baseProject)
        val srcBmp = Bitmap.createBitmap(120, 80, Bitmap.Config.ARGB_8888)
        try {
            // Render all 25 particle effects + thumbnails
            ParticleEffectType.entries.forEach { type ->
                val bmp = Bitmap.createBitmap(120, 80, Bitmap.Config.ARGB_8888)
                try {
                    val c = Canvas(bmp)
                    drawParticleEffectThumbnail(c, 900L, type, audio)
                    drawParticleEffectsLayer(c, 900L, listOf(createDefaultParticleEffect(type)), audio)
                } finally {
                    bmp.recycle()
                }
            }

            // Render all 13 visual effects + thumbnails (with distinct source bitmap)
            VisualEffectType.entries.forEach { type ->
                val bmp = Bitmap.createBitmap(120, 80, Bitmap.Config.ARGB_8888)
                try {
                    val c = Canvas(bmp)
                    drawVisualEffectThumbnail(c, 900L, type, audio)
                    drawVisualEffectsLayer(c, srcBmp, 900L, listOf(createDefaultVisualEffect(type)), audio)
                } finally {
                    bmp.recycle()
                }
            }

            // Render all 33 kinetic preset thumbnails
            PREBUILT_KINETIC_PRESETS.forEach { preset ->
                val bmp = Bitmap.createBitmap(160, 72, Bitmap.Config.ARGB_8888)
                try {
                    drawKineticPresetThumbnail(Canvas(bmp), 900L, preset, baseProject, null)
                } finally {
                    bmp.recycle()
                }
            }

            // Full layered drawLyricFrame across BG / Lyrics / Full Frame + Indic text
            val fullBmp = Bitmap.createBitmap(180, 180, Bitmap.Config.ARGB_8888)
            try {
                val fullProject = baseProject.copy(
                    blocks = listOf(LyricBlock("b1", "আমার *বাংলা* दिल", 0L, 4000L)),
                    effects = ProjectEffectsState(
                        particleEffects = listOf(
                            createDefaultParticleEffect(ParticleEffectType.STARFIELD).copy(layer = EffectLayerScope.BACKGROUND_ONLY),
                            createDefaultParticleEffect(ParticleEffectType.MAGIC_DUST).copy(layer = EffectLayerScope.LYRICS_ONLY),
                            createDefaultParticleEffect(ParticleEffectType.RAIN).copy(layer = EffectLayerScope.FULL_FRAME)
                        ),
                        visualEffects = listOf(
                            createDefaultVisualEffect(VisualEffectType.BLOOM).copy(layer = EffectLayerScope.BACKGROUND_ONLY),
                            createDefaultVisualEffect(VisualEffectType.GLOW).copy(layer = EffectLayerScope.LYRICS_ONLY),
                            createDefaultVisualEffect(VisualEffectType.VIGNETTE).copy(layer = EffectLayerScope.FULL_FRAME),
                            createDefaultVisualEffect(VisualEffectType.FILM_GRAIN).copy(layer = EffectLayerScope.FULL_FRAME)
                        )
                    )
                )
                drawLyricFrame(Canvas(fullBmp), 1200L, fullProject, { Typeface.DEFAULT })
            } finally {
                fullBmp.recycle()
            }
        } finally {
            srcBmp.recycle()
        }
    }
}
