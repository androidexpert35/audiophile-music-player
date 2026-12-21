package com.androidexpert35.audiophilemusicplayer.domain.usecase.quality

import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityReport
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.domain.repository.QualityRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Streams the quality verdicts of an album's tracks for the album sheet and menu row.
 *
 * @property qualityRepository Source of stored quality reports.
 */
class ObserveQualityReportsUseCase(
    private val qualityRepository: QualityRepository
) {
    /**
     * @param tracks The tracks as currently indexed.
     * @return A flow of valid reports keyed by track id; an empty list emits an empty map
     *   without querying storage.
     */
    operator fun invoke(tracks: List<Track>): Flow<Map<Long, QualityReport>> =
        if (tracks.isEmpty()) flowOf(emptyMap()) else qualityRepository.observeReports(tracks)
}
