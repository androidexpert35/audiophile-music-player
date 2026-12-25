package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqPreset
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqState
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqAvailability

/** What the player's menu says about the equalizer before the listener opens it. */
sealed interface PlayerEqualizerState {

    /** The equalizer is switched off, whatever is playing. */
    data object Off : PlayerEqualizerState

    /**
     * The equalizer shapes the sound.
     *
     * @property preset The preset the curve comes from; null for a curve that has none.
     */
    data class On(val preset: EqPreset?) : PlayerEqualizerState

    /** Switched on, but the current DSD track goes straight to the DAC. */
    data object PausedByDsd : PlayerEqualizerState

    /** Switched on, but the DAC refused the equalized format. */
    data object UnsupportedByDac : PlayerEqualizerState

    companion object {
        /**
         * Sums up the equalizer for one menu row.
         *
         * @param equalizer Current switch and curve.
         * @param presets Every preset the listener can choose, to name the one in use.
         * @param availability Whether the equalizer can act on the current track.
         */
        fun of(equalizer: EqState, presets: List<EqPreset>, availability: EqAvailability): PlayerEqualizerState = when {
            !equalizer.isEnabled -> Off
            availability == EqAvailability.DSD_TRANSPORT -> PausedByDsd
            availability == EqAvailability.UNSUPPORTED_BY_DAC -> UnsupportedByDac
            else -> On(presets.firstOrNull { it.id == equalizer.activePresetId })
        }
    }
}
