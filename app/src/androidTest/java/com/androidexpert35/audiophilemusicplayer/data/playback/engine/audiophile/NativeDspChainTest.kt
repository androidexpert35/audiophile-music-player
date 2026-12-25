package com.androidexpert35.audiophilemusicplayer.data.playback.engine.audiophile

import androidx.test.platform.app.InstrumentationRegistry
import com.androidexpert35.audiophilemusicplayer.data.playback.eq.EqRuntimeHolder
import com.androidexpert35.audiophilemusicplayer.data.playback.native_.FFmpegDecoder
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqBand
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqCurve
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqFilterType
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqPreamp
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

/** Exercises the packaged decoder and filter graphs through the engine's actual PCM handoff. */
class NativeDspChainTest {
    private enum class Graph { REMASTER, RESTORER, RESAMPLE }

    /** The EQ must see the remastered carrier, including the last transient. */
    @Test fun remaster() = verify(Graph.REMASTER)

    /** Force the lossy profile on identical decoded PCM to isolate the restoration graph. */
    @Test fun restorer() = verify(Graph.RESTORER)

    /** Rate conversion must feed the same EQ as the restoration paths. */
    @Test fun resample() = verify(Graph.RESAMPLE)

    /** WAV files carrying IEC 61937 bursts must never expose compressed data as PCM. */
    @Test fun compressedWavUsesAudioDecoder() {
        val env = InstrumentationRegistry.getInstrumentation()
        for (codec in listOf("ac3", "dca")) {
            val file = File.createTempFile("burst", ".wav", env.targetContext.cacheDir)
            val decoder = FFmpegDecoder()
            try {
                env.context.assets.open("iec61937/$codec.wav").use { input ->
                    file.outputStream().use { input.copyTo(it) }
                }
                val format = decoder.open(file.absolutePath)
                assertEquals(codec, format.codecName)
                val buffer = ByteBuffer.allocateDirect(4096 * format.bytesPerFrame)
                assertTrue(decoder.readNextBuffer(buffer) > 0)
            } finally {
                decoder.close()
                file.delete()
            }
        }
    }

    /** Exercise live curve changes even on emulator builds without SoXR. */
    @Test fun decoderWithLiveEq() {
        val dir = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        val file = File.createTempFile("live", ".wav", dir)
        try {
            file.writeBytes(tone())
            val output = render(file, null, EqCurve.FLAT, live = true)
            assertEquals(44100 * 2, output.size)
            assertTrue(output.all { it in -1f..1f })
            assertTrue(output.any { abs(it) > 0.99f })
        } finally {
            file.delete()
        }
    }

    private fun verify(graph: Graph) {
        val dir = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        val file = File.createTempFile("chain", ".wav", dir)
        try {
            file.writeBytes(tone())
            val reference = render(file, graph, null)
            val attenuated = render(file, graph, EqCurve(emptyList(), EqPreamp.Manual(-6f)))
            assertEquals(reference.size, attenuated.size)
            val gain = 10.0.pow(-6.0 / 20)
            val error = reference.indices.maxOf { abs(reference[it] * gain - attenuated[it]) }
            assertTrue("Maximum gain error $error", error < 0.0001)
            val rate = if (graph == Graph.REMASTER) 88200 else 48000
            val boost = listOf(EqBand(1, EqFilterType.PEAK, 1000f, 12f, 1f))
            for (preamp in listOf(EqPreamp.Auto, EqPreamp.Manual(6f))) {
                val boosted = render(file, graph, EqCurve(boost, preamp), live = preamp is EqPreamp.Manual)
                assertEquals(reference.size, boosted.size)
                assertTrue(boosted.all { it in -1f..1f })
                if (preamp is EqPreamp.Manual) {
                    assertTrue(boosted.any { abs(it) > 0.99f })
                } else {
                    // Auto should cancel the boost at its centre and attenuate distant bands.
                    fun ratio(hz: Int) = magnitude(boosted, rate, hz) / magnitude(reference, rate, hz)
                    assertEquals(1.0, ratio(1000), 0.1)
                    assertEquals(0.25, ratio(10500), 0.05)
                }
            }
            assertEquals(rate * 2, reference.size)
            val endPeak = reference.takeLast(rate / 250).maxOf { abs(it) }
            assertTrue("Missing final 2 ms, peak $endPeak", endPeak > 0.1f)
        } finally {
            file.delete()
        }
    }

