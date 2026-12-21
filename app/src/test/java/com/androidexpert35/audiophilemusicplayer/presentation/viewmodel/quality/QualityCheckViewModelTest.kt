package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality

import app.cash.turbine.test
import com.androidexpert35.audiophilemusicplayer.FakeNavigationManager
import com.androidexpert35.audiophilemusicplayer.MainDispatcherRule
import com.androidexpert35.audiophilemusicplayer.TestStringResolver
import com.androidexpert35.audiophilemusicplayer.TestUiErrorMapper
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityFailure
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityReport
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityRun
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityVerdict
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.SpectralFeatures
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.Spectrogram
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.domain.usecase.quality.CancelQualityCheckUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.quality.LoadSpectrogramUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.quality.ObserveQualityReportUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.quality.ObserveQualityReportsUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.quality.ObserveQualityRunUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.quality.StartQualityCheckUseCase
import com.tony.coreui.domain.resource.Resource
import com.tony.coreui.domain.resource.ResourceError
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class QualityCheckViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val observeReport = mockk<ObserveQualityReportUseCase>()
    private val observeReports = mockk<ObserveQualityReportsUseCase>()
    private val observeRun = mockk<ObserveQualityRunUseCase>()
    private val start = mockk<StartQualityCheckUseCase>()
    private val cancel = mockk<CancelQualityCheckUseCase>(relaxed = true)
    private val loadSpectrogram = mockk<LoadSpectrogramUseCase>()

    private val reportFlow = MutableStateFlow<QualityReport?>(null)
    private val reportsFlow = MutableStateFlow<Map<Long, QualityReport>>(emptyMap())
    private val runFlow = MutableStateFlow<QualityRun>(QualityRun.Idle)
    private val track = track(1L)
    private val spectrogram = Spectrogram(
        cells = ByteArray(Spectrogram.COLUMNS * Spectrogram.ROWS),
        average = ByteArray(Spectrogram.AVERAGE_POINTS), nyquistHz = 48_000, durationMs = 10_000L
    )

    private fun track(id: Long, codec: AudioCodec = AudioCodec.FLAC) = Track(
        id = id, title = "t$id", artistName = "a", albumTitle = "al", albumId = 1L,
        durationMs = 10_000L, uri = "content://x/$id", trackNumber = 1, discNumber = 1,
        audioFormat = AudioFormat(96_000, 24, 2, codec, true),
        fileSizeBytes = 1_000L, dateAdded = 0L
    )

    private fun report(at: Long = 100L, verdict: QualityVerdict = QualityVerdict.AUTHENTIC, id: Long = 1L) = QualityReport(
        trackId = id, verdict = verdict, score = .9f, sourceGuess = null,
        features = SpectralFeatures(96_000, 2, 24, 24, 10f, 40_000, 6f, 0f, -90f, -110f, 11, 0L, 100L, -18f),
        evidence = emptyList(), analyzedAtMs = at, analyzerVersion = 1
    )

    private fun viewModel(): QualityCheckViewModel {
        every { observeReport.invoke(any()) } returns reportFlow
        every { observeReports.invoke(any()) } returns reportsFlow
        every { observeRun.invoke() } returns runFlow
        coEvery { start.invoke(any(), any()) } returns Resource.Success(listOf(1L))
        coEvery { loadSpectrogram.invoke(any()) } returns Resource.Success(spectrogram)
        return QualityCheckViewModel(
            observeReport, observeReports, observeRun, start, cancel, loadSpectrogram,
            FakeNavigationManager(), TestStringResolver, TestUiErrorMapper
        )
    }

    private fun QualityCheckViewModel.model() = uiState.value.data!!

    @Test
    fun `given a track without a report when bound then the analysis is queued and the sheet shows analysing`() = runTest {
        val vm = viewModel()
        vm.onEvent(QualityCheckUiEvent.BindTrack(track))
        advanceUntilIdle()

        coVerify(exactly = 1) { start.invoke(listOf(track), false) }
        assertEquals(track, vm.model().track)
        assertTrue(vm.model().phase is QualityTrackPhase.Analysing)
    }

    @Test
    fun `given a running analysis when progress arrives then the phase carries progress and the partial image`() = runTest {
        val vm = viewModel()
        vm.onEvent(QualityCheckUiEvent.BindTrack(track))
        runFlow.value = QualityRun.Running(1L, .4f, spectrogram, emptyList())
        advanceUntilIdle()

        val phase = vm.model().phase as QualityTrackPhase.Analysing
        assertEquals(.4f, phase.progress, 0f)
        assertEquals(spectrogram, phase.partial)
    }

    @Test
    fun `given another track is running when this one waits then it shows analysing at zero`() = runTest {
        val vm = viewModel()
        vm.onEvent(QualityCheckUiEvent.BindTrack(track))
        runFlow.value = QualityRun.Running(9L, .7f, null, listOf(1L))
        advanceUntilIdle()

        assertEquals(QualityTrackPhase.Analysing(0f, null), vm.model().phase)
    }

    @Test
    fun `given the analysis finishes when the report arrives then the result and its spectrogram are shown`() = runTest {
        val vm = viewModel()
        vm.onEvent(QualityCheckUiEvent.BindTrack(track))
        runFlow.value = QualityRun.Running(1L, .9f, null, emptyList())
        advanceUntilIdle()
        reportFlow.value = report()
        runFlow.value = QualityRun.Idle
        advanceUntilIdle()

        assertEquals(QualityTrackPhase.Result(report()), vm.model().phase)
        assertEquals(spectrogram, vm.model().spectrogram)
        assertFalse(vm.model().spectrogramMissing)
    }

    @Test
    fun `given the cached spectrogram was evicted when the result opens then the chart is marked missing`() = runTest {
        val vm = viewModel()
        coEvery { loadSpectrogram.invoke(any()) } returns Resource.Success(null)
        reportFlow.value = report()
        vm.onEvent(QualityCheckUiEvent.BindTrack(track))
        advanceUntilIdle()

        assertTrue(vm.model().phase is QualityTrackPhase.Result)
        assertNull(vm.model().spectrogram)
        assertTrue(vm.model().spectrogramMissing)
    }

    @Test
    fun `given a bound track when it is bound again then only one analysis is started`() = runTest {
        val vm = viewModel()
        vm.onEvent(QualityCheckUiEvent.BindTrack(track))
        vm.onEvent(QualityCheckUiEvent.BindTrack(track))
        advanceUntilIdle()

        coVerify(exactly = 1) { start.invoke(any(), any()) }
    }

    @Test
    fun `given a running analysis when cancelled then it is stopped and nothing stays bound`() = runTest {
        val vm = viewModel()
        vm.onEvent(QualityCheckUiEvent.BindTrack(track))
        runFlow.value = QualityRun.Running(1L, .2f, null, emptyList())
        advanceUntilIdle()
        vm.onEvent(QualityCheckUiEvent.Cancel)
        advanceUntilIdle()

        verify(exactly = 1) { cancel.invoke() }
        assertNull(vm.model().track)
    }

    @Test
    fun `given the sheet closes when released then the analysis is not cancelled`() = runTest {
        val vm = viewModel()
        vm.onEvent(QualityCheckUiEvent.BindTrack(track))
        advanceUntilIdle()
        vm.onEvent(QualityCheckUiEvent.Release)
        advanceUntilIdle()

        verify(exactly = 0) { cancel.invoke() }
        assertNull(vm.model().track)
    }

    @Test
    fun `given the analysis fails when the queue moves on then the failure stays shown until retry`() = runTest {
        val vm = viewModel()
        vm.onEvent(QualityCheckUiEvent.BindTrack(track))
        advanceUntilIdle()
        runFlow.value = QualityRun.Failed(1L, QualityFailure.UNREADABLE)
        advanceUntilIdle()
        assertEquals(QualityTrackPhase.Failed(QualityFailure.UNREADABLE), vm.model().phase)

        runFlow.value = QualityRun.Running(2L, .1f, null, emptyList())
        advanceUntilIdle()
        assertEquals(QualityTrackPhase.Failed(QualityFailure.UNREADABLE), vm.model().phase)

        runFlow.value = QualityRun.Idle
        advanceUntilIdle()
        assertEquals(QualityTrackPhase.Failed(QualityFailure.UNREADABLE), vm.model().phase)

        vm.onEvent(QualityCheckUiEvent.Retry)
        advanceUntilIdle()
        coVerify(exactly = 2) { start.invoke(listOf(track), false) }
        assertTrue(vm.model().phase is QualityTrackPhase.Analysing)
    }

    @Test
    fun `given a stored result when analysed again then it is forced and shows analysing until the new report`() = runTest {
        val vm = viewModel()
        reportFlow.value = report(at = 100L)
        vm.onEvent(QualityCheckUiEvent.BindTrack(track))
        advanceUntilIdle()
        assertTrue(vm.model().phase is QualityTrackPhase.Result)

        vm.onEvent(QualityCheckUiEvent.Reanalyze)
        vm.onEvent(QualityCheckUiEvent.Reanalyze)
        advanceUntilIdle()
        coVerify(exactly = 1) { start.invoke(listOf(track), true) }
        assertTrue(vm.model().phase is QualityTrackPhase.Analysing)

        reportFlow.value = report(at = 200L)
        advanceUntilIdle()
        assertEquals(QualityTrackPhase.Result(report(at = 200L)), vm.model().phase)
    }

    @Test
    fun `given queueing fails when bound then the failure phase is shown`() = runTest {
        val vm = viewModel()
        coEvery { start.invoke(any(), any()) } returns Resource.Error(ResourceError.StorageError("db"))
        vm.onEvent(QualityCheckUiEvent.BindTrack(track))
        advanceUntilIdle()
        assertEquals(QualityTrackPhase.Failed(QualityFailure.ANALYSIS_FAILED), vm.model().phase)
    }

    @Test
    fun `given a stored verdict when only its picture is rebuilt then the result stays shown`() = runTest {
        val vm = viewModel()
        coEvery { loadSpectrogram.invoke(any()) } returns Resource.Success(null)
        reportFlow.value = report()
        vm.onEvent(QualityCheckUiEvent.BindTrack(track))
        advanceUntilIdle()
        assertTrue(vm.model().spectrogramMissing)

        runFlow.value = QualityRun.Running(1L, .3f, null, emptyList())
        advanceUntilIdle()
        assertEquals(QualityTrackPhase.Result(report()), vm.model().phase)
        assertTrue(vm.model().spectrogramMissing)

        coEvery { loadSpectrogram.invoke(any()) } returns Resource.Success(spectrogram)
        runFlow.value = QualityRun.Idle
        advanceUntilIdle()
        assertEquals(spectrogram, vm.model().spectrogram)
        assertFalse(vm.model().spectrogramMissing)
    }

    @Test
    fun `given an old failure is still published when the track is bound then it is not latched`() = runTest {
        val vm = viewModel()
        runFlow.value = QualityRun.Failed(1L, QualityFailure.UNREADABLE)
        reportFlow.value = report()
        vm.onEvent(QualityCheckUiEvent.BindTrack(track))
        advanceUntilIdle()
        assertEquals(QualityTrackPhase.Result(report()), vm.model().phase)

        vm.onEvent(QualityCheckUiEvent.Release)
        reportFlow.value = null
        vm.onEvent(QualityCheckUiEvent.BindTrack(track))
        advanceUntilIdle()
        assertTrue(vm.model().phase is QualityTrackPhase.Analysing)
    }

    @Test
    fun `given a forced album re-analysis when the menu row is observed then progress counts only finished tracks`() = runTest {
        val vm = viewModel()
        reportsFlow.value = mapOf(1L to report(id = 1L), 3L to report(id = 3L))
        coEvery { start.invoke(any(), true) } returns Resource.Success(listOf(1L, 3L))
        vm.onEvent(QualityCheckUiEvent.BindAlbum(album))
        advanceUntilIdle()
        vm.onEvent(QualityCheckUiEvent.ReanalyzeAlbum)
        advanceUntilIdle()

        vm.observeAlbumRowState(album.tracks).test {
            assertEquals(QualityRowState.AlbumVerdict(QualityVerdict.AUTHENTIC, .9f, 2, 2), awaitItem())
            runFlow.value = QualityRun.Running(1L, .5f, null, listOf(3L))
            assertEquals(QualityRowState.Analysing(25), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `given a complete album when only a picture is rebuilt then the album row keeps its verdict`() = runTest {
        val vm = viewModel()
        reportsFlow.value = mapOf(1L to report(id = 1L), 3L to report(id = 3L))
        runFlow.value = QualityRun.Running(1L, .5f, null, emptyList())
        vm.observeAlbumRowState(album.tracks).test {
            assertEquals(QualityRowState.AlbumVerdict(QualityVerdict.AUTHENTIC, .9f, 2, 2), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `given the sheet is used when the tab and why toggle are changed then they are kept in the model`() = runTest {
        val vm = viewModel()
        vm.onEvent(QualityCheckUiEvent.BindTrack(track))
        vm.onEvent(QualityCheckUiEvent.SelectTab(QualityTab.AVERAGE))
        vm.onEvent(QualityCheckUiEvent.ToggleWhy)
        advanceUntilIdle()
        assertEquals(QualityTab.AVERAGE, vm.model().tab)
        assertTrue(vm.model().whyExpanded)

        vm.onEvent(QualityCheckUiEvent.ToggleWhy)
        vm.onEvent(QualityCheckUiEvent.Release)
        advanceUntilIdle()
        assertFalse(vm.model().whyExpanded)
        assertEquals(QualityTab.AVERAGE, vm.model().tab)
    }

    @Test
    fun `given a track when its menu row is observed then it follows hint, progress and verdict`() = runTest {
        val vm = viewModel()
        vm.observeRowState(track).test {
            assertEquals(QualityRowState.Hint, awaitItem())
            runFlow.value = QualityRun.Running(1L, .5f, null, emptyList())
            assertEquals(QualityRowState.Analysing(50), awaitItem())
            runFlow.value = QualityRun.Idle
            assertEquals(QualityRowState.Hint, awaitItem())
            reportFlow.value = report()
            assertEquals(QualityRowState.Verdict(QualityVerdict.AUTHENTIC, .9f), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    private val flac1 = track(1L)
    private val dsd2 = track(2L, AudioCodec.DSD_64)
    private val flac3 = track(3L)
    private val album = QualityTarget.OfAlbum("Night Sessions", "Aria Lenz", listOf(flac1, dsd2, flac3))

    private fun QualityCheckViewModel.rows() = model().albumRows.map { it.state }

    @Test
    fun `given an album when bound then only its verifiable tracks are queued`() = runTest {
        val vm = viewModel()
        vm.onEvent(QualityCheckUiEvent.BindAlbum(album))
        vm.onEvent(QualityCheckUiEvent.BindAlbum(album))
        advanceUntilIdle()

        coVerify(exactly = 1) { start.invoke(listOf(flac1, flac3), false) }
        assertEquals(album, vm.model().album)
        assertTrue(vm.model().albumPhase is QualityAlbumPhase.Analysing)
        assertEquals(QualityAlbumRowState.NotVerifiable(AudioCodec.DSD_64.displayName), vm.rows()[1])
    }

    @Test
    fun `given an album run when tracks run and wait then rows and overall progress follow`() = runTest {
        val vm = viewModel()
        vm.onEvent(QualityCheckUiEvent.BindAlbum(album))
        runFlow.value = QualityRun.Running(1L, .5f, null, listOf(3L))
        advanceUntilIdle()

        assertEquals(QualityAlbumRowState.Running(.5f), vm.rows()[0])
        assertEquals(QualityAlbumRowState.Waiting, vm.rows()[2])
        val phase = vm.model().albumPhase as QualityAlbumPhase.Analysing
        assertEquals(1, phase.current)
        assertEquals(2, phase.total)
        assertEquals(.25f, phase.progress, 0.001f)
    }

    @Test
    fun `given every verifiable track has a report when the run ends then the album is aggregated`() = runTest {
        val vm = viewModel()
        vm.onEvent(QualityCheckUiEvent.BindAlbum(album))
        reportsFlow.value = mapOf(
            1L to report(id = 1L, verdict = QualityVerdict.AUTHENTIC),
            3L to report(id = 3L, verdict = QualityVerdict.LIKELY_LOSSY)
        )
        advanceUntilIdle()

        val phase = vm.model().albumPhase as QualityAlbumPhase.Result
        // One each: a tie is inconclusive, and the not-verifiable DSD track is counted apart.
        assertEquals(QualityVerdict.INCONCLUSIVE, phase.summary?.verdict)
        assertEquals(1, phase.summary?.notVerifiable)
        assertEquals(2, phase.summary?.analysed)
        assertTrue(vm.rows()[0] is QualityAlbumRowState.Result)
    }

    @Test
    fun `given an album when a row is opened and back is pressed then the album list returns`() = runTest {
        val vm = viewModel()
        reportsFlow.value = mapOf(1L to report(id = 1L), 3L to report(id = 3L))
        reportFlow.value = report(id = 1L)
        vm.onEvent(QualityCheckUiEvent.BindAlbum(album))
        advanceUntilIdle()

        vm.onEvent(QualityCheckUiEvent.OpenTrack(flac1))
        advanceUntilIdle()
        assertEquals(flac1, vm.model().track)
        assertEquals(album, vm.model().album)
        assertTrue(vm.model().phase is QualityTrackPhase.Result)

        vm.onEvent(QualityCheckUiEvent.BackToAlbum)
        advanceUntilIdle()
        assertNull(vm.model().track)
        assertEquals(album, vm.model().album)
        assertTrue(vm.model().albumPhase is QualityAlbumPhase.Result)
        // Opening the track never queues the album again.
        coVerify(exactly = 1) { start.invoke(any(), any()) }
    }

    @Test
    fun `given a finished album when analysed again then it is forced and shows analysing until fresh reports`() = runTest {
        val vm = viewModel()
        reportsFlow.value = mapOf(1L to report(at = 100L, id = 1L), 3L to report(at = 100L, id = 3L))
        coEvery { start.invoke(any(), true) } returns Resource.Success(listOf(1L, 3L))
        vm.onEvent(QualityCheckUiEvent.BindAlbum(album))
        advanceUntilIdle()
        assertTrue(vm.model().albumPhase is QualityAlbumPhase.Result)

        vm.onEvent(QualityCheckUiEvent.ReanalyzeAlbum)
        advanceUntilIdle()
        coVerify(exactly = 1) { start.invoke(listOf(flac1, flac3), true) }
        assertTrue(vm.model().albumPhase is QualityAlbumPhase.Analysing)

        reportsFlow.value = mapOf(1L to report(at = 200L, id = 1L), 3L to report(at = 200L, id = 3L))
        advanceUntilIdle()
        assertTrue(vm.model().albumPhase is QualityAlbumPhase.Result)
    }

    @Test
    fun `given an album failure when the queue moves on then the row keeps its failure and opens in error`() = runTest {
        val vm = viewModel()
        vm.onEvent(QualityCheckUiEvent.BindAlbum(album))
        runFlow.value = QualityRun.Failed(1L, QualityFailure.UNREADABLE)
        advanceUntilIdle()
        runFlow.value = QualityRun.Running(3L, .1f, null, emptyList())
        advanceUntilIdle()
        assertEquals(QualityAlbumRowState.Failed(QualityFailure.UNREADABLE), vm.rows()[0])

        vm.onEvent(QualityCheckUiEvent.OpenTrack(flac1))
        advanceUntilIdle()
        assertEquals(QualityTrackPhase.Failed(QualityFailure.UNREADABLE), vm.model().phase)
    }

    @Test
    fun `given an album when its menu row is observed then it follows hint, progress and verdict`() = runTest {
        val vm = viewModel()
        vm.observeAlbumRowState(album.tracks).test {
            assertEquals(QualityRowState.AlbumHint(2), awaitItem())
            runFlow.value = QualityRun.Running(1L, .5f, null, listOf(3L))
            assertEquals(QualityRowState.Analysing(25), awaitItem())
            runFlow.value = QualityRun.Idle
            assertEquals(QualityRowState.AlbumHint(2), awaitItem())
            reportsFlow.value = mapOf(1L to report(id = 1L), 3L to report(id = 3L))
            assertEquals(QualityRowState.AlbumVerdict(QualityVerdict.AUTHENTIC, .9f, 2, 2), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
