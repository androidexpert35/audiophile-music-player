package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.search

import com.androidexpert35.audiophilemusicplayer.domain.model.library.RecentSearch
import com.androidexpert35.audiophilemusicplayer.domain.model.library.RecentSearchKind
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Album
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Artist
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.domain.model.track.extractNavigableArtistNames
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.toGenreFacets
import java.util.Locale

/**
 * In-memory library snapshot behind Search, with the lookups that must not run per keystroke.
 *
 * Build it off the main thread with [from]: the constructor only stores ready results.
 *
 * @property tracks All indexed tracks.
 * @property albums All indexed albums.
 * @property artists All indexed artists.
 * @property genreTiles Genres to browse, most tracks first.
 * @property artistCovers Up to four album covers per artist ID, used when there is no photo.
 */
internal class SearchCatalogue private constructor(
    val tracks: List<Track>,
    val albums: List<Album>,
    val artists: List<Artist>,
    val genreTiles: List<SearchGenreTile>,
    val artistCovers: Map<Long, List<Album>>,
    private val tracksById: Map<Long, Track>,
    private val albumsById: Map<Long, Album>,
) {

    /** Returns this snapshot with the photo of one artist; everything else is shared. */
    fun withArtistImage(artistId: Long, imageUrl: String?): SearchCatalogue = SearchCatalogue(
        tracks = tracks,
        albums = albums,
        artists = artists.map { if (it.id == artistId) it.copy(imageUrl = imageUrl) else it },
        genreTiles = genreTiles,
        artistCovers = artistCovers,
        tracksById = tracksById,
        albumsById = albumsById,
    )

    /**
     * Turns the stored history into visible rows.
     *
     * Items that left the library are skipped, so the next valid ones take their place.
     *
     * @param history Stored items, latest first.
     * @param limit Maximum number of rows.
     */
    fun resolveRecents(history: List<RecentSearch>, limit: Int): List<SearchRecentItem> =
        history.asSequence().mapNotNull(::resolve).take(limit).toList()

    private fun resolve(item: RecentSearch): SearchRecentItem? = when (item.kind) {
        RecentSearchKind.ARTIST -> artists.firstOrNull { it.name.equals(item.itemKey, ignoreCase = true) }
            ?.let(SearchRecentItem::ArtistItem)
        RecentSearchKind.ALBUM -> item.itemKey.toLongOrNull()?.let(albumsById::get)
            ?.let(SearchRecentItem::AlbumItem)
        RecentSearchKind.TRACK -> item.itemKey.toLongOrNull()?.let(tracksById::get)
            ?.let(SearchRecentItem::TrackItem)
    }

    companion object {
        /** Tiles of the artist mosaic. */
        private const val MAX_ARTIST_COVERS = 4

        /** Snapshot used until the library is loaded. */
        val EMPTY = from(emptyList(), emptyList(), emptyList())

        /** Indexes the library; call it on a background dispatcher. */
        fun from(tracks: List<Track>, albums: List<Album>, artists: List<Artist>): SearchCatalogue {
            val albumsById = albums.associateBy(Album::id)
            return SearchCatalogue(
                tracks = tracks,
                albums = albums,
                artists = artists,
                genreTiles = buildGenreTiles(tracks, albumsById),
                artistCovers = buildArtistCovers(albums, artists),
                tracksById = tracks.associateBy(Track::id),
                albumsById = albumsById,
            )
        }

        /**
         * Genres by descending track count, then name. Each tile shows the album with the most
         * tracks in the genre, preferring one that no earlier tile already shows.
         */
        private fun buildGenreTiles(
            tracks: List<Track>,
            albumsById: Map<Long, Album>,
        ): List<SearchGenreTile> {
            val usedAlbumIds = mutableSetOf<Long>()
            // The facets arrive sorted by name and the sort is stable.
            return tracks.toGenreFacets().sortedByDescending { it.trackCount }.map { facet ->
                val candidates = facet.tracks.groupingBy(Track::albumId).eachCount().entries
                    .sortedByDescending { it.value }
                    .mapNotNull { albumsById[it.key] }
                    .filter(Album::hasArtwork)
                val cover = candidates.firstOrNull { it.id !in usedAlbumIds } ?: candidates.firstOrNull()
                cover?.let { usedAlbumIds += it.id }
                SearchGenreTile(name = facet.name, cover = cover)
            }
        }

        /** Newest covers first, matched on the album credit like the artist page. */
        private fun buildArtistCovers(
            albums: List<Album>,
            artists: List<Artist>,
        ): Map<Long, List<Album>> {
            val albumsByArtist = albums.filter(Album::hasArtwork)
                .sortedByDescending(Album::year)
                .flatMap { album ->
                    extractNavigableArtistNames(album.artistName).map { it.lowercase(Locale.ROOT) to album }
                }
                .groupBy({ it.first }, { it.second })
            return artists.mapNotNull { artist ->
                albumsByArtist[artist.name.trim().lowercase(Locale.ROOT)]
                    ?.let { artist.id to it.take(MAX_ARTIST_COVERS) }
            }.toMap()
        }
    }
}

private fun Album.hasArtwork(): Boolean = !artUri.isNullOrBlank() || !remoteArtUrl.isNullOrBlank()
