package com.androidexpert35.audiophilemusicplayer.data.playback.engine.audiophile

import android.media.AudioFormat
import android.util.Log
import com.androidexpert35.audiophilemusicplayer.data.playback.eq.EqRuntimeHolder
import com.androidexpert35.audiophilemusicplayer.data.playback.native_.AudioFormatInfo
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Verifies that a track still plays on the USB DAC when the DAC refuses the processed format. */
class BitPerfectSessionLoaderTest {

    private val sinkRouter = mockk<BitPerfectSinkRouter>()
    private val loader = BitPerfectSessionLoader(sinkRouter, ratePolicy = mockk(), usbDacPresenceDetector = mockk())
    private val sink = mockk<AudiophileOutputSink>()
    private val eqStage = EqStage(44_100, 2, EqRuntimeHolder())
    private val refusal = IllegalStateException("no matching endpoint")

    @Before
    fun stubAndroidLog() {
        mockkStatic(Log::class)
        every { Log.i(any(), any()) } returns 0
        every { Log.w(any(), any<String>()) } returns 0
    }

    @After
    fun restoreAndroidLog() {
        unmockkStatic(Log::class)
    }

    @Test
    fun `given the equalizer when the dac accepts float then the stage feeds the sink`() {
        every { sinkRouter.createSinkForTrackFormat(FLOAT, null, PATH, null, eqStage) } returns sink

        val output = loader.openPcmOutput(FORMAT, PATH, null, eqStage)

        assertSame(sink, output.sink)
        assertSame(eqStage, output.eqStage)
        assertFalse(output.isEqRefusedByDac)
    }

    @Test
    fun `given the equalizer alone when the dac refuses then the untouched track plays and it is reported`() {
        every { sinkRouter.createSinkForTrackFormat(FLOAT, null, PATH, null, eqStage) } throws refusal
        every { sinkRouter.createSinkForTrackFormat(FORMAT, null, PATH, null, null) } returns sink

        val output = loader.openPcmOutput(FORMAT, PATH, null, eqStage)

        assertSame(sink, output.sink)
        assertNull(output.eqStage)
        assertTrue(output.isEqRefusedByDac)
    }

    @Test
    fun `given the enhancer alone when the dac refuses then the equalizer is not blamed`() {
        val sueStage = mockk<SueStage>(relaxUnitFun = true) {
            every { isActive } returns true
            every { outputSampleRateHz } returns 88_200
        }
        every { sinkRouter.createSinkForTrackFormat(any(), null, PATH, sueStage, null) } throws refusal
        every { sinkRouter.createSinkForTrackFormat(FORMAT, null, PATH, null, null) } returns sink

        val output = loader.openPcmOutput(FORMAT, PATH, sueStage, null)

        assertSame(sink, output.sink)
        assertNull(output.sueStage)
        assertFalse(output.isEqRefusedByDac)
        verify(exactly = 1) { sueStage.close() }
    }

    @Test
    fun `given no processing when the sink is refused then it is not retried`() {
        every { sinkRouter.createSinkForTrackFormat(any(), any(), any(), any(), any()) } throws refusal

        assertSame(refusal, assertThrows(IllegalStateException::class.java) { loader.openPcmOutput(FORMAT, PATH, null, null) })
        verify(exactly = 1) { sinkRouter.createSinkForTrackFormat(FORMAT, null, PATH, null, null) }
    }

    private companion object {
        const val PATH = "/proc/self/fd/42"
        val FORMAT = AudioFormatInfo(
            sampleRateHz = 44_100,
            channelCount = 2,
            sourceBitDepth = 16,
            androidPcmEncoding = AudioFormat.ENCODING_PCM_16BIT,
            bytesPerSample = 2,
            durationMs = 0L,
            bitrateKbps = 900,
            codec = AudioCodec.FLAC,
        )
        val FLOAT = FORMAT.copy(
            sourceBitDepth = 32,
            androidPcmEncoding = AudioFormat.ENCODING_PCM_FLOAT,
            bytesPerSample = 4,
        )
    }
}
