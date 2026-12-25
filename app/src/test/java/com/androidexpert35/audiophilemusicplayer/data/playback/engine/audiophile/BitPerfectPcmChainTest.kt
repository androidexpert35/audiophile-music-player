package com.androidexpert35.audiophilemusicplayer.data.playback.engine.audiophile

import android.media.AudioFormat
import android.util.Log
import com.androidexpert35.audiophilemusicplayer.data.playback.eq.EqRuntimeHolder
import com.androidexpert35.audiophilemusicplayer.data.playback.native_.AudioFormatInfo
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqBand
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqCurve
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqFilterType
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqPreamp
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqState
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Verifies the order of the processing stages and every place that decides between raw and float output. */
class BitPerfectPcmChainTest {

    /** A manual preamp of -6 dB: a gain that is easy to recognise in the output. */
    private val holder = EqRuntimeHolder().apply {
        update(EqState.DEFAULT.copy(isEnabled = true, curve = EqCurve(emptyList(), EqPreamp.Manual(-6f))), false)
    }
    private val gain = 0.50118723f
    private val pcm = ByteBuffer.allocateDirect(1_024).order(ByteOrder.nativeOrder())

    @Before
    fun stubAndroidLog() {
        mockkStatic(Log::class)
        every { Log.w(any(), any<String>()) } returns 0
    }

    @After
    fun restoreAndroidLog() {
        unmockkStatic(Log::class)
    }

    @Test
    fun `given no stage when preparing a chunk then the decoder buffer itself is written`() {
        fillPcm(1_000, -1_000)
        val before = ByteArray(4) { pcm.get(it) }

        val payload = preparePcmWritePayload(pcm, 4, FORMAT, sueStage = null, eqStage = null)

        assertSame(pcm, payload?.buffer)
        assertEquals(4, payload?.bytesToWrite)
        assertEquals(0, pcm.position())
        assertArrayEquals(before, ByteArray(4) { pcm.get(it) })
    }

    @Test
    fun `given the enhancer alone when preparing a chunk then its own buffer is written`() {
        val sue = sueStage(frames = 1, 0.1f, 0.2f)

        val payload = preparePcmWritePayload(pcm, 4, FORMAT, sue, eqStage = null)

        assertSame(sue.outputBuffer, payload?.buffer)
        assertEquals(8, payload?.bytesToWrite)
    }

    @Test
    fun `given the equalizer alone when preparing a chunk then the decoder samples are equalized`() {
        fillPcm(16_384, -8_192)

        val payload = preparePcmWritePayload(pcm, 4, FORMAT, null, EqStage(44_100, 2, holder))

        assertArrayEquals(floatArrayOf(0.5f * gain, -0.25f * gain), payload.floats(), 1e-6f)
    }

    @Test
    fun `given both stages when preparing a chunk then the enhancer output is equalized`() {
        val payload = preparePcmWritePayload(pcm, 4, FORMAT, sueStage(1, 0.4f, -0.8f), EqStage(88_200, 2, holder))

        assertArrayEquals(floatArrayOf(0.4f * gain, -0.8f * gain), payload.floats(), 1e-6f)
    }

    @Test
    fun `given the enhancer is warming up when preparing a chunk then nothing is written`() {
        assertNull(preparePcmWritePayload(pcm, 4, FORMAT, sueStage(0), EqStage(88_200, 2, holder)))
    }

    @Test
    fun `given the enhancer fails when its rate is the source rate then the decoder samples are equalized`() {
        fillPcm(16_384, 16_384)

        val payload = preparePcmWritePayload(pcm, 4, FORMAT, sueStage(-1), EqStage(44_100, 2, holder))

        assertArrayEquals(floatArrayOf(0.5f * gain, 0.5f * gain), payload.floats(), 1e-6f)
    }

    @Test
    fun `given the enhancer fails when it was also converting the rate then the chunk is silent`() {
        fillPcm(16_384, 16_384)

        val payload = preparePcmWritePayload(pcm, 4, FORMAT, sueStage(-1), EqStage(88_200, 2, holder))

        assertArrayEquals(FloatArray(4), payload.floats(), 0f)
    }

    @Test
    fun `given a tail at the end of the track when draining then it goes through the equalizer`() {
        val sue = sueStage(frames = 1, 0.4f, -0.8f)

        assertArrayEquals(floatArrayOf(0.4f * gain, -0.8f * gain), drainPcmTail(sue, EqStage(88_200, 2, holder)).floats(), 1e-6f)
        assertSame(sue.outputBuffer, drainPcmTail(sue, eqStage = null)?.buffer)
        assertNull(drainPcmTail(sueStage(0), EqStage(88_200, 2, holder)))
        assertNull(drainPcmTail(null, EqStage(44_100, 2, holder)))
    }

