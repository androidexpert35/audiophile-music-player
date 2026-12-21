package com.androidexpert35.audiophilemusicplayer.data.quality

import com.androidexpert35.audiophilemusicplayer.data.local.dao.QualityReportDao
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityFailure
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityRun
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.SpectralFeatures
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.Spectrogram
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class QualityAnalysisCoordinatorTest {

    @get:Rule
    val temp = TemporaryFolder()

    private fun track(id: Long) = Track(
        id = id, title = "t$id", artistName = "a", albumTitle = "al", albumId = 1L,
        durationMs = 10_000L, uri = "content://x/$id", trackNumber = 1, discNumber = 1,
        audioFormat = AudioFormat(96_000, 24, 2, AudioCodec.FLAC, true),
        fileSizeBytes = 1_000L, dateAdded = 0L
    )

    private class FakeAnalyzer : QualityAnalyzer {
        val opened = mutableListOf<String>()
        val sessions = mutableListOf<FakeSession>()
        var unreadable: Set<String> = emptySet()
        var onStep: (uri: String, step: Int) -> Unit = { _, _ -> }

        override fun open(uri: String): QualityAnalysisSession? {
            opened += uri
            if (uri in unreadable) return null
            return FakeSession(uri).also { sessions += it }
        }

        inner class FakeSession(private val uri: String) : QualityAnalysisSession {
            var steps = 0
            var closed = false

            override fun step(budgetMs: Int): Int {
                steps++
                onStep(uri, steps)
                return if (steps >= 2) 1000 else 500
            }

            override fun snapshot(cells: ByteArray): Int = 10

            override fun result() = QualityAnalysisResult(
                features = SpectralFeatures(
                    sampleRateHz = 96_000, channels = 2, declaredBits = 24, effectiveBits = 24,
                    durationSec = 10f, bandwidthHz = 40_000, cutoffSteepnessDb = 0f, holeRatio = 0f,
                    ultrasonicEnergyDb = -60f, noiseFloorDb = -100f, dynamicRange = 10,
                    clippedSamples = 0L, analysedFrames = 960_000L, meanLevelDb = -20f
                ),
                spectrogram = Spectrogram(
                    cells = ByteArray(Spectrogram.COLUMNS * Spectrogram.ROWS),
                    average = ByteArray(Spectrogram.AVERAGE_POINTS),
                    nyquistHz = 48_000,
                    durationMs = 10_000L
                )
            )

            override fun close() {
                closed = true
            }
        }
    }

    private class Fixture(
        val analyzer: FakeAnalyzer,
        val dao: QualityReportDao,
        val coordinator: QualityAnalysisCoordinator
    )

    private fun kotlinx.coroutines.test.TestScope.fixture(analyzer: FakeAnalyzer = FakeAnalyzer()): Fixture {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val dao = mockk<QualityReportDao>(relaxed = true)
        val cache = SpectrogramFileCache(File(temp.root, "cache"), SpectrogramFileCache.MAX_BYTES)
        return Fixture(
            analyzer,
            dao,
            QualityAnalysisCoordinator(analyzer, dao, cache, CoroutineScope(SupervisorJob() + dispatcher), dispatcher, dispatcher)
        )
    }

    @Test
    fun `a track already queued or running is ignored`() = runTest {
        val f = fixture()

        f.coordinator.enqueue(listOf(track(1), track(2), track(1)))
        f.coordinator.enqueue(listOf(track(2)))
        advanceUntilIdle()

        assertEquals(listOf("content://x/1", "content://x/2"), f.analyzer.opened)
        coVerify(exactly = 2) { f.dao.upsert(any()) }
        assertEquals(QualityRun.Idle, f.coordinator.run.value)
    }

    @Test
    fun `cancel before the worker runs analyses and writes nothing`() = runTest {
        val f = fixture()

        f.coordinator.enqueue(listOf(track(1), track(2)))
        f.coordinator.cancel()
        advanceUntilIdle()

        assertTrue(f.analyzer.opened.isEmpty())
        coVerify(exactly = 0) { f.dao.upsert(any()) }
        assertEquals(QualityRun.Idle, f.coordinator.run.value)
    }

    @Test
    fun `cancel during a step closes the session, writes nothing and drops the queue`() = runTest {
        val analyzer = FakeAnalyzer()
        val f = fixture(analyzer)
        analyzer.onStep = { _, step -> if (step == 1) f.coordinator.cancel() }

        f.coordinator.enqueue(listOf(track(1), track(2)))
        advanceUntilIdle()

        assertEquals(listOf("content://x/1"), analyzer.opened)
        assertTrue(analyzer.sessions.single().closed)
        coVerify(exactly = 0) { f.dao.upsert(any()) }
        assertEquals(QualityRun.Idle, f.coordinator.run.value)
    }

    @Test
    fun `a failing track is reported and the queue continues`() = runTest {
        val analyzer = FakeAnalyzer().apply { unreadable = setOf("content://x/1") }
        val f = fixture(analyzer)
        val seen = mutableListOf<QualityRun>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { f.coordinator.run.toList(seen) }

        f.coordinator.enqueue(listOf(track(1), track(2)))
        advanceUntilIdle()

        assertTrue(seen.contains(QualityRun.Failed(1L, QualityFailure.UNREADABLE)))
        assertEquals(listOf("content://x/1", "content://x/2"), analyzer.opened)
        coVerify(exactly = 1) { f.dao.upsert(match { it.trackId == 2L }) }
        assertTrue(analyzer.sessions.all { it.closed })
        assertEquals(QualityRun.Idle, f.coordinator.run.value)
    }

    @Test
    fun `progress reports the waiting queue and a copied partial spectrogram`() = runTest {
        val f = fixture()
        val seen = mutableListOf<QualityRun>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { f.coordinator.run.toList(seen) }

        f.coordinator.enqueue(listOf(track(1), track(2)))
        advanceUntilIdle()

        val running = seen.filterIsInstance<QualityRun.Running>().filter { it.trackId == 1L }
        assertTrue(running.all { it.queue == listOf(2L) })
        assertTrue(running.any { it.partial != null && it.progress == 0.5f })
    }

    @Test
    fun `a throwable from open is reported and the next enqueue still runs`() = runTest {
        val analyzer = object : QualityAnalyzer {
            val inner = FakeAnalyzer()
            override fun open(uri: String): QualityAnalysisSession? {
                if (uri.endsWith("/1")) throw UnsatisfiedLinkError("no native library")
                return inner.open(uri)
            }
        }
        val f = fixture(analyzer.inner)
        val coordinator = QualityAnalysisCoordinator(
            analyzer, f.dao, SpectrogramFileCache(File(temp.root, "c2"), SpectrogramFileCache.MAX_BYTES),
            CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler)),
            StandardTestDispatcher(testScheduler), StandardTestDispatcher(testScheduler)
        )

        coordinator.enqueue(listOf(track(1)))
        advanceUntilIdle()
        assertEquals(QualityRun.Failed(1L, QualityFailure.ANALYSIS_FAILED), coordinator.run.value)

        coordinator.enqueue(listOf(track(2)))
        advanceUntilIdle()

        coVerify(exactly = 1) { f.dao.upsert(match { it.trackId == 2L }) }
        assertEquals(QualityRun.Idle, coordinator.run.value)
    }

    @Test
    fun `cancel during the commit writes no row and removes the picture`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val dao = mockk<QualityReportDao>(relaxed = true)
        val cache = mockk<SpectrogramFileCache>(relaxed = true)
        val coordinator = QualityAnalysisCoordinator(
            FakeAnalyzer(), dao, cache, CoroutineScope(SupervisorJob() + dispatcher), dispatcher, dispatcher
        )
        every { cache.write(any(), any(), any()) } answers { coordinator.cancel() }

        coordinator.enqueue(listOf(track(1)))
        advanceUntilIdle()

        coVerify(exactly = 0) { dao.upsert(any()) }
        verify { cache.delete(1L) }
        assertEquals(QualityRun.Idle, coordinator.run.value)
    }

    @Test
    fun `a published failure returns to idle on cancel`() = runTest {
        val analyzer = FakeAnalyzer().apply { unreadable = setOf("content://x/1") }
        val f = fixture(analyzer)

        f.coordinator.enqueue(listOf(track(1)))
        advanceUntilIdle()
        assertEquals(QualityRun.Failed(1L, QualityFailure.UNREADABLE), f.coordinator.run.value)

        f.coordinator.cancel()
        assertEquals(QualityRun.Idle, f.coordinator.run.value)
    }

    @Test
    fun `a published failure returns to idle on the next enqueue`() = runTest {
        val analyzer = FakeAnalyzer().apply { unreadable = setOf("content://x/1") }
        val f = fixture(analyzer)

        f.coordinator.enqueue(listOf(track(1)))
        advanceUntilIdle()
        assertEquals(QualityRun.Failed(1L, QualityFailure.UNREADABLE), f.coordinator.run.value)

        f.coordinator.enqueue(listOf(track(2)))
        assertEquals(QualityRun.Idle, f.coordinator.run.value)
        advanceUntilIdle()
        assertEquals(QualityRun.Idle, f.coordinator.run.value)
    }
}
