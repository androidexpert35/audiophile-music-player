package com.androidexpert35.audiophilemusicplayer.domain.usecase

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqCurve
import com.androidexpert35.audiophilemusicplayer.domain.repository.EqualizerRepository

/**
 * Applies an edit of the equalizer curve while music plays.
 *
 * @property equalizerRepository Owner of the equalizer state.
 */
class UpdateEqCurveUseCase(
    private val equalizerRepository: EqualizerRepository,
) {
    /**
     * @param curve The edited curve.
     */
    operator fun invoke(curve: EqCurve) = equalizerRepository.updateCurve(curve)

    /**
     * Restores an earlier curve together with the preset it belonged to.
     *
     * @param curve The curve to return to.
     * @param activePresetId Preset in use at that time, or null.
     */
    operator fun invoke(curve: EqCurve, activePresetId: String?) =
        equalizerRepository.updateCurve(curve, activePresetId)
}
