package com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq

/**
 * Tells the listener whether the equalizer is really shaping the current track, and if not, why.
 */
sealed interface EqStatus {

    /** The equalizer is switched off, or nothing is playing. */
    data object Off : EqStatus

    /**
     * The track goes through the equalizer.
     *
     * @property bandCount Bands that contribute to the sound.
     * @property preampDb Level change applied before the output, in decibels.
     */
    data class Active(val bandCount: Int, val preampDb: Float) : EqStatus

    /** The equalizer is on, but DSD reaches the DAC as it is and cannot be filtered. */
    data object BypassedDsd : EqStatus

    /** The equalizer is on, but the DAC refused the processed format; the track plays untouched. */
    data object UnsupportedByDac : EqStatus
}
