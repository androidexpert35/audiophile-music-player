package com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.log10
import kotlin.math.pow

class EqResponseTest {

    private val curve = listOf(
        EqBand(1, EqFilterType.LOW_SHELF, 70f, 4f, 0.7f),
        EqBand(2, EqFilterType.PEAK, 230f, -2.5f, 1.1f),
        EqBand(3, EqFilterType.PEAK, 1_400f, 1.5f, 1.2f),
        EqBand(4, EqFilterType.PEAK, 4_200f, -3.5f, 2.4f),
        EqBand(5, EqFilterType.HIGH_SHELF, 9_500f, 2.5f, 0.7f),
    )

    @Test
    fun `given the reference curve when evaluated then it matches the golden values at every rate`() {
        val frequencies = doubleArrayOf(20.0, 70.0, 230.0, 1000.0, 1400.0, 4200.0, 9500.0, 16000.0, 20000.0)
        val golden = mapOf(
            44_100 to doubleArrayOf(3.950, 1.788, -2.430, 0.737, 1.364, -3.319, 1.144, 2.436, 2.498),
            48_000 to doubleArrayOf(3.950, 1.788, -2.430, 0.738, 1.363, -3.312, 1.137, 2.405, 2.492),
            96_000 to doubleArrayOf(3.950, 1.788, -2.430, 0.738, 1.360, -3.281, 1.105, 2.234, 2.398),
        )
        golden.forEach { (rate, expected) ->
            val actual = DoubleArray(frequencies.size)
            EqResponse.curveDb(curve, frequencies, rate, actual)
            expected.indices.forEach { assertEquals("$rate Hz at ${frequencies[it]}", expected[it], actual[it], 0.01) }
        }
    }

    @Test
    fun `given a high pass when evaluated then it matches the golden values`() {
        val band = EqBand(1, EqFilterType.HIGH_PASS, 80f, 0f, 0.7071f)
        assertEquals(-24.099, EqResponse.magnitudeDb(band, 20.0, 48_000), 0.01)
        assertEquals(-4.323, EqResponse.magnitudeDb(band, 70.0, 48_000), 0.01)
        assertEquals(-0.063, EqResponse.magnitudeDb(band, 230.0, 48_000), 0.01)
    }

    @Test
    fun `given a narrow boost between grid points when auto preamp is computed then its full peak is covered`() {
        val band = EqBand(1, EqFilterType.PEAK, 1_013f, 12f, 10f)
        assertEquals(-12.0, EqResponse.autoPreampDb(listOf(band), 48_000), 1e-9)
    }

    @Test
    fun `given only cuts or no bands when auto preamp is computed then it is zero`() {
        assertEquals(0.0, EqResponse.autoPreampDb(emptyList(), 48_000), 0.0)
        assertEquals(0.0, EqResponse.autoPreampDb(listOf(curve[1]), 48_000), 0.0)
    }

    @Test
    fun `given any boost when auto preamp is applied then the curve never exceeds full scale`() {
        val peak = EqResponse.peakDb(curve, 44_100)
        val preamp = EqResponse.autoPreampDb(curve, 44_100)
        assertTrue(peak + preamp <= 0.001)
        assertTrue(peak + preamp > -0.1)
    }

    @Test
    fun `given resonant shelves when auto preamp is applied then a dense scan finds nothing above full scale`() {
        val frequencies = DoubleArray(20_000) { 20.0 * 1000.0.pow(it / 19_999.0) }
        val gains = DoubleArray(frequencies.size)
        // 0.05 dB is the margin below which the interface does not warn about clipping either.
        for (type in listOf(EqFilterType.LOW_SHELF, EqFilterType.HIGH_SHELF)) {
            for (gain in listOf(-12f, -6f, 6f, 12f)) for (hz in listOf(33f, 410f, 7_800f)) {
                val bands = listOf(EqBand(1, type, hz, gain, 10f))
                EqResponse.curveDb(bands, frequencies, 48_000, gains)
                val excess = gains.max() + EqResponse.autoPreampDb(bands, 48_000)
                assertTrue("$type $hz Hz $gain dB exceeds by $excess", excess <= 0.05)
            }
        }
    }

    @Test
    fun `given a curve when level match is computed then it is the mean power gain on a log axis`() {
        val frequencies = DoubleArray(256) { 20.0 * 1000.0.pow(it / 255.0) }
        val gains = DoubleArray(256)
        EqResponse.curveDb(curve, frequencies, 48_000, gains)
        val expected = 10 * log10(gains.map { 10.0.pow(it / 10) }.average())
        assertEquals(expected, EqResponse.levelMatchDb(curve, 48_000), 1e-9)
        assertEquals(0.0, EqResponse.levelMatchDb(emptyList(), 48_000), 0.0)
    }

    @Test
    fun `given disabled or near Nyquist bands when evaluated then they do not count`() {
        val out = DoubleArray(1)
        val disabled = EqBand(1, EqFilterType.PEAK, 1_000f, 6f, 1f, isEnabled = false)
        val tooHigh = EqBand(2, EqFilterType.LOW_SHELF, 16_000f, 6f, 1f)
        EqResponse.curveDb(listOf(disabled, tooHigh), doubleArrayOf(1_000.0), 32_000, out)
        assertEquals(0.0, out[0], 0.0)
        assertEquals(0.0, EqResponse.autoPreampDb(listOf(disabled, tooHigh), 32_000), 0.0)
    }
}