    // Measure the left channel over 100 ms of steady signal before the level step.
    private fun magnitude(samples: FloatArray, rate: Int, hz: Int): Double {
        var real = 0.0
        var imaginary = 0.0
        for (frame in rate / 2 until rate / 2 + rate / 10) {
            val phase = 2 * PI * hz * frame / rate
            real += samples[2 * frame] * cos(phase)
            imaginary += samples[2 * frame] * sin(phase)
        }
        return hypot(real, imaginary)
    }

    private fun render(file: File, graph: Graph?, curve: EqCurve?, live: Boolean = false): FloatArray {
        val decoder = FFmpegDecoder()
        try {
            val format = decoder.open(file.absolutePath)
            val input = BitPerfectTransportBuffers().apply { ensureFor(format, null) }.pcmReadView
            val result = FloatArray(200000)
            var size = 0
            fun append(payload: PcmWritePayload?) {
                if (payload == null) return
                val count = payload.bytesToWrite / Float.SIZE_BYTES
                payload.buffer.asFloatBuffer().get(result, size, count)
                size += count
            }
            val enhancer = if (graph == null) null else SueStage(
                format.androidPcmEncoding, 2, 44100, 48000, SueCodecTier.TIER_LOW, 128,
                isLossy = graph == Graph.RESTORER,
                isLosslessSource = graph == Graph.REMASTER,
                isForce48kResampleOnly = graph == Graph.RESAMPLE,
                replayGainDb = decoder.getReplayGainDb(),
            )
            enhancer.use { stage ->
                if (stage != null) {
                    assertTrue(stage.initFailureReason, stage.isActive)
                }
                val runtime = EqRuntimeHolder()
                val eq = curve?.let {
                    runtime.update(EqState.DEFAULT.copy(isEnabled = true, curve = it), false)
                    EqStage(stage?.outputSampleRateHz ?: format.sampleRateHz, 2, runtime)
                }
                var block = 0
                while (true) {
                    input.clear()
                    val bytes = decoder.readNextBuffer(input)
                    check(bytes >= 0)
                    if (bytes == 0) break
                    if (live && ++block % 8 == 0) {
                        val next = if (block % 16 == 0) EqCurve.FLAT else
                            EqCurve(emptyList(), EqPreamp.Manual(6f))
                        runtime.update(EqState.DEFAULT.copy(isEnabled = true, curve = next), false)
                    }
                    append(preparePcmWritePayload(input, bytes, format, stage, eq))
                }
                append(drainPcmTail(stage, eq))
            }
            return result.copyOf(size)
        } finally {
            decoder.close()
        }
    }

    // One second of stereo PCM, with a quiet gap before a marker in the final 2 ms.
    private fun tone(): ByteArray {
        val bytes = 44100 * 4
        val wav = ByteBuffer.allocate(44 + bytes).order(ByteOrder.LITTLE_ENDIAN)
        wav.put("RIFF".toByteArray()).putInt(bytes + 36).put("WAVEfmt ".toByteArray())
        wav.putInt(16).putShort(1).putShort(2).putInt(44100).putInt(bytes)
        wav.putShort(4).putShort(16).put("data".toByteArray()).putInt(bytes)
        repeat(44100) { frame ->
            // Three adjacent occupied bands below a sharp cutoff engage the SUE detector.
            // A level step after two crest windows also exercises the remaster expander.
            val amplitude = when (frame) {
                in 42000 until 44012 -> 0
                in 35500 until 36500 -> 25000
                else -> 18000
            }
            val phase = 2 * PI * frame / 44100
            val treble = sin(9500 * phase) + sin(10500 * phase) + sin(11500 * phase)
            val sample = (amplitude * (sin(1000 * phase) + 0.08 * treble)).toInt().toShort()
            wav.putShort(sample).putShort(sample)
        }
        return wav.array()
    }
}
