package com.androidexpert35.audiophilemusicplayer.domain.usecase.quality

import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityReport
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.domain.repository.QualityRepository
import kotlinx.coroutines.flow.Flow

/**
 * Streams the quality verdict of one track for its sheet and menu row.
 *
 * @property qualityRepository Source of stored quality reports.
 */
class ObserveQualityReportUseCase(
    private val qualityRepository: QualityRepository
) {
    /**
     * @param track The track as currently indexed.
     * @return A flow of its valid report, or `null` while it has none.
     */
    operator fun invoke(track: Track): Flow<QualityReport?> = qualityRepository.observeReport(track)
}
