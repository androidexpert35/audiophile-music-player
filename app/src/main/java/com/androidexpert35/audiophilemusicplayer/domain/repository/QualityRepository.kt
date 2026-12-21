package com.androidexpert35.audiophilemusicplayer.domain.repository

import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityReport
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityRun
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.Spectrogram
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.tony.coreui.domain.resource.Resource
import kotlinx.coroutines.flow.Flow

/**
 * Contract for the on-device quality check: stored verdicts, the single background analysis and
 * the cached spectrograms.
 *
 * Only *valid* reports are ever returned: same file (uri, size, duration) as the given [Track]
 * and made by the current analyzer version. Analyses run one at a time on a dedicated
 * low-priority thread and keep running when the caller goes away; they never touch playback.
 */
interface QualityRepository {

    /**
     * Observes the stored verdict of one track.
     *
     * @param track The track as currently indexed.
     * @return A flow of the valid report, or `null` while there is none.
     */
    fun observeReport(track: Track): Flow<QualityReport?>

    /**
     * Observes the stored verdicts of several tracks (an album).
     *
     * @param tracks The tracks as currently indexed.
     * @return A flow of valid reports keyed by track id; tracks without one are absent.
     */
    fun observeReports(tracks: List<Track>): Flow<Map<Long, QualityReport>>

    /**
     * Observes the background analysis.
     *
     * @return A hot, conflated flow starting with the current [QualityRun].
     */
    fun observeRun(): Flow<QualityRun>

    /**
     * Appends tracks to the analysis queue, in order. Tracks already queued or running are
     * ignored; eligibility and "already analysed" filtering are the caller's job.
     *
     * @param tracks Tracks to analyse.
     * @return [Resource.Success] once queued, or [Resource.Error] if the queue is unavailable.
     */
    suspend fun enqueue(tracks: List<Track>): Resource<Unit>

    /**
     * Stops the running analysis after its current step, writes nothing for it and clears the
     * queue. Does nothing when idle.
     */
    fun cancel()

    /**
     * Loads the cached spectrogram of an analysed track.
     *
     * A missing or unreadable cache file is not an error: the result is `null` and the
     * repository queues a new analysis of [track] to rebuild it.
     *
     * @param track The track as currently indexed.
     * @return [Resource.Success] with the spectrogram or `null`, or [Resource.Error] on failure.
     */
    suspend fun loadSpectrogram(track: Track): Resource<Spectrogram?>
}
