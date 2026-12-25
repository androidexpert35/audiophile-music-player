package com.androidexpert35.audiophilemusicplayer.data.playback.eq

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqBand
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqCurve
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqFilterType
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqPreamp
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqResponse
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

class EqProcessorTest {

    private val peak = EqBand(1, EqFilterType.PEAK, 1_000f, 6f, 1f)

    private fun settings(vararg bands: EqBand, preamp: EqPreamp = EqPreamp.Manual(0f), isComparing: Boolean = false) =
        EqRuntimeSettings(EqCurve(bands.toList(), preamp), isComparing)

    private fun processor(rate: Int, settings: EqRuntimeSettings, channels: Int = 1) =
        EqProcessor(rate, channels).apply { setTarget(settings) }

    private fun sine(frames: Int, rate: Int, amplitude: Double, hz: Double = 1_000.0) =
        FloatArray(frames) { (amplitude * sin(2 * PI * hz * it / rate)).toFloat() }

    private fun maxStep(samples: FloatArray, from: Int = 1): Double =
        (from until samples.size).maxOf { abs(samples[it].toDouble() - samples[it - 1]) }

    /** Runs [input] through in chunks, calling [onChunk] before each one. */
    private fun EqProcessor.run(input: FloatArray, chunk: Int, onChunk: (Int) -> Unit = {}): FloatArray {
        val out = FloatArray(input.size)
        var start = 0
        while (start < input.size) {
            onChunk(start)
            val part = input.copyOfRange(start, minOf(start + chunk, input.size))
            process(part, part.size)
            part.copyInto(out, start)
            start += part.size
        }
        return out
    }

    @Test
    fun `given every filter type and rate when an impulse is processed then the response matches the drawn curve`() {
        for (rate in intArrayOf(44_100, 96_000, 192_000)) {
            for (type in EqFilterType.entries) {
                for ((frequency, q) in listOf(60f to 0.7f, 1_000f to 2f, 15_000f to 0.7f)) {
                    val band = EqBand(1, type, frequency, if (frequency == 1_000f) -9f else 6f, q)
                    // Small enough for the limiter to stay out; float still leaves ample precision.
                    val impulse = FloatArray(rate / 2).also { it[0] = 0.1f }
                    processor(rate, settings(band)).process(impulse, impulse.size)
                    for (step in 0..30) {
                        val hz = 20.0 * (0.45 * rate / 20.0).pow(step / 30.0)
                        val expected = EqResponse.magnitudeDb(band, hz, rate)
                        // Below this the float32 output itself limits what a transform can resolve.
                        if (expected < -80) continue
                        val measured = magnitudeDb(impulse, hz, rate) + 20
                        assertEquals("$type $frequency Hz Q$q at $hz Hz, rate $rate", expected, measured, 0.05)
                    }
                }
            }
        }
    }

    private fun magnitudeDb(samples: FloatArray, hz: Double, rate: Int): Double {
        var real = 0.0
        var imaginary = 0.0
        val w = 2 * PI * hz / rate
        for (n in samples.indices) {
            real += samples[n] * cos(w * n)
            imaginary -= samples[n] * sin(w * n)
        }
        return 20 * log10(hypot(real, imaginary))
    }

    @Test
    fun `given a flat curve when processed then output equals input exactly`() {
        val random = Random(1)
        val input = FloatArray(10_000) { random.nextFloat() * 2 - 1 }
        val flat = settings(peak.copy(gainDb = 0f), EqBand(2, EqFilterType.LOW_SHELF, 80f, 0f, 1f), preamp = EqPreamp.Auto)
        for (target in listOf(settings(), flat)) {
            val output = input.copyOf()
            processor(48_000, target, channels = 2).process(output, output.size / 2)
            assertArrayEquals(input, output, 0f)
        }
    }

