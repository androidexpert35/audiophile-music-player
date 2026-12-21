package com.androidexpert35.audiophilemusicplayer.domain.usecase.quality

import com.androidexpert35.audiophilemusicplayer.domain.repository.QualityRepository

/**
 * Stops the background quality analysis ("Annulla"): the running track is abandoned without a
 * result and the queue is cleared.
 *
 * @property qualityRepository Owner of the analysis queue.
 */
class CancelQualityCheckUseCase(
    private val qualityRepository: QualityRepository
) {
    /** Cancels the running analysis and clears the queue; a no-op when idle. */
    operator fun invoke() = qualityRepository.cancel()
}
