package com.androidexpert35.audiophilemusicplayer.data.quality

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityClassifier
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityReport
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityVerdict
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.SpectralFeatures
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.Spectrogram
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Runs the real native analyzer and [QualityClassifier] on synthetic WAV files whose true origin is
 * known, so the verdict thresholds are checked against ground truth, and times a 5-minute
 * 96 kHz / 24-bit file (SPEC §6, §11).
 *
 * The files are generated here, in Kotlin, with continuous (not frame-aligned) FIR filtering.
 * Assertion messages carry the measured features so a failure shows what the analyzer saw.
 * Compile-only until run on a device; it needs the full native build (FFmpeg).
 */
@RunWith(AndroidJUnit4::class)
class QualityAnalyzerInstrumentedTest {

    private val cacheDir: File
        get() = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir

    private val created = mutableListOf<File>()

    @After
    fun cleanUp() {
        created.forEach { it.delete() }
    }

    @Test
    fun whiteNoise96k24IsAuthentic() {
        val wav = wav("noise-96k24", 96_000, 24, SECONDS) { Noise(1L, AMPLITUDE) }

        val (_, report) = analyse(wav, 96_000, 24)

        assertVerdict(QualityVerdict.AUTHENTIC, report, "white noise 96 kHz / 24 bit")
    }

    @Test
    fun noiseLowPassedAt20kHz96k24IsCdSource() {
        val wav = wav("lowpass20k-96k24", 96_000, 24, SECONDS) {
            FirFilter(Noise(2L, AMPLITUDE), lowPass(20_000.0, 96_000.0, TAPS))
        }

        val (_, report) = analyse(wav, 96_000, 24)

        assertVerdict(QualityVerdict.CD_SOURCE, report, "noise low-passed at 20 kHz, 96 kHz / 24 bit")
    }

    @Test
    fun sixteenBitPaddedInto24BitIsCdSource() {
        val wav = wav("padded-96k24", 96_000, 24, SECONDS, shiftFrom16 = true) { Noise(3L, AMPLITUDE) }

        val (_, report) = analyse(wav, 96_000, 24)

        assertVerdict(QualityVerdict.CD_SOURCE, report, "16-bit values shifted into 24 bit, 96 kHz")
    }

    @Test
    fun brickWalledNoiseWithSpectralHolesIsLikelyLossy() {
        val wav = wav("lossy-44k16", 44_100, 16, SECONDS) {
            HoleNotches(FirFilter(Noise(4L, AMPLITUDE), lowPass(16_000.0, 44_100.0, TAPS)), 44_100, SECONDS)
        }

        val (_, report) = analyse(wav, 44_100, 16)

        assertVerdict(QualityVerdict.LIKELY_LOSSY, report, "noise brick-walled at 16 kHz with holes, 44.1 kHz / 16 bit")
    }

    @Test
    fun measuresAnalysisTimeOfFiveMinute96k24Stereo() {
        val wav = wav("perf-96k24", 96_000, 24, PERF_SECONDS) { Noise(5L, AMPLITUDE) }

        val startNs = System.nanoTime()
        val (features, report) = analyse(wav, 96_000, 24)
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L

        val line = "analysed ${PERF_SECONDS}s 96 kHz/24-bit stereo in $elapsedMs ms " +
            "(verdict=${report.verdict}, frames=${features.analysedFrames})"
        Log.i("QualityAnalyzerPerf", line)
        println("QualityAnalyzerPerf: $line")
        assertTrue("analysis too short to be real: $features", features.analysedFrames > 0)
    }

    private fun assertVerdict(expected: QualityVerdict, report: QualityReport, what: String) {
        assertEquals(
            "$what: expected $expected, got ${report.verdict} (score=${report.score}, " +
                "evidence=${report.evidence}) features=${report.features}",
            expected,
            report.verdict
        )
    }

