package com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq

/**
 * One adjustable filter of the listener's equalizer curve.
 *
 * @property id Identity that stays stable while the band is edited; unique within a curve and never shown.
 * @property type Filter shape.
 * @property frequencyHz Centre or corner frequency, within [EqLimits.FREQUENCY_HZ].
 * @property gainDb Boost or cut, within [EqLimits.GAIN_DB]; ignored when [EqFilterType.usesGain] is false.
 * @property q Filter sharpness, within [EqLimits.Q].
 * @property isEnabled Whether the band contributes to the sound.
 */
data class EqBand(
    val id: Int,
    val type: EqFilterType,
    val frequencyHz: Float,
    val gainDb: Float,
    val q: Float,
    val isEnabled: Boolean = true,
)
