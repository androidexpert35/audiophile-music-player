package com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq

import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * The exact frequency response of a curve: what the graph draws and what the audio must match.
 *
 * Uses the RBJ Audio EQ Cookbook formulas, so a curve means the same thing here as in the
 * tools that export ParametricEQ files.
 */
object EqResponse {
    private const val MIN_HZ = 20.0
    private const val MAX_HZ = 20_000.0
    private const val GRID_POINTS = 256

    /** Floor for a power ratio, so the exact zero of a pass filter reads as -300 dB and not -infinity. */
    private const val MIN_POWER = 1e-30

    private val grid = DoubleArray(GRID_POINTS) { index ->
        MIN_HZ * (MAX_HZ / MIN_HZ).pow(index / (GRID_POINTS - 1.0))
    }

    /**
     * Gain of a single band at one frequency, whether or not the band is enabled.
     *
     * @param band The filter to evaluate.
     * @param frequencyHz Frequency to evaluate, below half of [sampleRateHz].
     * @param sampleRateHz Rate at which the filter runs.
     * @return Gain in decibels.
     */
    fun magnitudeDb(band: EqBand, frequencyHz: Double, sampleRateHz: Int): Double =
        Biquad(band, sampleRateHz).magnitudeDb(cos(2 * PI * frequencyHz / sampleRateHz))

    /**
     * Combined gain of all contributing bands over a set of frequencies, without the preamp.
     *
     * @param bands Bands of the curve; the ones that do not contribute are skipped.
     * @param frequencies Frequencies to evaluate in hertz.
     * @param sampleRateHz Rate at which the filters run.
     * @param out Receives one gain in decibels per frequency; at least as long as [frequencies].
     */
    fun curveDb(bands: List<EqBand>, frequencies: DoubleArray, sampleRateHz: Int, out: DoubleArray) {
        out.fill(0.0, 0, frequencies.size)
        for (band in bands) {
            if (!band.isAudibleAt(sampleRateHz)) continue
            val filter = Biquad(band, sampleRateHz)
            for (index in frequencies.indices) {
                out[index] += filter.magnitudeDb(cos(2 * PI * frequencies[index] / sampleRateHz))
            }
        }
    }

    /**
     * Highest boost of the curve, never below zero.
     *
     * @param bands Bands of the curve.
     * @param sampleRateHz Rate at which the filters run.
     * @return Peak in decibels.
     */
    fun peakDb(bands: List<EqBand>, sampleRateHz: Int): Double {
        // A narrow peak can fall between two grid points, so its own summit is checked as well.
        val summits = bands.filter { it.isAudibleAt(sampleRateHz) }.map { band ->
            summitHz(band, sampleRateHz).coerceIn(MIN_HZ, minOf(MAX_HZ, sampleRateHz * EqLimits.MAX_RATE_FRACTION))
        }
        if (summits.isEmpty()) return 0.0
        val frequencies = gridBelowNyquist(sampleRateHz) + summits
        val gains = DoubleArray(frequencies.size)
        curveDb(bands, frequencies, sampleRateHz, gains)
        return gains.fold(0.0) { highest, gain -> max(highest, gain) }
    }

    /**
     * Preamp that keeps the highest boost at or below 0 dB, rounded down to a tenth.
     *
     * @param bands Bands of the curve.
     * @param sampleRateHz Rate at which the filters run.
     * @return Zero or a negative gain in decibels.
     */
    fun autoPreampDb(bands: List<EqBand>, sampleRateHz: Int): Double {
        val tenths = ceil(peakDb(bands, sampleRateHz) * 10 - 0.001)
        return if (tenths <= 0.0) 0.0 else -tenths / 10
    }

    /**
     * Average level change of the curve, used to compare it with the original at equal loudness.
     *
     * @param bands Bands of the curve.
     * @param sampleRateHz Rate at which the filters run.
     * @return Mean power gain over a logarithmic frequency axis, in decibels.
     */
    fun levelMatchDb(bands: List<EqBand>, sampleRateHz: Int): Double {
        val frequencies = gridBelowNyquist(sampleRateHz)
        val gains = DoubleArray(frequencies.size)
        curveDb(bands, frequencies, sampleRateHz, gains)
        return 10 * log10(gains.sumOf { 10.0.pow(it / 10) } / gains.size)
    }