    /** Runs the native analysis to completion on [file] and classifies the measured features. */
    private fun analyse(file: File, sampleRateHz: Int, bits: Int): Pair<SpectralFeatures, QualityReport> {
        val handle = NativeQualityAnalyzer.nativeOpen(file.absolutePath)
        assertTrue("nativeOpen failed: ${NativeQualityAnalyzer.nativeConsumeLastError()}", handle != 0L)
        try {
            val deadline = System.nanoTime() + TIMEOUT_NS
            var progress: Int
            do {
                progress = NativeQualityAnalyzer.nativeStep(handle, STEP_BUDGET_MS)
                assertTrue("nativeStep error $progress", progress >= 0)
                assertTrue("analysis timed out at $progress permille", System.nanoTime() < deadline)
            } while (progress < NativeQualityAnalyzer.PROGRESS_DONE)

            val vector = FloatArray(NativeQualityAnalyzer.FEATURE_COUNT)
            val ok = NativeQualityAnalyzer.nativeResult(
                handle,
                vector,
                ByteArray(NativeQualityAnalyzer.CELL_COUNT),
                ByteArray(Spectrogram.AVERAGE_POINTS)
            )
            assertTrue("nativeResult returned false", ok)
            val features = NativeQualityAnalyzer.toSpectralFeatures(vector)
            assertNotNull("feature vector too short", features)
            val declared = AudioFormat(sampleRateHz, bits, CHANNELS, AudioCodec.WAV, isLossless = true)
            return features!! to QualityClassifier.classify(features, declared, trackId = 1L, analyzedAtMs = 0L)
        } finally {
            NativeQualityAnalyzer.nativeClose(handle)
        }
    }

    private fun wav(
        name: String,
        sampleRateHz: Int,
        bits: Int,
        seconds: Int,
        shiftFrom16: Boolean = false,
        signal: () -> Signal
    ): File {
        val file = File(cacheDir, "quality-$name.wav").also { created += it }
        writeWav(file, sampleRateHz, bits, seconds, shiftFrom16, signal())
        return file
    }

    private fun writeWav(file: File, sampleRateHz: Int, bits: Int, seconds: Int, shiftFrom16: Boolean, signal: Signal) {
        val frames = sampleRateHz.toLong() * seconds
        val bytesPerSample = bits / 8
        val dataBytes = frames * CHANNELS * bytesPerSample
        BufferedOutputStream(FileOutputStream(file), BUFFER_BYTES).use { out ->
            fun le(value: Long, bytes: Int) {
                for (i in 0 until bytes) out.write(((value shr (8 * i)) and 0xFF).toInt())
            }
            out.write("RIFF".toByteArray())
            le(36 + dataBytes, 4)
            out.write("WAVEfmt ".toByteArray())
            le(16, 4)
            le(1, 2)
            le(CHANNELS.toLong(), 2)
            le(sampleRateHz.toLong(), 4)
            le(sampleRateHz.toLong() * CHANNELS * bytesPerSample, 4)
            le((CHANNELS * bytesPerSample).toLong(), 2)
            le(bits.toLong(), 2)
            out.write("data".toByteArray())
            le(dataBytes, 4)

            val full = (1L shl (bits - 1)) - 1
            val sixteen = (1L shl 15) - 1
            for (frame in 0 until frames) {
                for (channel in 0 until CHANNELS) {
                    val x = signal.next(channel).coerceIn(-1.0, 1.0)
                    val value = if (shiftFrom16) (x * sixteen).roundToInt().toLong() shl (bits - 16) else (x * full).roundToInt().toLong()
                    for (i in 0 until bytesPerSample) out.write(((value shr (8 * i)) and 0xFF).toInt())
                }
            }
        }
    }

    /** A sample generator, advanced one sample per channel at a time (no boxing in the hot loop). */
    private abstract class Signal {
        abstract fun next(channel: Int): Double
    }

    private class Noise(seed: Long, private val amplitude: Double) : Signal() {
        private val random = Array(CHANNELS) { Random(seed * 31 + it) }
        override fun next(channel: Int): Double = (random[channel].nextDouble() * 2.0 - 1.0) * amplitude
    }

    /** Continuous streaming FIR: the delay line survives across the whole file. */
    private class FirFilter(private val source: Signal, private val taps: DoubleArray) : Signal() {
        private val size = taps.size
        private val history = Array(CHANNELS) { DoubleArray(size * 2) }
        private val position = IntArray(CHANNELS)

        override fun next(channel: Int): Double {
            val h = history[channel]
            val p = position[channel]
            val x = source.next(channel)
            h[p] = x
            h[p + size] = x
            var sum = 0.0
            val newest = p + size
            for (k in 0 until size) sum += taps[k] * h[newest - k]
            position[channel] = if (p + 1 == size) 0 else p + 1
            return sum
        }
    }

