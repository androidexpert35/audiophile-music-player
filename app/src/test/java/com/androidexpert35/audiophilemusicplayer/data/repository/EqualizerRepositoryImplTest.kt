package com.androidexpert35.audiophilemusicplayer.data.repository

import android.content.SharedPreferences
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqBand
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqCurve
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqFactoryPresets
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqFilterType
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqParseResult
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqPreamp
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqState
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ImportEqCurveUseCase
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EqualizerRepositoryImplTest {

    private val stored = mutableMapOf<String, Any?>()
    private var writes = 0
    private val editor = mockk<SharedPreferences.Editor>().also { editor ->
        every { editor.putBoolean(any(), any()) } answers { stored[firstArg()] = secondArg<Boolean>(); editor }
        every { editor.putString(any(), any()) } answers { stored[firstArg()] = secondArg<String?>(); editor }
        every { editor.apply() } answers { writes++ }
    }
    private val preferences = mockk<SharedPreferences>().also { preferences ->
        every { preferences.edit() } returns editor
        every { preferences.getBoolean(any(), any()) } answers { stored[firstArg()] as Boolean? ?: secondArg() }
        every { preferences.getString(any(), any()) } answers { stored[firstArg()] as String? ?: secondArg() }
    }

    private val curve = EqCurve(
        listOf(
            EqBand(4, EqFilterType.LOW_SHELF, 70.5f, 4f, 0.7f),
            EqBand(2, EqFilterType.HIGH_PASS, 30f, 0f, 0.7071f, isEnabled = false),
        ),
        EqPreamp.Manual(-3.5f),
    )

    private fun TestScope.repository() = EqualizerRepositoryImpl(preferences, backgroundScope).also { runCurrent() }

    @Test
    fun `given a first launch when read then the equalizer is off and flat`() = runTest {
        val repository = repository()
        assertEquals(EqState.DEFAULT, repository.state.value)
        assertEquals(EqFactoryPresets.ALL, repository.presets.value)
        assertFalse(repository.isComparing.value)
        assertEquals(0, writes)
    }

    @Test
    fun `given a curve and presets when the app restarts then they are restored`() = runTest {
        val before = repository()
        before.setEnabled(true)
        assertTrue(before.savePreset(" Mine ", curve))
        before.updateCurve(curve.copy(preamp = EqPreamp.Auto))
        advanceTimeBy(301)
        val after = repository()
        assertEquals(before.state.value, after.state.value)
        assertEquals(before.presets.value, after.presets.value)
        assertTrue(after.state.value.isEnabled && after.state.value.isModified)
        assertEquals("Mine", after.presets.value.first().name)
    }

    @Test
    fun `given a drag when it ends then it is written once after 300 ms`() = runTest {
        val repository = repository()
        repeat(50) {
            repository.updateCurve(curve.copy(bands = listOf(curve.bands[0].copy(frequencyHz = 100f + it))))
            advanceTimeBy(16)
        }
        assertEquals(0, writes)
        assertEquals(149f, repository.state.value.curve.bands.single().frequencyHz, 0f)
        advanceTimeBy(301)
        assertEquals(1, writes)
    }

    @Test
    fun `given an edit made before saving starts when time passes then it is written`() = runTest {
        EqualizerRepositoryImpl(preferences, backgroundScope).updateCurve(curve)
        advanceTimeBy(301)
        assertEquals(curve, repository().state.value.curve)
    }

    @Test
    fun `given a pending edit when the switch changes then everything is written at once`() = runTest {
        val repository = repository()
        repository.updateCurve(curve)
        repository.setEnabled(true)
        assertEquals(1, writes)
        assertEquals(curve, repository().state.value.curve)
    }

    @Test
    fun `given unusable storage when read then defaults are used`() = runTest {
        val band = """{"id":1,"type":"PEAK","frequencyHz":100.0,"gainDb":1.0,"q":1.0}"""
        listOf(
            "", "null", "[]", "{", "{}", """{"version":1}""", """{"version":2,"curve":{"bands":[$band]}}""",
            """{"version":1,"curve":{"bands":[null]}}""",
            """{"version":1,"curve":{"bands":[$band,{"id":2,"type":"NOTCH","frequencyHz":100,"gainDb":1,"q":1}]}}""",
            """{"version":1,"curve":{"bands":[{"id":1,"type":"PEAK"}]}}""",
        ).forEach {
            stored[SettingsPreferences.KEY_EQ_STATE] = it
            stored[SettingsPreferences.KEY_EQ_PRESETS] = it
            assertEquals(it, EqState.DEFAULT, repository().state.value)
            assertEquals(it, EqFactoryPresets.ALL, repository().presets.value)
        }
        stored[SettingsPreferences.KEY_EQ_STATE] = 3
        assertEquals(EqState.DEFAULT, repository().state.value)
    }

    @Test
    fun `given an existing name in another case when saved then that preset is overwritten`() = runTest {
        val repository = repository()
        repository.savePreset("Mine", curve)
        val id = repository.state.value.activePresetId
        repository.savePreset("MINE ", EqCurve.FLAT)
        val mine = repository.presets.value.single { !it.isFactory }
        assertEquals(id, mine.id)
        assertEquals("MINE", mine.name)
        assertEquals(EqCurve.FLAT, mine.curve)
        assertFalse(repository.savePreset("  "))
    }

    @Test
    fun `given factory presets when renamed or deleted then nothing changes`() = runTest {
        val repository = repository()
        assertFalse(repository.renamePreset(EqFactoryPresets.VOCAL_ID, "Mine"))
        assertFalse(repository.deletePreset(EqFactoryPresets.VOCAL_ID))
        assertEquals(EqFactoryPresets.ALL, repository.presets.value)
    }

    @Test
    fun `given two presets when renamed then a taken name is refused`() = runTest {
        val repository = repository()
        repository.savePreset("A", curve)
        repository.savePreset("B", curve)
        val (a, _) = repository.presets.value
        assertFalse(repository.renamePreset(a.id, "b"))
        assertFalse(repository.renamePreset(a.id, " "))
        assertTrue(repository.renamePreset(a.id, "a"))
        assertEquals(listOf("a", "B"), repository.presets.value.take(2).map { it.name })
    }

    @Test
    fun `given the preset in use when deleted then the curve stays`() = runTest {
        val repository = repository()
        repository.savePreset("Mine", curve)
        assertTrue(repository.deletePreset(repository.state.value.activePresetId.orEmpty()))
        assertEquals(curve, repository.state.value.curve)
        assertNull(repository.state.value.activePresetId)
        assertFalse(repository.state.value.isModified)
    }

    @Test
    fun `given a loaded preset when edited and restored then the modified mark follows`() = runTest {
        val repository = repository()
        assertTrue(repository.loadPreset(EqFactoryPresets.VOCAL_ID))
        val loaded = repository.state.value
        assertFalse(loaded.isModified)
        repository.updateCurve(curve)
        assertTrue(repository.state.value.isModified)
        repository.updateCurve(loaded.curve, loaded.activePresetId)
        assertEquals(loaded, repository.state.value)
        assertFalse(repository.loadPreset("missing"))
    }

    @Test
    fun `given a comparison when edited or switched off then it ends and is never stored`() = runTest {
        val repository = repository()
        repository.setComparing(true)
        assertFalse(repository.isComparing.value)
        repository.setEnabled(true)
        repository.setComparing(true)
        assertTrue(repository.isComparing.value)
        assertTrue(stored.values.none { "ompar" in it.toString() })
        assertFalse(repository().isComparing.value)
        repository.updateCurve(curve)
        assertFalse(repository.isComparing.value)
        repository.setComparing(true)
        repository.setEnabled(false)
        assertFalse(repository.isComparing.value)
    }

    @Test
    fun `given a file when imported then it becomes a preset in use, and a bad one changes nothing`() = runTest {
        val repository = repository()
        val import = ImportEqCurveUseCase(repository)
        assertEquals(EqParseResult.NoBands, import("junk", "Imported"))
        assertEquals(EqState.DEFAULT, repository.state.value)
        assertTrue(import("Preamp: -2 dB\nFilter 1: ON PK Fc 100 Hz Gain 2 dB Q 1", "Imported") is EqParseResult.Success)
        assertEquals("Imported", repository.presets.value.first().name)
        assertEquals(EqPreamp.Manual(-2f), repository.state.value.curve.preamp)
        assertEquals(repository.presets.value.first().id, repository.state.value.activePresetId)
    }
}
