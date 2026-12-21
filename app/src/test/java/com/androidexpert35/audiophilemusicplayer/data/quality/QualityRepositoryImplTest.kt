package com.androidexpert35.audiophilemusicplayer.data.quality

import com.androidexpert35.audiophilemusicplayer.data.local.dao.QualityReportDao
import com.androidexpert35.audiophilemusicplayer.data.repository.QualityRepositoryImpl
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test

class QualityRepositoryImplTest {

    @Test
    fun `a missing picture is re-queued only once per track even when each rebuild writes a new report`() = runTest {
        val dao = mockk<QualityReportDao>(relaxed = true)
        val cache = mockk<SpectrogramFileCache>(relaxed = true)
        val coordinator = mockk<QualityAnalysisCoordinator>(relaxed = true)
        io.mockk.every { cache.read(any(), any()) } returns null
        val repository = QualityRepositoryImpl(dao, cache, coordinator, StandardTestDispatcher(testScheduler))
        val track = Track(
            id = 1L, title = "t", artistName = "a", albumTitle = "al", albumId = 1L, durationMs = 1_000L,
            uri = "content://x/1", trackNumber = 1, discNumber = 1,
            audioFormat = AudioFormat(96_000, 24, 2, AudioCodec.FLAC, true), fileSizeBytes = 1L, dateAdded = 0L
        )

        repository.loadSpectrogram(track)
        repository.loadSpectrogram(track)

        verify(exactly = 1) { coordinator.enqueue(any()) }
    }
}
