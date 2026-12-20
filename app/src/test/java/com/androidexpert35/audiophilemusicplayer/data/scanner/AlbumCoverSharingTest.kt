package com.androidexpert35.audiophilemusicplayer.data.scanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AlbumCoverSharingTest {

    @get:Rule
    val temp = TemporaryFolder()

    /** A `file://` URI to a cover that exists on disk. */
    private fun liveCover(name: String): String = temp.newFile(name).toURI().toString()

    /** A `file://` URI to a cover the OS has evicted. */
    private fun deadCover(name: String): String = temp.root.resolve("evicted/$name").toURI().toString()

    @Test
    fun `given a cover on one track when shared then the album's other tracks get it`() {
        val cover = liveCover("art_7.jpg")
        val files = listOf(
            file(id = 1L, albumId = -1_824_988_184L, artUri = null),
            file(id = 2L, albumId = -1_824_988_184L, artUri = cover),
            file(id = 3L, albumId = -1_824_988_184L, artUri = null),
        )

        val result = files.withAlbumCoverOnEveryTrack()

        assertEquals(listOf(1L, 2L, 3L), result.map { it.id })
        assertEquals(List(3) { cover }, result.map { it.artUri })
    }

    @Test
    fun `given an existing cover when shared then it is kept`() {
        val a = liveCover("a.jpg")
        val b = liveCover("b.jpg")
        val files = listOf(
            file(id = 1L, albumId = -1_824_988_184L, artUri = a),
            file(id = 2L, albumId = -1_824_988_184L, artUri = b),
        )

        val result = files.withAlbumCoverOnEveryTrack()

        assertEquals(listOf(a, b), result.map { it.artUri })
    }

    @Test
    fun `given untagged files or other albums when shared then no cover crosses over`() {
        val files = listOf(
            file(id = 1L, albumId = 0L, artUri = liveCover("none.jpg")),
            file(id = 2L, albumId = 0L, artUri = null),
            file(id = 3L, albumId = -5L, artUri = liveCover("unknown.jpg"), album = DocumentAudioFileFactory.UNKNOWN_ALBUM),
            file(id = 4L, albumId = -5L, artUri = null, album = DocumentAudioFileFactory.UNKNOWN_ALBUM),
            file(id = 5L, albumId = 8L, artUri = null),
        )

        val result = files.withAlbumCoverOnEveryTrack()

        assertNull(result[1].artUri)
        assertNull(result[3].artUri)
        assertNull(result[4].artUri)
    }

    @Test
    fun `given an evicted cover on the only track with art then it is dropped, not spread`() {
        val files = listOf(
            file(id = 1L, albumId = -7L, artUri = deadCover("album_-7.jpg")),
            file(id = 2L, albumId = -7L, artUri = null),
        )

        val result = files.withAlbumCoverOnEveryTrack()

        assertEquals(listOf<String?>(null, null), result.map { it.artUri })
    }

    @Test
    fun `given an evicted cover and a live sibling cover then the live one replaces it`() {
        val live = liveCover("album_-7.jpg")
        val files = listOf(
            file(id = 1L, albumId = -7L, artUri = deadCover("old.jpg")),
            file(id = 2L, albumId = -7L, artUri = live),
            file(id = 3L, albumId = -7L, artUri = null),
        )

        val result = files.withAlbumCoverOnEveryTrack()

        assertEquals(List(3) { live }, result.map { it.artUri })
    }

    @Test
    fun `given an evicted cover on a track without a real album then it is dropped`() {
        val files = listOf(
            file(id = 1L, albumId = 0L, artUri = deadCover("a.jpg")),
            file(id = 2L, albumId = -5L, artUri = deadCover("b.jpg"), album = DocumentAudioFileFactory.UNKNOWN_ALBUM),
        )

        assertEquals(listOf<String?>(null, null), files.withAlbumCoverOnEveryTrack().map { it.artUri })
    }

    @Test
    fun `given non-file art URIs then they are trusted as live`() {
        assertTrue("content://media/external/audio/albumart/4".isLiveArtUri())
        assertTrue("https://example.com/cover.jpg".isLiveArtUri())
        assertTrue(liveCover("x.jpg").isLiveArtUri())
        assertFalse(deadCover("x.jpg").isLiveArtUri())
        assertFalse("file://not a uri".isLiveArtUri())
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
