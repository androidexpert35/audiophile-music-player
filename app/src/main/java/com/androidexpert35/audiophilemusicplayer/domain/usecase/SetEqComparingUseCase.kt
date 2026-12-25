package com.androidexpert35.audiophilemusicplayer.domain.usecase

import com.androidexpert35.audiophilemusicplayer.domain.repository.EqualizerRepository
import kotlinx.coroutines.flow.StateFlow

/**
 * Lets the listener compare the equalized sound with the original at equal loudness.
 *
 * @property equalizerRepository Owner of the equalizer state.
 */
class SetEqComparingUseCase(
    private val equalizerRepository: EqualizerRepository,
) {
    /** Whether the original is being heard. */
    val isComparing: StateFlow<Boolean> get() = equalizerRepository.isComparing

    /**
     * @param isComparing Whether to hear the original.
     */
    operator fun invoke(isComparing: Boolean) = equalizerRepository.setComparing(isComparing)
}
