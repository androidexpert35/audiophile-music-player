package com.androidexpert35.audiophilemusicplayer.data.playback.engine.standard

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.StreamMetadata
import androidx.media3.common.util.UnstableApi
import com.androidexpert35.audiophilemusicplayer.data.playback.eq.EqRuntimeHolder
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqBand
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqCurve
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqFilterType
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqPreamp
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqState
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/** Verifies that the Standard engine is untouched with the equalizer off and switches it live. */
@OptIn(UnstableApi::class)
class EqAudioProcessorTest {

    private val holder = EqRuntimeHolder()
    private val processor = EqAudioProcessor(holder)

    @Test
    fun `given the equalizer is off when processing then every byte is copied`() {
        for (encoding in listOf(C.ENCODING_PCM_16BIT, C.ENCODING_PCM_FLOAT)) {
            start(encoding)
            val input = Random(1).nextBytes(4_096)

            assertArrayEquals(input, process(input))
        }
    }

    @Test
    fun `given any format when configuring then 16 bit and float pass and the rest is left alone`() {
        for (encoding in listOf(C.ENCODING_PCM_16BIT, C.ENCODING_PCM_FLOAT)) {
            val format = AudioFormat(96_000, 2, encoding)
            assertEquals(format, processor.configure(format))
            assertTrue(processor.isActive)
        }
        for (encoding in listOf(C.ENCODING_PCM_24BIT, C.ENCODING_PCM_32BIT, C.ENCODING_PCM_8BIT)) {
            assertEquals(AudioFormat.NOT_SET, processor.configure(AudioFormat(96_000, 2, encoding)))
            assertFalse(processor.isActive)
        }
    }

    @Test
    fun `given a flat curve when processing 16 bit then the audio only gains dither`() {
        set(isEnabled = true)
        start(C.ENCODING_PCM_16BIT)
        val input = ShortArray(20_000) { (it % 2_000 - 1_000).toShort() }

        val errors = processShorts(input).mapIndexed { i, sample -> sample - input[i] }

        assertTrue(errors.all { abs(it) <= 1 })
        // Triangular noise of one step rounds away from the sample a quarter of the time.
        assertEquals(0.25, errors.count { it != 0 } / 20_000.0, 0.02)
        assertEquals(0.0, errors.average(), 0.02)
    }

    @Test
    fun `given a full scale track when processing 16 bit then nothing wraps around`() {
        set(isEnabled = true)
        start(C.ENCODING_PCM_16BIT)

        assertTrue(processShorts(ShortArray(2_000) { Short.MAX_VALUE }).all { it > 32_700 })
        assertTrue(processShorts(ShortArray(2_000) { Short.MIN_VALUE }).all { it < -32_700 })
    }

    @Test
    fun `given music playing when switching then it fades over 20 ms and off is a copy again`() {
        start(C.ENCODING_PCM_FLOAT)
        val steady = FloatArray(1_940) { 0.5f }
        assertArrayEquals(steady, processFloats(steady), 0f)

        set(isEnabled = true, HALVED)
        val fadeIn = processFloats(steady)
        assertEquals(0.5f, fadeIn.first(), 0.001f)
        assertEquals(0.25f, fadeIn.last(), 0.001f)
        assertSmooth(fadeIn)

        set(isEnabled = false, HALVED)
        val fadeOut = processFloats(steady)
        assertEquals(0.25f, fadeOut.first(), 0.001f)
        assertSmooth(fadeOut)
        assertArrayEquals(steady, processFloats(steady), 0f)
    }

    @Test
    fun `given 16 bit music when switched off mid chunk then the audio after the fade is untouched`() {
        set(isEnabled = true, HALVED)
        start(C.ENCODING_PCM_16BIT)
        val music = ShortArray(4_000) { (it * 7 % 9_000).toShort() }
        processShorts(music)
        set(isEnabled = false, HALVED)
        val output = processShorts(music)
        assertArrayEquals(music.copyOfRange(1_940, 4_000), output.copyOfRange(1_940, 4_000))
    }

    @Test
    fun `given the equalizer is on when a track starts then it does not fade in`() {
        set(isEnabled = true, HALVED)
        start(C.ENCODING_PCM_FLOAT)

        assertEquals(0.25f, processFloats(FloatArray(20) { 0.5f }).first(), 0.001f)
    }

    @Test
    fun `given ringing filters when seeking then nothing of the old audio is left`() {
        set(isEnabled = true, BOOSTED)
        start(C.ENCODING_PCM_FLOAT)
        processFloats(FloatArray(2_000) { 0.4f })
        assertTrue(processFloats(FloatArray(20)).any { abs(it) > 1e-4f })

        processor.flush(StreamMetadata.DEFAULT)

        assertArrayEquals(FloatArray(20), processFloats(FloatArray(20)), 0f)
    }

    @Test
    fun `given two connected tracks when the first ends then the filters run on`() {
        set(isEnabled = true, BOOSTED)
        val music = FloatArray(8_000) { 0.3f * sin(2 * PI * 300 * (it / 2) / 48_000).toFloat() }
        start(C.ENCODING_PCM_FLOAT)
        val whole = processFloats(music)

        processor.reset()
        start(C.ENCODING_PCM_FLOAT)
        val first = processFloats(music.copyOfRange(0, 4_480))
        processor.queueEndOfStream()
        start(C.ENCODING_PCM_FLOAT)
        val second = processFloats(music.copyOfRange(4_480, 8_000))

        assertArrayEquals(whole, first + second, 0f)
    }

    private fun set(isEnabled: Boolean, curve: EqCurve = EqCurve.FLAT) =
        holder.update(EqState.DEFAULT.copy(isEnabled = isEnabled, curve = curve), isComparing = false)

    private fun start(encoding: Int) {
        processor.configure(AudioFormat(48_000, 2, encoding))
        processor.flush(StreamMetadata.DEFAULT)
    }

    private fun assertSmooth(samples: FloatArray) {
        for (i in 2 until samples.size) assertTrue(abs(samples[i] - samples[i - 2]) < 0.001f)
    }

    private fun process(input: ByteArray): ByteArray {
        val buffer = ByteBuffer.allocateDirect(input.size).order(ByteOrder.nativeOrder()).put(input)
        buffer.flip()
        processor.queueInput(buffer)
        assertFalse(buffer.hasRemaining())
        val output = processor.output
        return ByteArray(output.remaining()).also { output.get(it) }
    }

    private fun processShorts(input: ShortArray): ShortArray {
        val bytes = ByteBuffer.allocate(input.size * 2).order(ByteOrder.nativeOrder())
        input.forEach { bytes.putShort(it) }
        val output = ByteBuffer.wrap(process(bytes.array())).order(ByteOrder.nativeOrder())
        return ShortArray(input.size) { output.getShort() }
    }

    private fun processFloats(input: FloatArray): FloatArray {
        val bytes = ByteBuffer.allocate(input.size * 4).order(ByteOrder.nativeOrder())
        input.forEach { bytes.putFloat(it) }
        val output = ByteBuffer.wrap(process(bytes.array())).order(ByteOrder.nativeOrder())
        return FloatArray(input.size) { output.getFloat() }
    }

    private companion object {
        val HALVED = EqCurve(emptyList(), EqPreamp.Manual(-6.0206f))
        val BOOSTED = EqCurve(listOf(EqBand(1, EqFilterType.PEAK, 300f, 9f, 2f)))
    }
}
