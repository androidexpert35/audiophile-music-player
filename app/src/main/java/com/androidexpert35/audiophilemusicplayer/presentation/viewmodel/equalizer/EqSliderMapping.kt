package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqLimits
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Turns the frequency and Q sliders into values: both are logarithmic, so that each octave and
 * each doubling of Q get the same travel under the finger.
 */
object EqSliderMapping {
    private val frequencyRatio = EqLimits.FREQUENCY_HZ.endInclusive / EqLimits.FREQUENCY_HZ.start
    private val qRatio = EqLimits.Q.endInclusive / EqLimits.Q.start

    fun frequencyPosition(frequencyHz: Float): Float =
        log10(frequencyHz / EqLimits.FREQUENCY_HZ.start) / log10(frequencyRatio)

    fun frequencyAt(position: Float): Float =
        (EqLimits.FREQUENCY_HZ.start * frequencyRatio.pow(position)).roundToInt().toFloat()
            .coerceIn(EqLimits.FREQUENCY_HZ)

    fun qPosition(q: Float): Float = log10(q / EqLimits.Q.start) / log10(qRatio)

    fun qAt(position: Float): Float =
        ((EqLimits.Q.start * qRatio.pow(position) * 100f).roundToInt() / 100f).coerceIn(EqLimits.Q)
}
