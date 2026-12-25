package com.androidexpert35.audiophilemusicplayer.data.playback.engine.audiophile

import android.media.AudioFormat
import com.androidexpert35.audiophilemusicplayer.data.playback.native_.AudioFormatInfo
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** Pins the format the sink is opened with when the equalizer is off. */
class BitPerfectPipelineOutputFormatTest {

    private val format = AudioFormatInfo(
        sampleRateHz = 44_100,
        channelCount = 2,
        sourceBitDepth = 16,
        androidPcmEncoding = AudioFormat.ENCODING_PCM_16BIT,
        bytesPerSample = 2,
        durationMs = 1_000L,
        bitrateKbps = 320,
        codec = AudioCodec.MP3,
    )

    @Test
    fun `given no stage when resolving the sink format then the source format is passed on untouched`() {
        assertSame(format, pipelineOutputFormat(format, null))
        assertEquals(44_100, pipelinePlaybackClockRate(format, null, null))
    }

    @Test
    fun `given an inactive stage when resolving the sink format then the source format is passed on untouched`() {
        val stage = mockk<SueStage> { every { isActive } returns false }

        assertSame(format, pipelineOutputFormat(format, stage))
        assertEquals(44_100, pipelinePlaybackClockRate(format, null, stage))
    }

    @Test
    fun `given an active enhancer when resolving the sink format then it is float at the enhancer rate`() {
        val stage = mockk<SueStage> {
            every { isActive } returns true
            every { outputSampleRateHz } returns 88_200
        }

        assertEquals(
            format.copy(
                sampleRateHz = 88_200,
                androidPcmEncoding = AudioFormat.ENCODING_PCM_FLOAT,
                bytesPerSample = 4,
                sourceBitDepth = 32,
            ),
            pipelineOutputFormat(format, stage),
        )
        assertEquals(88_200, pipelinePlaybackClockRate(format, null, stage))
    }
}
