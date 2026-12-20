package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.search

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.library.RecentSearch
import com.androidexpert35.audiophilemusicplayer.domain.model.library.RecentSearchKind
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Album
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Artist
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchCatalogueTest {

    @Test
    fun `genres are ordered by track count then name`() {
        val catalogue = SearchCatalogue.from(
            listOf(track(1, 1, "Jazz"), track(2, 1, "folk"), track(3, 1, "Ambient"), track(4, 1, "Jazz")),
            listOf(album(1)), emptyList(),
        )
        assertEquals(listOf("Jazz", "Ambient", "folk"), catalogue.genreTiles.map { it.name })
    }

    @Test
    fun `genre cover is the album with most tracks and is not repeated while another exists`() {
        val catalogue = SearchCatalogue.from(
            tracks = listOf(
                track(1, 1, "Jazz;Folk"), track(2, 1, "Jazz;Folk"), track(3, 2, "Jazz;Folk"),
                track(4, 2, "Jazz"), track(5, 1, "Jazz"), track(6, 1, "Ambient"),
            ),
            albums = listOf(album(1), album(2)),
            artists = emptyList(),
        )
        assertEquals(listOf(2L, 1L), catalogue.genreTiles[1].covers.map { it.id })
        // Folk also prefers album 1, but Jazz already shows it; Ambient has no alternative.
        assertEquals(
            listOf("Jazz" to 1L, "Folk" to 2L, "Ambient" to 1L),
            catalogue.genreTiles.map { it.name to it.covers.first().id }
        )
    }

    @Test
    fun `albums without artwork never become a cover`() {
        val catalogue = SearchCatalogue.from(
            tracks = listOf(track(1, 1, "Jazz"), track(2, 1, "Jazz"), track(3, 2, "Jazz"), track(4, 1, "Folk")),
            albums = listOf(album(1, art = null), album(2)),
            artists = listOf(Artist(1, "Aria Lenz", 2, 4)),
        )
        assertEquals(listOf(2L), catalogue.genreTiles.first { it.name == "Jazz" }.covers.map { it.id })
        assertTrue(catalogue.genreTiles.first { it.name == "Folk" }.covers.isEmpty())
        assertEquals(listOf(2L), catalogue.artistCovers[1L]?.map { it.id })
    }

    @Test
    fun `library without genre tags has no tiles`() {
        assertTrue(SearchCatalogue.from(listOf(track(1, 1)), listOf(album(1)), emptyList()).genreTiles.isEmpty())
    }

    @Test
    fun `artist covers are the newest albums credited to the artist`() {
        val albums = (1L..9L).map { album(it, year = 2000 + it.toInt()) } + album(99, artist = "Other")
        val catalogue = SearchCatalogue.from(emptyList(), albums, listOf(Artist(1, "aria lenz", 5, 5)))
        assertEquals((9L downTo 2L).toList(), catalogue.artistCovers[1L]?.map { it.id })
    }

    @Test
    fun `an artist stored under two spellings is shown once`() {
        val catalogue = SearchCatalogue.from(emptyList(), emptyList(), listOf(Artist(7, "Aria Lenz", 1, 1)))
            .withArtistImage(7, "https://photo")
        val history = listOf("ARIA LENZ", "Aria Lenz").map { RecentSearch(RecentSearchKind.ARTIST, it) }
        val item = catalogue.resolveRecents(history, limit = 3).single() as SearchRecentItem.ArtistItem
        assertEquals("https://photo", item.artist.imageUrl)
    }

    @Test
    fun `missing recents are skipped and the next valid ones take their place`() {
        val catalogue = SearchCatalogue.from(
            listOf(track(1, 1)), listOf(album(1)), listOf(Artist(7, "Aria Lenz", 1, 1))
        )
        val history = listOf(
            RecentSearch(RecentSearchKind.TRACK, "99"),
            RecentSearch(RecentSearchKind.ALBUM, "not a number"),
            RecentSearch(RecentSearchKind.ARTIST, "Aria Lenz"),
            RecentSearch(RecentSearchKind.ALBUM, "1"),
            RecentSearch(RecentSearchKind.TRACK, "1"),
        )
        assertEquals(
            listOf("artist_7", "album_1", "track_1"),
            catalogue.resolveRecents(history, limit = 3).map { it.key }
        )
        assertEquals(listOf("artist_7"), catalogue.resolveRecents(history, limit = 1).map { it.key })
    }

    private fun track(id: Long, albumId: Long, genre: String? = null, title: String = "Track $id") = Track(
        id = id, title = title, artistName = "Aria Lenz", albumTitle = "Album $albumId",
        albumId = albumId, durationMs = 60_000L, uri = "content://tracks/$id", trackNumber = 1,
        discNumber = 1, audioFormat = AudioFormat.UNKNOWN, fileSizeBytes = 1L, dateAdded = 0L,
        genre = genre,
    )

    private fun album(id: Long, art: String? = "art$id", artist: String = "Aria Lenz", year: Int = 2020) =
        Album(id, "Album $id", artist, art, trackCount = 1, year = year)
}
