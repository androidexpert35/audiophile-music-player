package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library

import com.androidexpert35.audiophilemusicplayer.domain.model.track.Album
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Artist
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track

/**
 * User intents emitted from the library browser screen.
 */
sealed interface LibraryUiEvent {

    /** Switches the visible library section. */
    data class SelectContentType(val contentType: LibraryContentType) : LibraryUiEvent

    /** Load all tracks from the device. */
    data object LoadTracks : LibraryUiEvent

    /** Load all albums from the device. */
    data object LoadAlbums : LibraryUiEvent

    /** Load all artists from the device. */
    data object LoadArtists : LibraryUiEvent

    /**
     * Lazily enriches a visible artist row with its cached or remote image.
     *
     * @property artist Visible artist whose placeholder should be populated.
     */
    data class LoadArtistImage(val artist: Artist) : LibraryUiEvent

    /** Reload the entire library (tracks + albums + artists). */
    data object RefreshLibrary : LibraryUiEvent

    /** Opens the dialog used to create a new local M3U playlist. */
    data object ShowCreatePlaylistDialog : LibraryUiEvent

    /** Closes the dialog used to create a new local M3U playlist. */
    data object DismissCreatePlaylistDialog : LibraryUiEvent

    /**
     * Persists an empty local M3U playlist.
     *
     * @property name Name entered by the user.
     */
    data class CreatePlaylist(val name: String) : LibraryUiEvent

    /**
     * Opens the reusable playlist selector for a selected track.
     *
     * @property track Track the user wants to add.
     */
    data class ShowPlaylistPicker(val track: Track) : LibraryUiEvent

    /** Closes the playlist selector without changing a playlist. */
    data object DismissPlaylistPicker : LibraryUiEvent

    /**
     * Adds the selected track to an existing playlist.
     *
     * @property playlistId File-backed target playlist identifier.
     */
    data class AddTrackToPlaylist(val playlistId: String) : LibraryUiEvent

    /** Inserts a selected song immediately after the active playback item. */
    data class PlayNext(val track: Track) : LibraryUiEvent

    /** Appends a selected song to the end of the active playback queue. */
    data class AddToQueue(val track: Track) : LibraryUiEvent

    /** Opens the scrollable track list for the selected metadata value. */
    data class OpenFacetTracks(val filter: LibraryFacetFilter) : LibraryUiEvent

    /** Activates the route-provided metadata filter while retaining the standard Songs surface. */
    data class SetFacetTrackFilter(val filter: LibraryFacetFilter) : LibraryUiEvent

    /**
     * Narrows the Songs list to one quality class (Tutti, Hi-Res, DSD, Lossless, Lossy).
     *
     * @property filter Quality pill the user selected.
     */
    data class SetQualityFilter(val filter: LibraryQualityFilter) : LibraryUiEvent

    /** Plays the visible Songs list from its first track, in the list's order. */
    data object PlayAllTracks : LibraryUiEvent

    /** Plays the visible Songs list in a random order. */
    data object ShuffleTracks : LibraryUiEvent

    /** Plays the Panoramica hero's track within its album ("Riprendi l'ascolto"). */
    data object ResumeListening : LibraryUiEvent

    /** Opens the Songs section sorted by date added, unfiltered ("Nuovi nella cartella" → Tutti). */
    data object ShowRecentlyAddedSongs : LibraryUiEvent

    /**
     * Toggles the retained list or two-column grid mode of one catalogue section.
     *
     * Names its section instead of acting on the selection, so a Library pager page that is
     * still moving can only ever change its own section.
     *
     * @property section Section whose view mode flips.
     */
    data class ToggleViewMode(val section: LibraryContentType) : LibraryUiEvent

    /**
     * Changes the retained sort order of one catalogue section.
     *
     * @property section Section whose sort changes (see [ToggleViewMode] for why it is explicit).
     * @property sortOrder New sort strategy to apply immediately.
     */
    data class SetSortOrder(
        val section: LibraryContentType,
        val sortOrder: LibrarySortOrder,
    ) : LibraryUiEvent

    /**
     * Toggles the liked state of the given track.
     *
     * @property track The track whose like status should be flipped.
     */
    data class ToggleLikeSong(val track: Track) : LibraryUiEvent

    // --- Navigation intents ---

    /** Navigate to the search screen. */
    data object OpenSearch : LibraryUiEvent

    /** Navigate to the settings screen. */
    data object OpenSettings : LibraryUiEvent

    /** Returns from a nested Library destination to its parent collection. */
    data object NavigateBack : LibraryUiEvent

    /** Opens the detailed album overview screen for the selected album. */
    data class OpenAlbumOverview(val album: Album) : LibraryUiEvent

    /** Opens the detailed playlist overview screen for the selected M3U playlist. */
    data class OpenPlaylistOverview(val playlist: PlaylistUiModel) : LibraryUiEvent

    /** Opens the Spotify-style artist profile screen for the selected artist. */
    data class OpenArtistDescription(val artist: Artist) : LibraryUiEvent

    /** Opens the album overview screen for the given track's album. */
    data class OpenTrackAlbum(val track: Track) : LibraryUiEvent

    /** Opens the artist profile screen for the given track's artist. */
    data class OpenTrackArtist(val track: Track) : LibraryUiEvent

    /**
     * Play a specific album starting from its first track.
     *
     * @property album The album to start playing.
     */
    data class PlayAlbum(val album: Album) : LibraryUiEvent

    /**
     * Play a specific track within the full library queue.
     *
     * @property track The track to start playing.
     */
    data class PlayTrack(val track: Track) : LibraryUiEvent
}
