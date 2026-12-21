package com.androidexpert35.audiophilemusicplayer.domain.quality

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEligibility
import org.junit.Assert.assertEquals
import org.junit.Test

class QualityEligibilityTest {

    @Test
    fun `only pcm lossless codecs are verifiable`() {
        val verifiable = AudioCodec.entries.filter { QualityEligibility.isVerifiable(qualityFormat(codec = it)) }

        assertEquals(
            setOf(AudioCodec.FLAC, AudioCodec.ALAC, AudioCodec.WAV, AudioCodec.AIFF, AudioCodec.WMA_LOSSLESS),
            verifiable.toSet()
        )
    }

    @Test
    fun `dsd lossy and unknown tracks are not verifiable`() {
        listOf(
            AudioCodec.DSD_64, AudioCodec.DSD_128, AudioCodec.DSD_256,
            AudioCodec.MP3, AudioCodec.AAC, AudioCodec.OPUS, AudioCodec.VORBIS, AudioCodec.WMA,
            AudioCodec.UNKNOWN
        ).forEach { codec ->
            assertEquals(codec.name, false, QualityEligibility.isVerifiable(qualityTrack(1L, codec)))
        }
    }
}