    @Test
    fun `given a sine when the band is swept fast then no step exceeds the steady state`() {
        val rate = 44_100
        val loud = peak.copy(gainDb = 12f)
        val steady = processor(rate, settings(loud)).run(sine(rate, rate, 0.2), 512)
        val processor = processor(rate, settings(loud))
        var flip = false
        val swept = processor.run(sine(rate, rate, 0.2), 512) {
            flip = !flip
            processor.setTarget(settings(if (flip) loud.copy(frequencyHz = 9_000f, gainDb = -12f, q = 8f) else loud))
        }
        assertTrue(maxStep(swept) <= 1.5 * maxStep(steady, from = rate / 2))
    }

    @Test
    fun `given a gain change when it glides then it takes effect over tens of milliseconds`() {
        val processor = processor(48_000, settings(peak.copy(gainDb = 0f)))
        val output = processor.run(sine(24_000, 48_000, 0.1), 480) { if (it >= 4_800) processor.setTarget(settings(peak)) }
        fun levelAt(ms: Int) = (4_800 + ms * 48 until 4_800 + ms * 48 + 48).maxOf { abs(output[it]) }
        assertTrue(levelAt(4) < 0.13f)
        assertTrue(levelAt(20) in 0.13f..0.19f)
        assertEquals(0.1995f, levelAt(200), 0.001f)
    }

    @Test
    fun `given auto preamp when a boosted band is toggled then it never gets audibly louder than either setting`() {
        val boost = settings(peak.copy(gainDb = 12f), preamp = EqPreamp.Auto)
        val off = settings(peak.copy(gainDb = 12f, isEnabled = false), preamp = EqPreamp.Auto)
        val processor = processor(48_000, off)
        val output = processor.run(sine(48_000, 48_000, 0.2), 480) {
            processor.setTarget(if (it in 9_600 until 24_000) boost else off)
        }
        // 1.2 dB for a few milliseconds is the worst case, when a 12 dB boost fades out.
        assertTrue("peak ${output.maxOf { abs(it) }}", output.all { abs(it) < 0.2f * 1.15f })
    }

    @Test
    fun `given a sine when type changes and bands toggle then no step exceeds the steady state`() {
        val rate = 44_100
        val steady = processor(rate, settings(peak)).run(sine(rate, rate, 0.4), 441)
        val processor = processor(rate, settings(peak))
        val sequence = EqFilterType.entries.map { settings(peak.copy(type = it)) } +
            settings(peak.copy(isEnabled = false)) + settings(peak) + settings() + settings(peak.copy(id = 9))
        var index = 0
        val changed = processor.run(sine(rate, rate, 0.4), 1_323) { processor.setTarget(sequence[index++ % sequence.size]) }
        assertTrue(maxStep(changed) <= 1.5 * maxStep(steady, from = rate / 2))
    }

    @Test
    fun `given three bands when the middle one is removed then the result converges to the other two`() {
        val others = arrayOf(EqBand(1, EqFilterType.PEAK, 200f, 5f, 1f), EqBand(3, EqFilterType.PEAK, 5_000f, -6f, 2f))
        val input = Random(2).let { random -> FloatArray(48_000) { random.nextFloat() * 0.4f - 0.2f } }
        val reference = processor(48_000, settings(*others)).run(input, 480)
        val processor = processor(48_000, settings(others[0], peak.copy(id = 2), others[1]))
        val output = processor.run(input, 480) { if (it >= 9_600) processor.setTarget(settings(*others)) }
        // Undisturbed neighbours: once the fade and the ringing are over nothing tells them apart.
        for (i in 24_000 until 48_000) assertEquals(reference[i], output[i], 1e-5f)
    }