    /** Where a band can peak: a resonant shelf does so at its poles, away from its nominal corner. */
    private fun summitHz(band: EqBand, sampleRateHz: Int): Double {
        val poleShift = when (band.type) {
            EqFilterType.LOW_SHELF -> 10.0.pow(-band.gainDb / 80.0)
            EqFilterType.HIGH_SHELF -> 10.0.pow(band.gainDb / 80.0)
            else -> return band.frequencyHz.toDouble()
        }
        // The shift applies to the analogue prototype, so it goes through the bilinear warping.
        return atan(tan(PI * band.frequencyHz / sampleRateHz) * poleShift) * sampleRateHz / PI
    }

    private fun gridBelowNyquist(sampleRateHz: Int): DoubleArray {
        val nyquist = sampleRateHz / 2.0
        if (MAX_HZ < nyquist) return grid
        return grid.copyOf(max(1, grid.count { it < nyquist }))
    }

    /** RBJ coefficients of one band, kept unnormalised because only the ratio of magnitudes matters. */
    private class Biquad(band: EqBand, sampleRateHz: Int) {
        private val b0: Double
        private val b1: Double
        private val b2: Double
        private val a0: Double
        private val a1: Double
        private val a2: Double

        init {
            val w0 = 2 * PI * band.frequencyHz / sampleRateHz
            val cosW0 = cos(w0)
            val alpha = sin(w0) / (2 * band.q)
            val a = 10.0.pow(band.gainDb / 40.0)
            val shelf = 2 * sqrt(a) * alpha
            when (band.type) {
                EqFilterType.PEAK -> {
                    b0 = 1 + alpha * a
                    b1 = -2 * cosW0
                    b2 = 1 - alpha * a
                    a0 = 1 + alpha / a
                    a1 = -2 * cosW0
                    a2 = 1 - alpha / a
                }
                EqFilterType.LOW_SHELF -> {
                    b0 = a * ((a + 1) - (a - 1) * cosW0 + shelf)
                    b1 = 2 * a * ((a - 1) - (a + 1) * cosW0)
                    b2 = a * ((a + 1) - (a - 1) * cosW0 - shelf)
                    a0 = (a + 1) + (a - 1) * cosW0 + shelf
                    a1 = -2 * ((a - 1) + (a + 1) * cosW0)
                    a2 = (a + 1) + (a - 1) * cosW0 - shelf
                }
                EqFilterType.HIGH_SHELF -> {
                    b0 = a * ((a + 1) + (a - 1) * cosW0 + shelf)
                    b1 = -2 * a * ((a - 1) + (a + 1) * cosW0)
                    b2 = a * ((a + 1) + (a - 1) * cosW0 - shelf)
                    a0 = (a + 1) - (a - 1) * cosW0 + shelf
                    a1 = 2 * ((a - 1) - (a + 1) * cosW0)
                    a2 = (a + 1) - (a - 1) * cosW0 - shelf
                }
                EqFilterType.HIGH_PASS -> {
                    b0 = (1 + cosW0) / 2
                    b1 = -(1 + cosW0)
                    b2 = (1 + cosW0) / 2
                    a0 = 1 + alpha
                    a1 = -2 * cosW0
                    a2 = 1 - alpha
                }
                EqFilterType.LOW_PASS -> {
                    b0 = (1 - cosW0) / 2
                    b1 = 1 - cosW0
                    b2 = (1 - cosW0) / 2
                    a0 = 1 + alpha
                    a1 = -2 * cosW0
                    a2 = 1 - alpha
                }
            }
        }

        fun magnitudeDb(cosW: Double): Double =
            10 * log10(max(power(b0, b1, b2, cosW) / power(a0, a1, a2, cosW), MIN_POWER))

        /** Squared magnitude of c0 + c1/z + c2/z² on the unit circle. */
        private fun power(c0: Double, c1: Double, c2: Double, cosW: Double): Double {
            val real = c0 * cosW + c1 + c2 * cosW
            val imaginary = c0 - c2
            // Rotated by one sample, which leaves the magnitude alone and avoids a second cosine.
            return real * real + imaginary * imaginary * (1 - cosW * cosW)
        }
    }
}
