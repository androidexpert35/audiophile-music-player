package com.androidexpert35.audiophilemusicplayer.data.quality

import com.androidexpert35.audiophilemusicplayer.data.local.dao.QualityReportDao
import com.androidexpert35.audiophilemusicplayer.di.ApplicationScope
import com.androidexpert35.audiophilemusicplayer.di.IoDispatcher
import com.androidexpert35.audiophilemusicplayer.di.QualityAnalysisDispatcher
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityAnalyzerVersion
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityClassifier
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityFailure
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityRun
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.Spectrogram
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Runs the quality checks one track at a time, in the background, for as long as the process
 * lives (SPEC §8).
 *
 * Requests join a FIFO queue; a track already queued or running is ignored. Each track is analysed
 * on the dedicated [QualityAnalysisDispatcher] thread in short native steps, so cancellation is
 * noticed within one step and the running spectrogram can be published. A finished analysis is
 * classified and stored (picture first, then the Room row). Closing a sheet never cancels; only
 * [cancel] does, and it writes nothing for the interrupted track. A track that fails is reported as
 * [QualityRun.Failed] and the queue continues.
 *
 * @property analyzer Opens native analysis sessions.
 * @property reportDao Stores the finished reports.
 * @property spectrogramCache Stores the finished pictures.
 * @property scope Process-lifetime scope the worker runs in.
 * @property analysisDispatcher The dedicated analysis thread; the only place native code runs.
 * @property ioDispatcher Dispatcher for file I/O.
 */
