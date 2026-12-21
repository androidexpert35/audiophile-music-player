package com.androidexpert35.audiophilemusicplayer.domain.usecase.quality

import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityRun
import com.androidexpert35.audiophilemusicplayer.domain.repository.QualityRepository
import kotlinx.coroutines.flow.Flow

/**
 * Streams the progress of the background quality analysis (running track, partial
 * spectrogram, queue, failures).
 *
 * @property qualityRepository Owner of the analysis queue.
 */
class ObserveQualityRunUseCase(
    private val qualityRepository: QualityRepository
) {
    /** @return A hot flow starting with the current [QualityRun]. */
    operator fun invoke(): Flow<QualityRun> = qualityRepository.observeRun()
}