    /**
     * Cuts 250 Hz holes at random places of the 14.75-15.75 kHz band, on about 40 % of the time, each
     * a few analysis frames long and not frame-aligned, by cross-fading to a notch filter.
     */
    private class HoleNotches(private val source: Signal, sampleRateHz: Int, seconds: Int) : Signal() {
        private class Hole(val start: Long, val end: Long, val band: Int)

        private val notches = Array(BANDS) { band ->
            val f0 = 14_875.0 + band * 250.0
            Notch(f0, f0 / 250.0, sampleRateHz.toDouble())
        }
        private val state = Array(CHANNELS) { Array(BANDS) { DoubleArray(4) } }
        private val holes: List<Hole>
        private val time = LongArray(CHANNELS)
        private val index = IntArray(CHANNELS)

        init {
            val random = Random(99L)
            val total = sampleRateHz.toLong() * seconds
            val list = mutableListOf<Hole>()
            var t = random.nextLong(FRAME)
            while (t < total) {
                t += (3 + random.nextInt(5)) * FRAME + random.nextLong(FRAME)
                val length = (2 + random.nextInt(4)) * FRAME + random.nextLong(FRAME)
                list += Hole(t, t + length, random.nextInt(BANDS))
                t += length
            }
            holes = list
        }

        override fun next(channel: Int): Double {
            val x = source.next(channel)
            val now = time[channel]++
            while (index[channel] < holes.size && holes[index[channel]].end < now) index[channel]++
            val hole = holes.getOrNull(index[channel])
            var y = x
            for (band in 0 until BANDS) {
                val notched = notches[band].process(state[channel][band], x)
                if (hole != null && hole.band == band && now >= hole.start) {
                    val gate = minOf(1.0, minOf(now - hole.start, hole.end - now).toDouble() / RAMP)
                    y += gate * (notched - x)
                }
            }
            return y
        }

        private companion object {
            const val BANDS = 4
            const val FRAME = 2048L
            const val RAMP = 220.0
        }
    }

    /** RBJ notch biquad, direct form I; the caller owns the per-channel state. */
    private class Notch(f0: Double, q: Double, sampleRateHz: Double) {
        private val b0: Double
        private val b1: Double
        private val a1: Double
        private val a2: Double

        init {
            val w0 = 2.0 * PI * f0 / sampleRateHz
            val alpha = sin(w0) / (2.0 * q)
            val a0 = 1.0 + alpha
            b0 = 1.0 / a0
            b1 = -2.0 * cos(w0) / a0
            a1 = -2.0 * cos(w0) / a0
            a2 = (1.0 - alpha) / a0
        }

        /** [s] holds x[n-1], x[n-2], y[n-1], y[n-2]. */
        fun process(s: DoubleArray, x: Double): Double {
            val y = b0 * x + b1 * s[0] + b0 * s[1] - a1 * s[2] - a2 * s[3]
            s[1] = s[0]
            s[0] = x
            s[3] = s[2]
            s[2] = y
            return y
        }
    }

    /** Blackman-windowed sinc low-pass with unity gain at DC. */
    private fun lowPass(cutoffHz: Double, sampleRateHz: Double, taps: Int): DoubleArray {
        val fc = cutoffHz / sampleRateHz
        val mid = (taps - 1) / 2.0
        val h = DoubleArray(taps) { n ->
            val m = n - mid
            val sinc = if (m == 0.0) 2.0 * fc else sin(2.0 * PI * fc * m) / (PI * m)
            val window = 0.42 - 0.5 * cos(2.0 * PI * n / (taps - 1)) + 0.08 * cos(4.0 * PI * n / (taps - 1))
            sinc * window
        }
        val sum = h.sum()
        return DoubleArray(taps) { h[it] / sum }
    }

    private companion object {
        const val CHANNELS = 2
        const val SECONDS = 32
        const val PERF_SECONDS = 300
        const val TAPS = 255
        const val AMPLITUDE = 0.25
        const val STEP_BUDGET_MS = 100
        const val TIMEOUT_NS = 600_000_000_000L
        const val BUFFER_BYTES = 1 shl 20
    }
}
