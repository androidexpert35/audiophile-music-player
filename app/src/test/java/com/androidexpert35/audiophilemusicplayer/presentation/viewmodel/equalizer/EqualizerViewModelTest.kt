package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer

import android.content.SharedPreferences
import com.androidexpert35.audiophilemusicplayer.FakeNavigationManager
import com.androidexpert35.audiophilemusicplayer.MainDispatcherRule
import com.androidexpert35.audiophilemusicplayer.TestStringResolver
import com.androidexpert35.audiophilemusicplayer.TestUiErrorMapper
import com.androidexpert35.audiophilemusicplayer.data.repository.EqualizerRepositoryImpl
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputStreamInfo
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqCurve
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqFactoryPresets
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqFilterType
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqPreamp
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqStatus
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ImportEqCurveUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ManageEqPresetsUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ReadTextDocumentUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObserveAudioTelemetryUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObserveEqualizerUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.SetEqComparingUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.SetEqualizerEnabledUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.UpdateEqCurveUseCase
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EqualizerViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val telemetry = MutableStateFlow(AudioTelemetry.IDLE)
    private val observeTelemetry = mockk<ObserveAudioTelemetryUseCase> { every { this@mockk.invoke() } returns telemetry }

    private val readTextDocument = mockk<ReadTextDocumentUseCase>()

    private fun TestScope.viewModel(): EqualizerViewModel {
        val repository = EqualizerRepositoryImpl(mockk<SharedPreferences>(relaxed = true), backgroundScope)
        return EqualizerViewModel(
            observeEqualizerUseCase = ObserveEqualizerUseCase(repository),
            setEqualizerEnabledUseCase = SetEqualizerEnabledUseCase(repository),
            updateEqCurveUseCase = UpdateEqCurveUseCase(repository),
            setEqComparingUseCase = SetEqComparingUseCase(repository),
            manageEqPresetsUseCase = ManageEqPresetsUseCase(repository),
            importEqCurveUseCase = ImportEqCurveUseCase(repository),
            readTextDocumentUseCase = readTextDocument,
            observeAudioTelemetryUseCase = observeTelemetry,
            navigationManager = FakeNavigationManager(),
            stringResolver = TestStringResolver,
            uiErrorMapper = TestUiErrorMapper,
        )
    }

    /** The UI model once every pending emission has been delivered. */
    private fun TestScope.modelOf(viewModel: EqualizerViewModel): EqualizerUiModel {
        advanceUntilIdle()
        return requireNotNull(viewModel.uiState.value.data)
    }

    @Test
    fun `given plus then a flat peak is added, selected and undone in one step`() = runTest {
        val viewModel = viewModel()

        viewModel.onEvent(EqualizerUiEvent.AddBand)

        advanceUntilIdle()

        val band = requireNotNull(modelOf(viewModel).selectedBand)
        assertEquals(EqFilterType.PEAK, band.type)
        assertEquals(0f, band.gainDb, 0f)
        assertEquals(1f, band.q, 0f)
        assertTrue(modelOf(viewModel).canUndo)

        viewModel.onEvent(EqualizerUiEvent.Undo)

        advanceUntilIdle()

        assertEquals(EqCurve.FLAT, modelOf(viewModel).curve)
        assertFalse(modelOf(viewModel).canUndo)
        assertEquals(EqFactoryPresets.FLAT_ID, modelOf(viewModel).activePresetId)
        assertFalse(modelOf(viewModel).isModified)
    }

    @Test
    fun `given a drag of many frames then one undo brings the point back`() = runTest {
        val viewModel = viewModel()
        viewModel.onEvent(EqualizerUiEvent.AddBandAt(500f, 1f))
        advanceUntilIdle()
        val id = requireNotNull(modelOf(viewModel).selectedBandId)

        for (frame in 1..5) viewModel.onEvent(EqualizerUiEvent.DragBand(id, 500f + frame, 1f + frame))
        viewModel.onEvent(EqualizerUiEvent.GestureEnded)
        advanceUntilIdle()
        viewModel.onEvent(EqualizerUiEvent.Undo)
        advanceUntilIdle()

        assertEquals(500f, modelOf(viewModel).selectedBand?.frequencyHz)
        assertEquals(1f, modelOf(viewModel).selectedBand?.gainDb)
    }

    @Test
    fun `given eight bands then no more are added`() = runTest {
        val viewModel = viewModel()

        repeat(10) { viewModel.onEvent(EqualizerUiEvent.AddBand) }

        assertEquals(8, modelOf(viewModel).curve.bands.size)
        assertFalse(modelOf(viewModel).canAddBand)
    }

    @Test
    fun `given typed values then they are clamped and junk changes nothing`() = runTest {
        val viewModel = viewModel()
        viewModel.onEvent(EqualizerUiEvent.AddBandAt(500f, 0f))
        advanceUntilIdle()
        val id = requireNotNull(modelOf(viewModel).selectedBandId)

        viewModel.onEvent(EqualizerUiEvent.TypeValue(id, EqParameter.FREQUENCY, "1,5k"))

        advanceUntilIdle()
        viewModel.onEvent(EqualizerUiEvent.TypeValue(id, EqParameter.GAIN, "40"))
        advanceUntilIdle()
        viewModel.onEvent(EqualizerUiEvent.TypeValue(id, EqParameter.Q, "abc"))
        advanceUntilIdle()

        val band = requireNotNull(modelOf(viewModel).selectedBand)
        assertEquals(1_500f, band.frequencyHz, 0f)
        assertEquals(12f, band.gainDb, 0f)
        assertEquals(1f, band.q, 0f)
    }

    @Test
    fun `given the selected band is deleted then its left neighbour is selected`() = runTest {
        val viewModel = viewModel()
        viewModel.onEvent(EqualizerUiEvent.AddBandAt(100f, 0f))
        advanceUntilIdle()
        val low = modelOf(viewModel).selectedBandId
        viewModel.onEvent(EqualizerUiEvent.AddBandAt(1_000f, 0f))
        advanceUntilIdle()

        viewModel.onEvent(EqualizerUiEvent.DeleteBand)

        advanceUntilIdle()

        assertEquals(low, modelOf(viewModel).selectedBandId)
        viewModel.onEvent(EqualizerUiEvent.DeleteBand)
        advanceUntilIdle()
        assertNull(modelOf(viewModel).selectedBandId)
    }

    @Test
    fun `given auto preamp is switched off then it keeps the value it had`() = runTest {
        val viewModel = viewModel()
        viewModel.onEvent(EqualizerUiEvent.AddBandAt(1_000f, 6f))
        advanceUntilIdle()

        viewModel.onEvent(EqualizerUiEvent.ToggleAutoPreamp)

        advanceUntilIdle()

        assertEquals(EqPreamp.Manual(-6f), modelOf(viewModel).curve.preamp)
        assertEquals(-6.0, modelOf(viewModel).preampDb, 0.001)
        assertTrue(modelOf(viewModel).peakAfterPreampDb <= 0.0001)
    }

    @Test
    fun `given auto preamp below the manual range when switched off then it stays automatic`() = runTest {
        val viewModel = viewModel()
        repeat(3) { viewModel.onEvent(EqualizerUiEvent.AddBandAt(1_000f, 12f)) }
        viewModel.onEvent(EqualizerUiEvent.ToggleAutoPreamp)
        advanceUntilIdle()

        assertEquals(EqPreamp.Auto, modelOf(viewModel).curve.preamp)
        assertEquals(-36.0, modelOf(viewModel).preampDb, 0.001)
    }

    @Test
    fun `given no band was picked when the shown one is slid past its neighbour then only that band moves`() = runTest {
        val viewModel = viewModel()
        viewModel.onEvent(EqualizerUiEvent.LoadPreset(EqFactoryPresets.EXTENDED_BASS_ID))
        advanceUntilIdle()
        val before = modelOf(viewModel).curve.bands
        for (hz in listOf(150f, 400f, 5_000f)) viewModel.onEvent(EqualizerUiEvent.SetFrequency(hz))
        advanceUntilIdle()

        val after = modelOf(viewModel)
        assertEquals(before.first().id, after.selectedBandId)
        assertEquals(before.first().copy(frequencyHz = 5_000f), after.curve.bands.first())
        assertEquals(before.drop(1), after.curve.bands.drop(1))
    }

    @Test
    fun `given a comparison then an edit or leaving the screen ends it`() = runTest {
        val viewModel = viewModel()
        viewModel.onEvent(EqualizerUiEvent.SetComparing(true))
        advanceUntilIdle()
        assertFalse(modelOf(viewModel).isComparing)

        viewModel.onEvent(EqualizerUiEvent.SetEnabled(true))

        advanceUntilIdle()
        viewModel.onEvent(EqualizerUiEvent.SetComparing(true))
        advanceUntilIdle()
        assertTrue(modelOf(viewModel).isComparing)
        viewModel.onEvent(EqualizerUiEvent.AddBand)
        advanceUntilIdle()
        assertFalse(modelOf(viewModel).isComparing)

        viewModel.onEvent(EqualizerUiEvent.SetComparing(true))

        advanceUntilIdle()
        viewModel.onEvent(EqualizerUiEvent.ScreenClosed)
        advanceUntilIdle()
        assertFalse(modelOf(viewModel).isComparing)
    }

    @Test
    fun `given DSD transport then the screen is locked and the curve is left alone`() = runTest {
        val viewModel = viewModel()
        telemetry.value = AudioTelemetry(
            streamInfo = mockk<OutputStreamInfo.Dsd> {
                every { isResampled } returns false
                every { pcmOutput } returns null
            },
        )
        advanceUntilIdle()

        viewModel.onEvent(EqualizerUiEvent.SetEnabled(true))

        advanceUntilIdle()
        viewModel.onEvent(EqualizerUiEvent.AddBand)
        advanceUntilIdle()

        assertTrue(modelOf(viewModel).isLocked)
        assertFalse(modelOf(viewModel).isEnabled)
        assertEquals(EqCurve.FLAT, modelOf(viewModel).curve)
    }

    @Test
    fun `given a PCM track then the curve is drawn at its rate and an unsupported DAC is reported`() = runTest {
        val viewModel = viewModel()
        telemetry.value = AudioTelemetry(
            streamInfo = mockk<OutputStreamInfo.Pcm> { every { sampleRateHz } returns 96_000 },
            eqStatus = EqStatus.UnsupportedByDac,
        )
        advanceUntilIdle()

        assertEquals(96_000, modelOf(viewModel).sampleRateHz)
        assertEquals(EqAvailability.UNSUPPORTED_BY_DAC, modelOf(viewModel).availability)
        assertFalse(modelOf(viewModel).canCompare)
    }

    @Test
    fun `given a preset is loaded then undo restores the previous curve and preset`() = runTest {
        val viewModel = viewModel()

        viewModel.onEvent(EqualizerUiEvent.LoadPreset(EqFactoryPresets.VOCAL_ID))

        advanceUntilIdle()
        assertEquals(4, modelOf(viewModel).curve.bands.size)
        viewModel.onEvent(EqualizerUiEvent.Undo)
        advanceUntilIdle()

        assertEquals(EqCurve.FLAT, modelOf(viewModel).curve)
        assertEquals(EqFactoryPresets.FLAT_ID, modelOf(viewModel).activePresetId)
    }

    @Test
    fun `given a picked file then it is previewed, imported as a new preset and can be undone`() = runTest {
        val text = "Preamp: -3 dB\nFilter 1: ON PK Fc 1000 Hz Gain 3 dB Q 1"
        coEvery { readTextDocument.invoke("content://eq") } returns text
        val viewModel = viewModel()

        viewModel.onEvent(EqualizerUiEvent.DocumentPicked("content://eq"))
        assertEquals(EqSheet.Import(text), modelOf(viewModel).sheet)

        viewModel.onEvent(EqualizerUiEvent.ConfirmImport(text))
        val first = modelOf(viewModel)
        assertNull(first.sheet)
        assertEquals(1, first.curve.bands.size)

        viewModel.onEvent(EqualizerUiEvent.ConfirmImport(text))
        assertEquals(2, modelOf(viewModel).presets.count { !it.isFactory })

        viewModel.onEvent(EqualizerUiEvent.Undo)
        assertEquals(first.activePresetId, modelOf(viewModel).activePresetId)
    }

    @Test
    fun `given an unreadable file then the import sheet says so`() = runTest {
        coEvery { readTextDocument.invoke("content://eq") } returns null
        val viewModel = viewModel()

        viewModel.onEvent(EqualizerUiEvent.DocumentPicked("content://eq"))

        assertEquals(EqSheet.Import(isUnreadable = true), modelOf(viewModel).sheet)
    }

    @Test
    fun `given a comparison when the DAC turns out unsupported then the comparison ends`() = runTest {
        val viewModel = viewModel()
        viewModel.onEvent(EqualizerUiEvent.SetEnabled(true))
        viewModel.onEvent(EqualizerUiEvent.SetComparing(true))
        assertTrue(modelOf(viewModel).isComparing)

        telemetry.value = AudioTelemetry(eqStatus = EqStatus.UnsupportedByDac)

        assertFalse(modelOf(viewModel).isComparing)
    }
}
