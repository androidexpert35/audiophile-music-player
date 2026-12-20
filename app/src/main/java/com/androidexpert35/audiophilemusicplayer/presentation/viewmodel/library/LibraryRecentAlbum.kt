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