    @Test
    fun `given each mix of stages when choosing the sink format then only processed tracks are float`() {
        val eq = EqStage(44_100, 2, holder)
        val sue = sueStage(frames = 1)
        val inactiveSue = mockk<SueStage> { every { isActive } returns false }

        assertSame(FORMAT, pipelineOutputFormat(FORMAT, null, null))
        assertFloatAt(44_100, pipelineOutputFormat(FORMAT, null, eq))
        assertFloatAt(44_100, pipelineOutputFormat(FORMAT, inactiveSue, eq))
        assertFloatAt(88_200, pipelineOutputFormat(FORMAT, sue, null))
        assertFloatAt(88_200, pipelineOutputFormat(FORMAT, sue, eq))
    }

    @Test
    fun `given the equalizer is off when building its stage then there is none`() {
        assertNull(buildEqStageIfNeeded(FORMAT, sueStage(1), eqRuntime = null))
        assertEquals(88_200, buildEqStageIfNeeded(FORMAT, sueStage(1), holder)?.sampleRateHz)
        assertEquals(44_100, buildEqStageIfNeeded(FORMAT, null, holder)?.sampleRateHz)
    }

    @Test
    fun `given a gapless follower when comparing carriers then every stage has to match`() {
        val eq = EqStage(44_100, 2, holder)
        val sue = sueStage(1)

        assertTrue(sharesCarrierWithNext(null, null, nextUsesSueStage = false, nextUsesEqStage = false))
        assertTrue(sharesCarrierWithNext(null, eq, nextUsesSueStage = false, nextUsesEqStage = true))
        assertTrue(sharesCarrierWithNext(sue, eq, nextUsesSueStage = true, nextUsesEqStage = true))
        assertFalse(sharesCarrierWithNext(null, eq, nextUsesSueStage = false, nextUsesEqStage = false))
        assertFalse(sharesCarrierWithNext(null, null, nextUsesSueStage = false, nextUsesEqStage = true))
        // Both are float, but at 44.1 and 88.2 kHz.
        assertFalse(sharesCarrierWithNext(null, eq, nextUsesSueStage = true, nextUsesEqStage = true))
    }

    @Test
    fun `given a gapless join when the format is the same then the filters keep running`() {
        holder.update(
            EqState.DEFAULT.copy(isEnabled = true, curve = EqCurve(listOf(EqBand(1, EqFilterType.PEAK, 300f, 9f, 2f)))),
            false,
        )
        val stage = EqStage(44_100, 2, holder)

        assertSame(stage, continueEqStage(stage, FORMAT, null, holder))
        assertNull(continueEqStage(null, FORMAT, null, holder))

        val rebuilt = continueEqStage(stage, FORMAT, sueStage(1), holder)
        assertNotSame(stage, rebuilt)
        assertEquals(88_200, rebuilt?.sampleRateHz)
        // The enhancer of the next track failed to start: the sink still runs at the old rate.
        assertSame(stage, continueEqStage(stage, FORMAT.copy(sampleRateHz = 22_050), null, holder))
    }

    private fun assertFloatAt(rateHz: Int, format: AudioFormatInfo) {
        assertEquals(rateHz, format.sampleRateHz)
        assertEquals(AudioFormat.ENCODING_PCM_FLOAT, format.androidPcmEncoding)
        assertEquals(4, format.bytesPerSample)
    }

    private fun fillPcm(vararg samples: Int) {
        pcm.clear()
        samples.forEach { pcm.putShort(it.toShort()) }
    }

    private fun sueStage(frames: Int, vararg samples: Float): SueStage {
        val buffer = ByteBuffer.allocateDirect(maxOf(8, samples.size * 4)).order(ByteOrder.nativeOrder())
        samples.forEach { buffer.putFloat(it) }
        buffer.position(0)
        return mockk {
            every { isActive } returns true
            every { outputSampleRateHz } returns 88_200
            every { outputBuffer } returns buffer
            every { process(any(), any()) } returns frames
            every { flush() } returns frames
        }
    }

    private fun PcmWritePayload?.floats(): FloatArray {
        val payload = requireNotNull(this)
        return FloatArray(payload.bytesToWrite / 4) { payload.buffer.getFloat(it * 4) }
    }

    private companion object {
        val FORMAT = AudioFormatInfo(
            sampleRateHz = 44_100,
            channelCount = 2,
            sourceBitDepth = 16,
            androidPcmEncoding = AudioFormat.ENCODING_PCM_16BIT,
            bytesPerSample = 2,
            durationMs = 0L,
            bitrateKbps = 320,
            codec = AudioCodec.MP3,
        )
    }
}
