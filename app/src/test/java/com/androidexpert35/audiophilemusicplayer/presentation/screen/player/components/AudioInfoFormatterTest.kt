package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.DsdOutputMode
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.DsdRate
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputStreamInfo
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class AudioInfoFormatterTest {
    @Test
    fun pcmQualityUsesOutputResolutionBeforeCodecQuality() {
        assertEquals(OutputQuality.LOSSY, quality(AudioCodec.AAC, 16, 44_100))
        assertEquals(OutputQuality.LOSSLESS, quality(AudioCodec.FLAC, 16, 48_000))
        assertEquals(OutputQuality.HI_RES, quality(AudioCodec.AAC, 24, 48_000))
        assertEquals(OutputQuality.HI_RES, quality(AudioCodec.FLAC, 16, 88_200))
    }

    @Test
    fun pcmLabelShowsOutputBitDepthAndRateEvenForLossyCodec() {
        val stream = pcm(AudioCodec.AAC, 24, 96_000, bitrateKbps = 320)
        assertEquals("24 bit · 96 kHz", AudioInfoFormatter.label(stream))
    }

    @Test
    fun pcmLabelUsesLocaleAndHandlesPartialAndUnknownValues() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.ITALY)
            assertEquals("16 bit · 44,1 kHz", AudioInfoFormatter.label(pcm(AudioCodec.FLAC, 16, 44_100)))
            assertEquals("16 bit", AudioInfoFormatter.label(pcm(AudioCodec.UNKNOWN, 16, 0)))
            assertEquals("—", AudioInfoFormatter.label(pcm(AudioCodec.UNKNOWN, 0, 0)))
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test
    fun unknownStreamHasMutedUnknownTierAndDashLabel() {
        assertEquals(OutputQuality.UNKNOWN, AudioInfoFormatter.quality(OutputStreamInfo.Unknown))
        assertEquals("—", AudioInfoFormatter.label(OutputStreamInfo.Unknown))
    }

    @Test
    fun nativeDsdShowsEffectiveRateAndIsHiRes() {
        val stream = OutputStreamInfo.Dsd(
            codec = AudioCodec.DSD_64,
            sourceContainer = "DSF",
            sourceDsdRate = DsdRate.DSD64,
            outputMode = DsdOutputMode.NativeDsd(maxRate = DsdRate.DSD64)
        )
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.ITALY)
            assertEquals("DSD64 · 2,8 MHz", AudioInfoFormatter.label(stream))
            assertEquals(OutputQuality.HI_RES, AudioInfoFormatter.quality(stream))
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test
    fun dopUsesReportedPcmCarrierRatherThanSourceRate() {
        val stream = OutputStreamInfo.Dsd(
            codec = AudioCodec.DSD_64,
            sourceContainer = "DSF",
            sourceDsdRate = DsdRate.DSD64,
            outputMode = DsdOutputMode.DoP(maxPcmRate = 176_400),
            pcmOutput = OutputStreamInfo.Dsd.PcmOutput(sampleRateHz = 176_400, bitDepth = 24)
        )
        withLocale(Locale.US) {
            assertEquals("24 bit · 176.4 kHz", AudioInfoFormatter.label(stream))
            assertEquals(OutputQuality.HI_RES, AudioInfoFormatter.quality(stream))
        }
    }

    @Test
    fun dopWithoutReportedCarrierIsUnknownAndShowsDash() {
        val stream = OutputStreamInfo.Dsd(
            codec = AudioCodec.DSD_64,
            sourceContainer = "DSF",
            sourceDsdRate = DsdRate.DSD64,
            outputMode = DsdOutputMode.DoP(maxPcmRate = 176_400),
            pcmOutput = null
        )
        assertEquals("—", AudioInfoFormatter.label(stream))
        assertEquals(OutputQuality.UNKNOWN, AudioInfoFormatter.quality(stream))
    }

    @Test
    fun resampledDsdUsesActualPcmOutputIncludingPartialData() {
        val stream = OutputStreamInfo.Dsd(
            codec = AudioCodec.DSD_128,
            sourceContainer = "DSF",
            sourceDsdRate = DsdRate.DSD128,
            outputMode = DsdOutputMode.Unsupported,
            pcmOutput = OutputStreamInfo.Dsd.PcmOutput(sampleRateHz = 88_200, bitDepth = 0)
        )
        withLocale(Locale.US) {
            assertEquals("88.2 kHz", AudioInfoFormatter.label(stream))
            assertEquals(OutputQuality.HI_RES, AudioInfoFormatter.quality(stream))
        }
    }

    @Test
    fun unsupportedDsdWithoutPcmOutputIsUnknown() {
        val stream = OutputStreamInfo.Dsd(
            codec = AudioCodec.DSD_64,
            sourceContainer = null,
            sourceDsdRate = DsdRate.DSD64,
            outputMode = DsdOutputMode.Unsupported
        )
        assertEquals("—", AudioInfoFormatter.label(stream))
        assertEquals(OutputQuality.UNKNOWN, AudioInfoFormatter.quality(stream))
    }

    private fun quality(codec: AudioCodec, depth: Int, sampleRateHz: Int) =
        AudioInfoFormatter.quality(pcm(codec, depth, sampleRateHz))

    private fun pcm(codec: AudioCodec, depth: Int, sampleRateHz: Int, bitrateKbps: Int = 0) =
        OutputStreamInfo.Pcm(codec, sampleRateHz, depth, bitrateKbps)

    private inline fun <T> withLocale(locale: Locale, block: () -> T): T {
        val previous = Locale.getDefault()
        return try {
            Locale.setDefault(locale)
            block()
        } finally {
            Locale.setDefault(previous)
        }
    }
}
