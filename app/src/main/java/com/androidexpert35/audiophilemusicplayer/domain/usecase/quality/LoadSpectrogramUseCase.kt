package com.androidexpert35.audiophilemusicplayer.domain.usecase.quality

import com.androidexpert35.audiophilemusicplayer.domain.model.quality.Spectrogram
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.domain.repository.QualityRepository
import com.tony.coreui.domain.resource.Resource

/**
 * Loads the stored spectrogram and average spectrum an analysed track's sheet draws.
 *
 * @property qualityRepository Owner of the spectrogram cache.
 */
class LoadSpectrogramUseCase(
    private val qualityRepository: QualityRepository
) {
    /**
     * @param track The analysed track.
     * @return [Resource.Success] with the spectrogram, or with `null` when the cache was evicted
     *   (a new analysis is then queued to rebuild it), or [Resource.Error] on failure.
     */
    suspend operator fun invoke(track: Track): Resource<Spectrogram?> = qualityRepository.loadSpectrogram(track)
}
