package com.androidexpert35.audiophilemusicplayer.domain.usecase

import com.androidexpert35.audiophilemusicplayer.domain.repository.EqualizerRepository

/**
 * Switches the equalizer on or off for all playback.
 *
 * @property equalizerRepository Owner of the equalizer state.
 */
class SetEqualizerEnabledUseCase(
    private val equalizerRepository: EqualizerRepository,
) {
    /**
     * @param isEnabled Whether playback goes through the equalizer.
     */
    operator fun invoke(isEnabled: Boolean) = equalizerRepository.setEnabled(isEnabled)
}
