package com.androidexpert35.audiophilemusicplayer.presentation.screen.library

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryTrackSpecFormatter
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerQualityTag
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryTrackQuality
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.toLibraryTrackQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LibraryTrackSpecFormatterTest {

    private fun track(
        format: AudioFormat,
        durationMs: Long = 240_000L,
        fileSizeBytes: Long = 30_000_000L,
    ) = Track(
        id = 1L,
        title = "Blue Hour",
        artistName = "Aria Lenz",
        albumTitle = "Night Sessions",
        albumId = 1L,
        durationMs = durationMs,
        uri = "content://tracks/1",
        trackNumber = 1,
        discNumber = 1,
        audioFormat = format,
        fileSizeBytes = fileSizeBytes,
        dateAdded = 0L,
    )

    @Test
    fun `hi-res flac gets the gold tag and a bit-depth over kHz spec`() {
        val spec = LibraryTrackSpecFormatter.build(
            track(AudioFormat(96_000, 24, 2, AudioCodec.FLAC, isLossless = true))
        )
        assertEquals(PlayerQualityTag.HiRes, spec.tag)
        assertEquals("24/96 FLAC", spec.specText)
    }

    @Test
    fun `shell uses compact PCM shape and keeps DSD and lossy specs`() {
        val flac = track(AudioFormat(96_000, 24, 2, AudioCodec.FLAC, true))
        val dsd = track(AudioFormat(2_822_400, 1, 2, AudioCodec.DSD_64, true))
        val mp3 = track(AudioFormat(44_100, 0, 2, AudioCodec.MP3, false)).copy(bitrateKbps = 320)
        assertEquals("24/96", LibraryTrackSpecFormatter.build(flac, includePcmCodec = false).specText)
        assertEquals("2,8 MHz", LibraryTrackSpecFormatter.build(dsd, includePcmCodec = false).specText)
        assertEquals("MP3 320k", LibraryTrackSpecFormatter.build(mp3, includePcmCodec = false).specText)
    }

    @Test
    fun `cd quality flac is lossless with no tag and a comma decimal`() {
        val format = AudioFormat(44_100, 16, 2, AudioCodec.FLAC, isLossless = true)
        val spec = LibraryTrackSpecFormatter.build(track(format))
        assertNull(spec.tag)
        assertEquals("16/44,1 FLAC", spec.specText)
        assertEquals(LibraryTrackQuality.LOSSLESS, format.toLibraryTrackQuality())
    }

    @Test
    fun `dsd64 gets the violet rate tag and the bit clock spec`() {
        val format = AudioFormat(2_822_400, 1, 2, AudioCodec.DSD_64, isLossless = true)
        val spec = LibraryTrackSpecFormatter.build(track(format))
        assertEquals(PlayerQualityTag.Dsd("DSD64"), spec.tag)
        assertEquals("2,8 MHz", spec.specText)
        assertEquals(LibraryTrackQuality.DSD, format.toLibraryTrackQuality())
    }

    @Test
    fun `dsd128 stored under the generic dsd codec is resolved from its rate`() {
        val spec = LibraryTrackSpecFormatter.build(
            track(AudioFormat(5_644_800, 1, 2, AudioCodec.DSD_64, isLossless = true))
        )
        assertEquals(PlayerQualityTag.Dsd("DSD128"), spec.tag)
        assertEquals("5,6 MHz", spec.specText)
    }

    @Test
    fun `lossy mp3 uses indexed bitrate even with large embedded artwork`() {
        // The total file size suggests 330 kbps, but the encoded audio is 192 kbps.
        val spec = LibraryTrackSpecFormatter.build(
            track(
                AudioFormat(44_100, 0, 2, AudioCodec.MP3, isLossless = false),
                durationMs = 240_000L,
                fileSizeBytes = 9_900_000L,
            ).copy(bitrateKbps = 192)
        )
        assertNull(spec.tag)
        assertEquals("MP3 192k", spec.specText)
    }

    @Test
    fun `mp3 with no indexed bitrate shows only the codec`() {
        val format = AudioFormat(44_100, 0, 2, AudioCodec.MP3, isLossless = false)
        val spec = LibraryTrackSpecFormatter.build(track(format, fileSizeBytes = 9_900_000L))
        assertEquals("MP3", spec.specText)
    }

    @Test
    fun `unknown format is lossy with an empty spec`() {
        val spec = LibraryTrackSpecFormatter.build(track(AudioFormat.UNKNOWN, durationMs = 0L))
        assertNull(spec.tag)
        assertEquals("", spec.specText)
        assertEquals(LibraryTrackQuality.LOSSY, AudioFormat.UNKNOWN.toLibraryTrackQuality())
    }
}
