package com.androidexpert35.audiophilemusicplayer.data.scanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AlbumCoverSharingTest {

    @Test
    fun `given a cover on one track when shared then the album's other tracks get it`() {
        val files = listOf(
            file(id = 1L, albumId = -1_824_988_184L, artUri = null),
            file(id = 2L, albumId = -1_824_988_184L, artUri = "file:///cache/art_7.jpg"),
            file(id = 3L, albumId = -1_824_988_184L, artUri = null),
        )

        val result = files.withAlbumCoverOnEveryTrack()

        assertEquals(listOf(1L, 2L, 3L), result.map { it.id })
        assertEquals(List(3) { "file:///cache/art_7.jpg" }, result.map { it.artUri })
    }

    @Test
    fun `given an existing cover when shared then it is kept`() {
        val files = listOf(
            file(id = 1L, albumId = -1_824_988_184L, artUri = "file:///cache/a.jpg"),
            file(id = 2L, albumId = -1_824_988_184L, artUri = "file:///cache/b.jpg"),
        )

        val result = files.withAlbumCoverOnEveryTrack()

        assertEquals(listOf("file:///cache/a.jpg", "file:///cache/b.jpg"), result.map { it.artUri })
    }

    @Test
    fun `given untagged files or other albums when shared then no cover crosses over`() {
        val files = listOf(
            file(id = 1L, albumId = 0L, artUri = "file:///cache/none.jpg"),
            file(id = 2L, albumId = 0L, artUri = null),
            file(id = 3L, albumId = -5L, artUri = "file:///cache/unknown.jpg", album = DocumentAudioFileFactory.UNKNOWN_ALBUM),
            file(id = 4L, albumId = -5L, artUri = null, album = DocumentAudioFileFactory.UNKNOWN_ALBUM),
            file(id = 5L, albumId = 8L, artUri = null),
        )

        val result = files.withAlbumCoverOnEveryTrack()

        assertNull(result[1].artUri)
        assertNull(result[3].artUri)
        assertNull(result[4].artUri)
    }

    private fun file(id: Long, albumId: Long, artUri: String?, album: String = "Album") = ScannedAudioFile(
        id = id,
        title = "Track $id",
        artistId = 3L,
        artistName = "Artist",
        albumId = albumId,
        albumTitle = album,
        durationMs = 200_000L,
        contentUri = "content://tracks/$id",
        filePath = "/storage/emulated/0/Music/$id.mp3",
        trackNumber = id.toInt(),
        discNumber = 1,
        mimeType = "audio/mpeg",
        fileSizeBytes = 0L,
        dateAdded = 0L,
        year = 0,
        artUri = artUri,
    )
}
