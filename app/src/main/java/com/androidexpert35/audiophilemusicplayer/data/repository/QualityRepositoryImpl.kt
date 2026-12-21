package com.androidexpert35.audiophilemusicplayer.data.repository

import com.androidexpert35.audiophilemusicplayer.data.local.dao.QualityReportDao
import com.androidexpert35.audiophilemusicplayer.data.local.entity.QualityReportEntity
import com.androidexpert35.audiophilemusicplayer.data.quality.QualityAnalysisCoordinator
import com.androidexpert35.audiophilemusicplayer.data.quality.QualityReportMapper
import com.androidexpert35.audiophilemusicplayer.data.quality.SpectrogramFileCache
import com.androidexpert35.audiophilemusicplayer.di.IoDispatcher
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityAnalyzerVersion
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityReport
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityRun
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.Spectrogram
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.domain.repository.QualityRepository
import com.tony.coreui.domain.resource.Resource
import com.tony.coreui.domain.resource.ResourceError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Exposes the audio quality check to the Domain: stored verdicts, the background analysis and the
 * cached spectrogram pictures.
 *
 * Owns the [QualityAnalysisCoordinator], the Room table and the spectrogram cache. A stored row
 * counts only while it still matches the indexed track and the current analyzer version; otherwise
 * it is ignored and the next analysis replaces it. Once per process, on first use, reports of
 * tracks no longer in the library are deleted together with their pictures.
 *
 * @property reportDao DAO for the `quality_reports` table.
 * @property spectrogramCache Compressed spectrogram files.
 * @property coordinator Background analysis queue.
 * @property ioDispatcher Dispatcher for file and database housekeeping.
 */
@Singleton
class QualityRepositoryImpl @Inject constructor(
    private val reportDao: QualityReportDao,
    private val spectrogramCache: SpectrogramFileCache,
    private val coordinator: QualityAnalysisCoordinator,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : QualityRepository {

    private val housekeepingLock = Mutex()

    /** Tracks whose missing picture was already re-queued in this process. */
    private val requeued = mutableSetOf<Long>()

    @Volatile
    private var housekeepingDone = false

    override fun observeReport(track: Track): Flow<QualityReport?> =
        reportDao.observeByTrackId(track.id)
            .onStart { ensureHousekeeping() }
            .map { entity -> entity?.let { QualityReportMapper.toDomain(it, track) } }
            .distinctUntilChanged()

    override fun observeReports(tracks: List<Track>): Flow<Map<Long, QualityReport>> {
        val byId = tracks.associateBy(Track::id)
        if (byId.isEmpty()) return flowOf(emptyMap())
        val rows: Flow<List<QualityReportEntity>> =
            if (byId.size > MAX_IN_LIST) reportDao.observeAll() else reportDao.observeByTrackIds(byId.keys.toList())
        return rows
            .onStart { ensureHousekeeping() }
            .map { entities ->
                buildMap {
                    for (entity in entities) {
                        val track = byId[entity.trackId] ?: continue
                        QualityReportMapper.toDomain(entity, track)?.let { put(entity.trackId, it) }
                    }
                }
            }
            .distinctUntilChanged()
    }

    override fun observeRun(): Flow<QualityRun> = coordinator.run

    override suspend fun enqueue(tracks: List<Track>): Resource<Unit> = try {
        ensureHousekeeping()
        coordinator.enqueue(tracks)
        Resource.Success(Unit)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Resource.Error(ResourceError.StorageError(error.message ?: "Unable to queue the quality check."))
    }

    override fun cancel() = coordinator.cancel()

    override suspend fun loadSpectrogram(track: Track): Resource<Spectrogram?> = try {
        ensureHousekeeping()
        val spectrogram = withContext(ioDispatcher) {
            spectrogramCache.read(track.id, QualityAnalyzerVersion.CURRENT)
        }
        // A missing picture is rebuilt in the background; the stored verdict stays valid meanwhile.
        // At most once per track and process: every rebuild writes a new report, so a key that
        // included the report would let a cache that cannot be written (or evicts at once) loop.
        if (spectrogram == null) {
            val first = synchronized(requeued) { requeued.add(track.id) }
            if (first) coordinator.enqueue(listOf(track))
        }
        Resource.Success(spectrogram)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Resource.Error(ResourceError.StorageError(error.message ?: "Unable to read the spectrogram."))
    }

    /** Sweeps orphan rows and pictures once per process; a failed sweep is retried on next use. */
    private suspend fun ensureHousekeeping() {
        if (housekeepingDone) return
        housekeepingLock.withLock {
            if (housekeepingDone) return
            try {
                withContext(ioDispatcher) {
                    reportDao.deleteOrphans()
                    spectrogramCache.retainOnly(reportDao.getTrackIds().toSet())
                }
                housekeepingDone = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Housekeeping is best effort; it must never block a verdict from showing.
            }
        }
    }

    private companion object {
        /** Stays well below SQLite's 999 bound-variable limit. */
        const val MAX_IN_LIST = 900
    }
}
