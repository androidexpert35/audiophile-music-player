package com.androidexpert35.audiophilemusicplayer.data.playback.engine.audiophile

import android.media.AudioFormat
import com.androidexpert35.audiophilemusicplayer.data.playback.eq.EqProcessor
import com.androidexpert35.audiophilemusicplayer.data.playback.eq.EqRuntimeHolder
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqBand
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqCurve
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqFilterType
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqState
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sin

/** Verifies the float32 conversion and the buffers of the equalizer stage. */
class EqStageTest {

    private val holder = EqRuntimeHolder().apply { update(EqState.DEFAULT.copy(isEnabled = true), false) }
    private val stage = EqStage(sampleRateHz = 48_000, channelCount = 2, eqRuntime = holder)

    @Test
    fun `given a flat curve when processing each pcm layout then the samples come out as float32`() {
        val expected = floatArrayOf(0f, 0.5f, -1f, -0.25f)

        stage.process(direct(8) { it.putShort(0).putShort(16_384).putShort(-32_768).putShort(-8_192) }, AudioFormat.ENCODING_PCM_16BIT, 2)
        assertArrayEquals(expected, output(), 0f)

        stage.process(
            direct(12) { buffer ->
                for (sample in intArrayOf(0, 4_194_304, -8_388_608, -2_097_152)) {
                    buffer.put(sample.toByte()).put((sample shr 8).toByte()).put((sample shr 16).toByte())
                }
            },
            AudioFormat.ENCODING_PCM_24BIT_PACKED,
            2,
        )
        assertArrayEquals(expected, output(), 0f)

        stage.process(
            direct(16) { it.putInt(0).putInt(1 shl 30).putInt(Int.MIN_VALUE).putInt(-(1 shl 29)) },
            AudioFormat.ENCODING_PCM_32BIT,
            2,
        )
        assertArrayEquals(expected, output(), 0f)

        stage.process(direct(16) { b -> expected.forEach { b.putFloat(it) } }, AudioFormat.ENCODING_PCM_FLOAT, 2)
        assertArrayEquals(expected, output(), 0f)
    }

    @Test
    fun `given a 24 bit sample that needs every byte when processing then none is lost`() {
        stage.process(
            direct(6) { it.put(0x56).put(0x34).put(0x12).put(0xFF.toByte()).put(0xFF.toByte()).put(0xFF.toByte()) },
            AudioFormat.ENCODING_PCM_24BIT_PACKED,
            1,
        )

        assertArrayEquals(floatArrayOf(0x123456 / 8_388_608f, -1 / 8_388_608f), output(), 0f)
    }

    @Test
    fun `given chunks of changing size when processing then the buffer only changes to grow`() {
        val first = stage.outputBuffer
        stage.process(direct(400) {}, AudioFormat.ENCODING_PCM_16BIT, 100)
        assertSame(first, stage.outputBuffer)
        assertEquals(800, stage.outputBuffer.limit())

        stage.process(direct(40_000) {}, AudioFormat.ENCODING_PCM_16BIT, 10_000)
        val grown = stage.outputBuffer
        assertNotSame(first, grown)
        assertTrue(grown.isDirect)
        assertEquals(ByteOrder.nativeOrder(), grown.order())

        stage.process(direct(400) {}, AudioFormat.ENCODING_PCM_16BIT, 100)
        assertSame(grown, stage.outputBuffer)
        assertEquals(800, stage.outputBuffer.limit())
    }

    @Test
    fun `given a curve when processing in chunks then the result equals one uninterrupted run`() {
        holder.update(EqState.DEFAULT.copy(isEnabled = true, curve = CURVE), false)
        val input = FloatArray(2_000) { 0.4f * sin(it / 2 * 0.1).toFloat() }
        val expected = input.copyOf()
        EqProcessor(48_000, 2).apply { setTarget(holder.settings) }.process(expected, 1_000)

        val actual = FloatArray(0).toMutableList()
        for (start in input.indices step 640) {
            val chunk = input.copyOfRange(start, minOf(start + 640, input.size))
            stage.process(direct(chunk.size * 4) { b -> chunk.forEach { b.putFloat(it) } }, AudioFormat.ENCODING_PCM_FLOAT, chunk.size / 2)
            actual += output().toList()
        }

        assertArrayEquals(expected, actual.toFloatArray(), 0f)
    }

    @Test
    fun `given ringing filters when a seek resets the stage then nothing of the old audio is left`() {
        holder.update(EqState.DEFAULT.copy(isEnabled = true, curve = CURVE), false)
        val loud = direct(1_600) { b -> repeat(400) { b.putFloat(0.9f) } }
        stage.process(loud, AudioFormat.ENCODING_PCM_FLOAT, 200)
        stage.processSilence(10)
        assertTrue("the filters must be ringing", output().any { abs(it) > 1e-4f })

        stage.process(loud, AudioFormat.ENCODING_PCM_FLOAT, 200)
        stage.reset()
        stage.processSilence(10)

        assertArrayEquals(FloatArray(20), output(), 0f)
    }

    private fun output() = FloatArray(stage.outputBuffer.limit() / 4) { stage.outputBuffer.getFloat(it * 4) }

    private fun direct(bytes: Int, fill: (ByteBuffer) -> Unit): ByteBuffer =
        ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder()).also(fill)

    private companion object {
        val CURVE = EqCurve(listOf(EqBand(1, EqFilterType.PEAK, 300f, 9f, 2f)))
    }
}
