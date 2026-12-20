package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library

import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track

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
        val key = if (track.albumId != 0L) "id_${track.albumId}" else "title_${track.albumTitle.lowercase()}"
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
