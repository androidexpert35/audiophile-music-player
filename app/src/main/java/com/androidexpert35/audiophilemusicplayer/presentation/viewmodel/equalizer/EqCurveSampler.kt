package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqBand
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqLimits
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqResponse
import kotlin.math.pow

/**
 * The points the graph draws: the exact response of the curve at evenly spaced positions across
 * the plot, at the rate the audio is processed.
 */
object EqCurveSampler {
    private const val POINTS = 240
    private const val NYQUIST_GUARD = 0.499

    private val frequencies = DoubleArray(POINTS) { index ->
        val x = index * EqGraphGeometry.WIDTH / (POINTS - 1)
        EqLimits.FREQUENCY_HZ.start * 10.0.pow(3.0 * (x - EqGraphGeometry.X_START) / EqGraphGeometry.X_SPAN)
    }

    /** Gain in decibels of [bands] at each position, left edge to right edge. */
    fun sample(bands: List<EqBand>, sampleRateHz: Int): DoubleArray {
        val limit = sampleRateHz * NYQUIST_GUARD
        val inRange = DoubleArray(POINTS) { frequencies[it].coerceAtMost(limit) }
        return DoubleArray(POINTS).also { EqResponse.curveDb(bands, inRange, sampleRateHz, it) }
    }
}
