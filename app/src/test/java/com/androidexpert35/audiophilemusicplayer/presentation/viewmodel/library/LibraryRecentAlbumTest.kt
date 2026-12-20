package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryRecentAlbumTest {

    private fun track(id: Long, albumId: Long, album: String, dateAdded: Long) = Track(
        id = id,
        title = "Track $id",
        artistName = "Artist",
        albumTitle = album,
        albumId = albumId,
        durationMs = 1_000L,
        uri = "content://tracks/$id",
        trackNumber = 1,
        discNumber = 1,
        audioFormat = AudioFormat.UNKNOWN,
        fileSizeBytes = 1L,
        dateAdded = dateAdded,
    )

    @Test
    fun `albums are ordered by their newest track and listed once`() {
        val albums = listOf(
            track(1, albumId = 10, album = "Old", dateAdded = 100),
            track(2, albumId = 20, album = "New", dateAdded = 300),
            track(3, albumId = 10, album = "Old", dateAdded = 200),
            track(4, albumId = 20, album = "New", dateAdded = 250),
        ).toRecentlyAddedAlbums()

        assertEquals(listOf("New", "Old"), albums.map { it.title })
        assertEquals(listOf(2L, 3L), albums.map { it.coverTrack.id })
    }

    @Test
    fun `synthetic album ids keep same titled albums distinct`() {
        val albums = listOf(
            track(1, albumId = -10, album = "Unknown Album", dateAdded = 300),
            track(2, albumId = -20, album = "Unknown Album", dateAdded = 200),
            track(3, albumId = -10, album = "Unknown Album", dateAdded = 100),
        ).toRecentlyAddedAlbums()

        assertEquals(listOf(-10L, -20L), albums.map { it.coverTrack.albumId })
        assertEquals(listOf(1L, 2L), albums.map { it.coverTrack.id })
    }

    @Test
    fun `untagged albums fall back to the title and the limit is honoured`() {
        val albums = listOf(
            track(1, albumId = 0, album = "Loose", dateAdded = 3),
            track(2, albumId = 0, album = "loose", dateAdded = 2),
            track(3, albumId = 30, album = "Other", dateAdded = 1),
        ).toRecentlyAddedAlbums(limit = 1)

        assertEquals(listOf("Loose"), albums.map { it.title })
    }
}
