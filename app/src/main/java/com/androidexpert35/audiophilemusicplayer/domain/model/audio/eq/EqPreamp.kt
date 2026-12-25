package com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq

/** How much the signal is attenuated before the curve, so boosted bands do not exceed full scale. */
sealed interface EqPreamp {

    /** Follows the curve: lowers the level by exactly its highest boost. */
    data object Auto : EqPreamp

    /**
     * Fixed level chosen by the listener or read from an imported file.
     *
     * @property db Gain in decibels, within [EqLimits.PREAMP_DB].
     */
    data class Manual(val db: Float) : EqPreamp
}
