package com.androidexpert35.audiophilemusicplayer.domain.quality

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityRun
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityVerdict
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.Spectrogram
import com.androidexpert35.audiophilemusicplayer.domain.repository.QualityRepository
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QualityUseCasesTest {

    private val repository = mockk<QualityRepository>(relaxed = true)

    @Test
    fun `observe report forwards the repository stream`() = runTest {
        val track = qualityTrack(1L)
        val report = qualityReport(1L, QualityVerdict.AUTHENTIC)
        every { repository.observeReport(track) } returns flowOf(report)

        assertEquals(report, ObserveQualityReportUseCase(repository)(track).first())
    }

    @Test
    fun `observe reports of no tracks emits empty without querying`() = runTest {
        val result = ObserveQualityReportsUseCase(repository)(emptyList()).first()

        assertTrue(result.isEmpty())
        verify(exactly = 0) { repository.observeReports(any()) }
    }

    @Test
    fun `observe reports forwards the repository stream`() = runTest {
        val tracks = listOf(qualityTrack(1L))
        val reports = mapOf(1L to qualityReport(1L, QualityVerdict.CD_SOURCE))
        every { repository.observeReports(tracks) } returns flowOf(reports)

        assertEquals(reports, ObserveQualityReportsUseCase(repository)(tracks).first())
    }

    @Test
    fun `observe run forwards the repository stream`() = runTest {
        every { repository.observeRun() } returns flowOf(QualityRun.Idle)

        assertEquals(QualityRun.Idle, ObserveQualityRunUseCase(repository)().first())
    }

    @Test
    fun `start drops ineligible tracks and skips analysed ones`() = runTest {
        val flac = qualityTrack(1L)
        val analysed = qualityTrack(2L)
        val dsd = qualityTrack(3L, AudioCodec.DSD_64)
        val mp3 = qualityTrack(4L, AudioCodec.MP3)
        every { repository.observeReports(listOf(flac, analysed)) } returns
            flowOf(mapOf(2L to qualityReport(2L, QualityVerdict.AUTHENTIC)))
        coEvery { repository.enqueue(listOf(flac)) } returns Resource.Success(Unit)

        val result = StartQualityCheckUseCase(repository)(listOf(flac, analysed, dsd, mp3, flac))

        assertEquals(Resource.Success(listOf(1L)), result)
        coVerify(exactly = 1) { repository.enqueue(listOf(flac)) }
    }

    @Test
    fun `start with force re-analyses every eligible track`() = runTest {
        val tracks = listOf(qualityTrack(1L), qualityTrack(2L), qualityTrack(3L, AudioCodec.AAC))
        coEvery { repository.enqueue(any()) } returns Resource.Success(Unit)

        val result = StartQualityCheckUseCase(repository)(tracks, force = true)

        assertEquals(Resource.Success(listOf(1L, 2L)), result)
        verify(exactly = 0) { repository.observeReports(any()) }
        coVerify { repository.enqueue(tracks.take(2)) }
    }

    @Test
    fun `start with nothing to do does not enqueue`() = runTest {
        val track = qualityTrack(1L)
        every { repository.observeReports(listOf(track)) } returns
            flowOf(mapOf(1L to qualityReport(1L, QualityVerdict.AUTHENTIC)))

        val result = StartQualityCheckUseCase(repository)(listOf(track, qualityTrack(2L, AudioCodec.DSD_128)))

        assertEquals(Resource.Success(emptyList<Long>()), result)
        coVerify(exactly = 0) { repository.enqueue(any()) }
    }

    @Test
    fun `start reports a queueing error`() = runTest {
        val error = Resource.Error(ResourceError.UnknownError)
        coEvery { repository.enqueue(any()) } returns error

        val result = StartQualityCheckUseCase(repository)(listOf(qualityTrack(1L)), force = true)

        assertEquals(error, result)
    }

    @Test
    fun `cancel delegates to the repository`() {
        CancelQualityCheckUseCase(repository)()

        verify(exactly = 1) { repository.cancel() }
    }

    @Test
    fun `load spectrogram forwards the cached picture or null`() = runTest {
        val track = qualityTrack(1L)
        val spectrogram = Spectrogram(cells = ByteArray(4), average = ByteArray(2), nyquistHz = 22_050, durationMs = 1L)
        coEvery { repository.loadSpectrogram(track) } returns Resource.Success(spectrogram)
        assertEquals(Resource.Success(spectrogram), LoadSpectrogramUseCase(repository)(track))

        coEvery { repository.loadSpectrogram(track) } returns Resource.Success(null)
        assertNull((LoadSpectrogramUseCase(repository)(track) as Resource.Success).data)
    }
}