@Singleton
class QualityAnalysisCoordinator @Inject constructor(
    private val analyzer: QualityAnalyzer,
    private val reportDao: QualityReportDao,
    private val spectrogramCache: SpectrogramFileCache,
    @ApplicationScope private val scope: CoroutineScope,
    @QualityAnalysisDispatcher private val analysisDispatcher: CoroutineDispatcher,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {

    private val lock = Any()
    private val pending = ArrayDeque<Track>()
    private var runningTrackId: Long? = null
    private var worker: Job? = null
    private val state = MutableStateFlow<QualityRun>(QualityRun.Idle)

    /** The current run: hot and conflated, starting with the present value. */
    val run: StateFlow<QualityRun> = state

    /**
     * Queues [tracks] behind the ones already waiting and starts the worker if it is idle.
     * Tracks already queued or running are skipped.
     */
    fun enqueue(tracks: List<Track>) {
        val started = synchronized(lock) {
            if (state.value is QualityRun.Failed) state.value = QualityRun.Idle
            for (track in tracks) {
                val known = track.id == runningTrackId || pending.any { it.id == track.id }
                if (!known) pending.addLast(track)
            }
            if (worker == null && pending.isNotEmpty()) {
                scope.launch(analysisDispatcher, start = CoroutineStart.LAZY) { drain() }
                    .also { worker = it }
            } else {
                null
            }
        }
        // Started outside the lock: the worker takes the same lock as its first act.
        started?.start()
    }

    /** Clears the queue and stops after the current step; nothing is written for the running track. */
    fun cancel() {
        synchronized(lock) {
            pending.clear()
            worker?.cancel()
            worker = null
            runningTrackId = null
            state.value = QualityRun.Idle
        }
    }

    private suspend fun drain() {
        val self = currentCoroutineContext()[Job]
        try {
            drainQueue(self)
        } finally {
            // Whatever ended the loop, the next enqueue must be able to start a new worker.
            synchronized(lock) {
                if (worker === self) {
                    worker = null
                    runningTrackId = null
                }
            }
        }
    }

    private suspend fun drainQueue(self: Job?) {
        var lastFailed = false
        while (true) {
            val track = synchronized(lock) {
                if (worker !== self) return
                val next = pending.removeFirstOrNull()
                if (next == null) {
                    worker = null
                    runningTrackId = null
                    if (!lastFailed) state.value = QualityRun.Idle
                } else {
                    runningTrackId = next.id
                }
                next
            } ?: return
            lastFailed = try {
                process(self, track) != null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                // Includes native link/initialisation errors; the queue must keep moving.
                fail(self, track, QualityFailure.ANALYSIS_FAILED)
                true
            }
        }
    }

    /** @return The failure, or `null` when the track was analysed and stored. */
    private suspend fun process(self: Job?, track: Track): QualityFailure? {
        publish(self, QualityRun.Running(track.id, 0f, null, waitingIds()))
        val session = analyzer.open(track.uri) ?: return fail(self, track, QualityFailure.UNREADABLE)
        val result = try {
            val cells = ByteArray(Spectrogram.COLUMNS * Spectrogram.ROWS)
            var progress: Int
            do {
                currentCoroutineContext().ensureActive()
                progress = session.step(STEP_BUDGET_MS)
                if (progress < 0) return fail(self, track, QualityFailure.ANALYSIS_FAILED)
                val columns = session.snapshot(cells)
                val partial = if (columns > 0) partialOf(track, cells) else null
                publish(
                    self,
                    QualityRun.Running(
                        trackId = track.id,
                        progress = progress.coerceAtMost(PROGRESS_DONE) / PROGRESS_DONE.toFloat(),
                        partial = partial,
                        queue = waitingIds()
                    )
                )
            } while (progress < PROGRESS_DONE)
            currentCoroutineContext().ensureActive()
            session.result()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return fail(self, track, QualityFailure.ANALYSIS_FAILED)
        } finally {
            session.close()
        }
        if (result == null) return fail(self, track, QualityFailure.ANALYSIS_FAILED)
        return try {
            store(track, result)
            null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            fail(self, track, QualityFailure.ANALYSIS_FAILED)
        }
    }

    private suspend fun store(track: Track, result: QualityAnalysisResult) {
        currentCoroutineContext().ensureActive()
        val report = QualityClassifier.classify(
            features = result.features,
            declared = track.audioFormat,
            trackId = track.id,
            analyzedAtMs = System.currentTimeMillis(),
            averageSpectrum = result.spectrogram.average,
            mirrorCoherence = result.mirrorCoherence
        )
        try {
            withContext(ioDispatcher) {
                // The picture is a convenience: if it cannot be stored it is rebuilt on demand.
                try {
                    spectrogramCache.write(track.id, result.spectrogram, QualityAnalyzerVersion.CURRENT)
                } catch (_: java.io.IOException) {
                    spectrogramCache.delete(track.id)
                }
            }
            currentCoroutineContext().ensureActive()
        } catch (cancelled: CancellationException) {
            // Cancelled between the picture and the row: leave nothing behind.
            withContext(NonCancellable + ioDispatcher) { spectrogramCache.delete(track.id) }
            throw cancelled
        }
        withContext(NonCancellable) { reportDao.upsert(QualityReportMapper.toEntity(report, track)) }
    }

    private fun partialOf(track: Track, cells: ByteArray): Spectrogram =
        Spectrogram(
            cells = cells.copyOf(),
            average = ByteArray(Spectrogram.AVERAGE_POINTS),
            nyquistHz = track.audioFormat.sampleRateHz / 2,
            durationMs = track.durationMs
        )

    private fun waitingIds(): List<Long> = synchronized(lock) { pending.map { it.id } }

    private fun fail(self: Job?, track: Track, reason: QualityFailure): QualityFailure {
        publish(self, QualityRun.Failed(track.id, reason))
        return reason
    }

    /** Publishes only for the live worker, so a cancelled one can never overwrite a newer state. */
    private fun publish(self: Job?, value: QualityRun) {
        synchronized(lock) { if (worker === self) state.value = value }
    }

    private companion object {
        const val STEP_BUDGET_MS = 100
        const val PROGRESS_DONE = NativeQualityAnalyzer.PROGRESS_DONE
    }
}
