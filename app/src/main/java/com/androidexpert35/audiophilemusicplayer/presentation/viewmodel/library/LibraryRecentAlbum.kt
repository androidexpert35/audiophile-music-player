package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library

import androidx.compose.runtime.Immutable
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track

/** How many albums the Panoramica "Nuovi nella cartella" row shows. */
const val LIBRARY_RECENT_ALBUM_LIMIT = 12

/**
 * One cover of the Panoramica "Nuovi nella cartella" row: an album that recently arrived
 * in the user's music folders.
 *
 * @property key Stable list key (album id, or the album title for untagged files).
 * @property title Album title.
 * @property artistName Album artist as tagged on its newest track.
 * @property coverTrack Newest track of the album; supplies the artwork and opens the album.
 */
@Immutable
data class LibraryRecentAlbum(
    val key: String,
    val title: String,
    val artistName: String,
    val coverTrack: Track,
)

/**
 * Groups local tracks by album, newest arrival first, for "Nuovi nella cartella".
 *
 * Sorted by [Track.dateAdded] descending and grouped by album id (falling back to the
 * album title when the id is unknown); each album appears once, at the position of its
 * newest track. Purely local: nothing is fetched or recommended.
 *
 * @receiver Indexed local tracks, in any order.
 * @param limit Maximum number of albums to return.
 * @return Recently added albums, newest first.
 */
fun List<Track>.toRecentlyAddedAlbums(limit: Int = LIBRARY_RECENT_ALBUM_LIMIT): List<LibraryRecentAlbum> {
    val seen = HashSet<String>()
    val albums = ArrayList<LibraryRecentAlbum>(limit)
    for (track in sortedByDescending(Track::dateAdded)) {
        val key = if (track.albumId > 0L) "id_${track.albumId}" else "title_${track.albumTitle.lowercase()}"
        if (!seen.add(key)) continue
        albums += LibraryRecentAlbum(
            key = key,
            title = track.albumTitle,
            artistName = track.artistName,
            coverTrack = track,
        )
        if (albums.size == limit) break
    }
    return albums
}
