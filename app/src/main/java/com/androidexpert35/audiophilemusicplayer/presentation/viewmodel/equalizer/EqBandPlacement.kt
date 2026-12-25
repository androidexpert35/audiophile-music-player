package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqBand
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqFilterType
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Decides where a new band goes, so that "+" always lands in the part of the spectrum the
 * listener has not shaped yet.
 */
object EqBandPlacement {
    private const val MIN_HZ = 40f
    private const val MAX_HZ = 16_000f
    private const val DEFAULT_Q = 1f

    /**
     * Middle, on a log scale, of the widest gap between the bands, counting 40 Hz to 16 kHz.
     *
     * @param bands Bands already in the curve.
     * @return Frequency in whole hertz.
     */
    fun widestGapHz(bands: List<EqBand>): Float {
        val edges = listOf(MIN_HZ) + bands.map { it.frequencyHz.coerceIn(MIN_HZ, MAX_HZ) }.sorted() + MAX_HZ
        val (low, high) = edges.zipWithNext().maxByOrNull { (low, high) -> high / low } ?: (MIN_HZ to MAX_HZ)
        return sqrt(low * high).roundToInt().toFloat()
    }

    /** A new peak filter with an id no other band of the curve uses. */
    fun newPeak(bands: List<EqBand>, frequencyHz: Float, gainDb: Float): EqBand = EqBand(
        id = (bands.maxOfOrNull { it.id } ?: 0) + 1,
        type = EqFilterType.PEAK,
        frequencyHz = frequencyHz,
        gainDb = gainDb,
        q = DEFAULT_Q,
    )
}
