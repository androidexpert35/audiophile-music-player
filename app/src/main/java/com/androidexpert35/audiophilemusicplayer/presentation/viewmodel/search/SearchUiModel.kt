package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.search

import androidx.compose.runtime.Immutable
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Album
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Artist
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track

/**
 * Immutable UI state for the search screen.
 *
 * Holds the current query, the catalogue subsets that match it and the idle page content.
 * All three result lists are empty when no query is active.
 *
 * @property query Current search string entered by the user.
 * @property artistResults Artists whose names contain the active query.
 * @property albumResults Albums whose title or artist name contain the active query.
 * @property trackResults Tracks whose title, artist name, or album title contain the active query.
 * @property isSearchActive Whether a non-blank query is driving the current filter pass.
 * @property isLibraryReady Whether the full catalogue has been loaded into memory
 *   and instant filtering is available; `false` during the initial load pass.
 * @property recentItems Latest items opened from Search that are still in the library.
 * @property genreTiles Genres to browse while no query is active, most tracks first.
 * @property currentPlayingTrackId ID of the track loaded in playback, or `null`.
 * @property artistCovers Cover candidates by artist ID, drawn for artists without a photo.
 */
@Immutable
data class SearchUiModel(
    val query: String = "",
    val artistResults: List<Artist> = emptyList(),
    val albumResults: List<Album> = emptyList(),
    val trackResults: List<Track> = emptyList(),
    val isSearchActive: Boolean = false,
    val isLibraryReady: Boolean = false,
    val recentItems: List<SearchRecentItem> = emptyList(),
    val genreTiles: List<SearchGenreTile> = emptyList(),
    val currentPlayingTrackId: Long? = null,
    val artistCovers: Map<Long, List<Album>> = emptyMap()
)

