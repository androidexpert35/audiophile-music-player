package com.androidexpert35.audiophilemusicplayer.presentation.screen.library

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryTrackSpecFormatter
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.albumFormatGroups
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.albumFormatKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AlbumEditorialFormatTest {

    @Test
    fun `different resolutions within hi res remain distinct`() {
        val standard = AudioFormat(96_000, 24, 2, AudioCodec.FLAC, true)
        val higher = standard.copy(sampleRateHz = 192_000)
        val tracks = listOf(track(1, higher), track(2, standard), track(3, standard))

        val groups = tracks.albumFormatGroups()

        assertEquals(2, groups.size)
        assertEquals(standard.albumFormatKey(), groups.maxByOrNull { it.value.size }?.key)
        assertNotEquals(standard.albumFormatKey(), higher.albumFormatKey())
    }

    @Test
    fun `DSD rates remain distinct and channel count is ignored`() {
        val dsd64 = AudioFormat(2_822_400, 1, 2, AudioCodec.DSD_64, true)
        val dsd128 = AudioFormat(5_644_800, 1, 2, AudioCodec.DSD_128, true)

        assertNotEquals(dsd64.albumFormatKey(), dsd128.albumFormatKey())
        assertEquals(dsd64.albumFormatKey(), dsd64.copy(channelCount = 6).albumFormatKey())
    }

    @Test
    fun `varying lossy bitrates cannot be presented as one common spec`() {
        val mp3 = AudioFormat(44_100, 0, 2, AudioCodec.MP3, false)
        val first = track(1, mp3).copy(fileSizeBytes = 1_920_000L)
        val second = track(2, mp3).copy(fileSizeBytes = 4_800_000L)

        assertNull(LibraryTrackSpecFormatter.uniformAlbumSpec(listOf(first, second)))
        assertEquals("MP3 128k", LibraryTrackSpecFormatter.uniformAlbumSpec(listOf(first, first)))
    }

    private fun track(id: Long, format: AudioFormat) = Track(
        id = id, title = "Track $id", artistName = "Artist", albumTitle = "Album",
        albumId = 1L, durationMs = 120_000L, uri = "content://track/$id",
        trackNumber = id.toInt(), discNumber = 1, audioFormat = format,
        fileSizeBytes = 10_000_000L, dateAdded = 0L,
    )
}
