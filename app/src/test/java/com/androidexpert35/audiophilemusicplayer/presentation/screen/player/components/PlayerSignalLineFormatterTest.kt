package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.DsdRate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayerSignalLineFormatterTest {

    @Test
    fun `lossless hi res file shows codec bit depth and sample rate`() {
        val flac = AudioFormat(96_000, 24, 2, AudioCodec.FLAC, true)

        val spec = PlayerSignalLineFormatter.build(flac, 3200)
        assertEquals(PlayerQualityTag.HiRes, spec.tag)
        assertEquals("FLAC · 24-bit / 96 kHz", spec.formatText)
    }

    @Test
    fun `CD quality file keeps its fractional sample rate`() {
        val flac = AudioFormat(44_100, 16, 2, AudioCodec.FLAC, true)

        val spec = PlayerSignalLineFormatter.build(flac, null)
        assertNull(spec.tag)
        assertEquals("FLAC · 16-bit / 44,1 kHz", spec.formatText)
    }

    @Test
    fun `lossy file shows codec and indexed encoded bitrate`() {
        val mp3 = AudioFormat(48_000, 16, 2, AudioCodec.MP3, false)
        val aac = mp3.copy(codec = AudioCodec.AAC)

        val mp3Spec = PlayerSignalLineFormatter.build(mp3, 320)
        assertNull(mp3Spec.tag)
        assertEquals("MP3 · 320 kbps", mp3Spec.formatText)
        assertEquals("AAC · 256 kbps", PlayerSignalLineFormatter.build(aac, 256).formatText)
    }

    @Test
    fun `lossy file without a known bitrate shows only its codec`() {
        val mp3 = AudioFormat(44_100, 16, 2, AudioCodec.MP3, false)

        assertEquals("MP3", PlayerSignalLineFormatter.build(mp3, null).formatText)
        assertEquals("MP3", PlayerSignalLineFormatter.build(mp3, 0).formatText)
    }

    @Test
    fun `lossless file with missing bit depth shows known sample rate`() {
        val alac = AudioFormat(48_000, 0, 2, AudioCodec.ALAC, true)

        assertEquals("ALAC · 48 kHz", PlayerSignalLineFormatter.build(alac, null).formatText)
    }

    @Test
    fun `DSD file shows source rate and one bit depth`() {
        val dsf = AudioFormat(DsdRate.DSD64.sampleRateHz, 1, 2, AudioCodec.DSD_64, true)

        val spec = PlayerSignalLineFormatter.build(dsf, null)
        assertEquals(PlayerQualityTag.Dsd("DSD64"), spec.tag)
        assertEquals("1 bit · 2,8 MHz", spec.formatText)
    }

    @Test
    fun `DSD128 file indexed as DSD64 uses actual stored rate`() {
        val dsf = AudioFormat(DsdRate.DSD128.sampleRateHz, 1, 2, AudioCodec.DSD_64, true)

        val spec = PlayerSignalLineFormatter.build(dsf, null)
        assertEquals(PlayerQualityTag.Dsd("DSD128"), spec.tag)
        assertEquals("1 bit · 5,6 MHz", spec.formatText)
    }

    @Test
    fun `unknown file format produces an empty summary`() {
        val spec = PlayerSignalLineFormatter.build(AudioFormat.UNKNOWN, null)
        assertNull(spec.tag)
        assertEquals("", spec.formatText)
    }
}
