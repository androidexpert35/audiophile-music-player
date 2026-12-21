package com.androidexpert35.audiophilemusicplayer.domain.usecase.quality

import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEligibility
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.domain.repository.QualityRepository
import com.tony.coreui.domain.resource.Resource
import kotlinx.coroutines.flow.first

/**
 * Starts the quality check of a track or an album when its sheet opens, or again on "Rianalizza".
 *
 * Ineligible tracks (DSD, lossy) are dropped. Without [force], tracks that already have a valid
 * report are skipped so they show their stored result at once; with it, every eligible track is
 * analysed again.
 *
 * @property qualityRepository Owner of the reports and the analysis queue.
 */
class StartQualityCheckUseCase(
    private val qualityRepository: QualityRepository
) {
    /**
     * @param tracks The track, or the album's tracks, in display order.
     * @param force Whether to re-analyse tracks that already have a valid report.
     * @return [Resource.Success] with the ids actually queued (possibly empty), or
     *   [Resource.Error] if queueing failed.
     */
    suspend operator fun invoke(tracks: List<Track>, force: Boolean = false): Resource<List<Long>> {
        val eligible = tracks.filter(QualityEligibility::isVerifiable).distinctBy { it.id }
        if (eligible.isEmpty()) return Resource.Success(emptyList())
        val toRun = if (force) {
            eligible
        } else {
            val analysed = qualityRepository.observeReports(eligible).first().keys
            eligible.filterNot { it.id in analysed }
        }
        if (toRun.isEmpty()) return Resource.Success(emptyList())
        return when (val queued = qualityRepository.enqueue(toRun)) {
            is Resource.Success -> Resource.Success(toRun.map { it.id })
            is Resource.Error -> queued
        }
    }
}