    @Test
    fun `given eight bands when all are replaced at once then the new ones are applied`() {
        fun bands(firstId: Int, hz: Float) = Array(8) { EqBand(firstId + it, EqFilterType.PEAK, hz * (it + 1), -1f, 1f) }
        val input = sine(48_000, 48_000, 0.5)
        val reference = processor(48_000, settings(*bands(20, 500f))).run(input, 480)
        val processor = processor(48_000, settings(*bands(1, 100f)))
        val output = processor.run(input, 480) { if (it >= 4_800) processor.setTarget(settings(*bands(20, 500f))) }
        for (i in 24_000 until 48_000) assertEquals(reference[i], output[i], 1e-5f)
    }

    @Test
    fun `given past audio when reset then the processor behaves like a new one`() {
        val input = sine(4_800, 48_000, 0.5)
        val used = processor(48_000, settings(peak)).apply { run(input, 100) }
        used.setTarget(settings(peak.copy(gainDb = -6f)))
        used.reset()
        val fresh = processor(48_000, settings(peak.copy(gainDb = -6f)))
        assertArrayEquals(fresh.run(input, 100), used.run(input, 100), 0f)
    }

    @Test
    fun `given non finite samples when processed then output stays finite and recovers`() {
        val input = sine(48_000, 48_000, 0.5)
        val reference = processor(48_000, settings(peak)).run(input, 480)
        val poisoned = input.copyOf().also {
            it[100] = Float.NaN
            it[101] = Float.POSITIVE_INFINITY
        }
        val output = processor(48_000, settings(peak)).run(poisoned, 480)
        assertTrue(output.all { it.isFinite() })
        for (i in 24_000 until 48_000) assertEquals(reference[i], output[i], 1e-6f)
    }

    @Test
    fun `given one to six channels when processed then every channel is filtered alike`() {
        val mono = sine(4_800, 48_000, 0.4)
        val reference = processor(48_000, settings(peak)).run(mono, mono.size)
        for (channels in intArrayOf(2, 6)) {
            val samples = FloatArray(mono.size * channels) { mono[it / channels] }
            processor(48_000, settings(peak), channels).process(samples, mono.size)
            for (i in samples.indices) assertEquals(reference[i / channels], samples[i], 0f)
        }
    }

    @Test
    fun `given a band near Nyquist when processed then it is left out`() {
        val input = sine(3_200, 32_000, 0.5)
        val output = processor(32_000, settings(EqBand(1, EqFilterType.PEAK, 20_000f, 12f, 1f))).run(input, 320)
        assertArrayEquals(input, output, 0f)
    }

    @Test
    fun `given a full scale signal boosted by 12 dB when processed then no sample exceeds full scale`() {
        val input = sine(48_000, 48_000, 1.0)
        val output = processor(48_000, settings(peak.copy(gainDb = 12f))).run(input, 480)
        assertTrue(output.all { abs(it) <= 1f })
        assertTrue(output.any { abs(it) > 0.9f })
    }

    @Test
    fun `given comparison when settled then the original is heard at matched level and back`() {
        val bands = arrayOf(EqBand(1, EqFilterType.LOW_SHELF, 200f, 6f, 0.7f))
        val input = sine(48_000, 48_000, 0.3)
        val gainDb = EqResponse.levelMatchDb(bands.toList(), 48_000) + EqResponse.autoPreampDb(bands.toList(), 48_000)
        val processor = processor(48_000, settings(*bands, preamp = EqPreamp.Auto))
        val steady = processor(48_000, settings(*bands, preamp = EqPreamp.Auto)).run(input, 480)
        val output = processor.run(input, 480) {
            processor.setTarget(settings(*bands, preamp = EqPreamp.Auto, isComparing = it in 4_800 until 24_000))
        }
        val gain = 10.0.pow(gainDb / 20).toFloat()
        for (i in 12_000 until 24_000) assertEquals(input[i] * gain, output[i], 1e-5f)
        for (i in 30_000 until 48_000) assertEquals(steady[i], output[i], 1e-6f)
        assertTrue(maxStep(output) <= 1.5 * maxOf(maxStep(input) * gain, maxStep(steady)))
    }
}
