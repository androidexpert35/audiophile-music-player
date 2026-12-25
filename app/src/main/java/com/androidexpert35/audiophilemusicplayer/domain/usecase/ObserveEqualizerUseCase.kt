package com.androidexpert35.audiophilemusicplayer.domain.usecase

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqState
import com.androidexpert35.audiophilemusicplayer.domain.repository.EqualizerRepository
import kotlinx.coroutines.flow.StateFlow

/**
 * Follows the equalizer curve and switch as the listener changes them.
 *
 * @property equalizerRepository Owner of the equalizer state.
 */
class ObserveEqualizerUseCase(
    private val equalizerRepository: EqualizerRepository,
) {
    /**
     * @return The current equalizer state, then every change.
     */
    operator fun invoke(): StateFlow<EqState> = equalizerRepository.state
}
