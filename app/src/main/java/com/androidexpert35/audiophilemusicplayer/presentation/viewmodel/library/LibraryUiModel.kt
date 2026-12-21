package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library

import androidx.compose.runtime.Immutable
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Album
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Artist
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.domain.model.track.sortedByAlbumOrder

/**
 * Immutable UI state for the music library browser screen.
 *
 * The mini-player is handled globally by the shared app shell — this model
 * only contains library-specific data. Track search belongs to the dedicated
 * Search destination and is intentionally absent from this model.
 *
 * @property tracks All audio tracks on the device.
 * @property playlists Locally stored M3U playlists rendered in the Playlists section.
 * @property albums All albums on the device.
 * @property artists All artists on the device.
 * @property likedSongIds Set of track IDs the user has liked; drives heart-icon state on each row.
 * @property recentlyPlayedTrackIds Ordered list of track IDs played most-recently first;
 *   used by [LibrarySortOrder.RECENTLY_PLAYED] to sort the visible list.
 * @property selectedContentType Section currently visible in the catalogue surface.
 *   Defaults to the pinned Panoramica tab, [LibraryContentType.OVERVIEW], when the library opens.
 * @property gridViews View mode retained independently for every catalogue section.
 *   Every section defaults to the list view.
 * @property sortOrders Sort strategy retained independently for every catalogue section.
 *   Every section defaults to [LibrarySortOrder.RECENTLY_ADDED].
 * @property isRefreshing `true` while a user-requested or MediaStore-change re-index is in
 *   progress; drives the spinning animation on the header icon.
 * @property catalogueStaleMessage Non-modal explanation shown while the last library scan
 *   failed and the catalogue on screen is the last one committed; `null` once a scan succeeds.
 * @property currentPlayingTrackId Identifier of the track currently loaded in playback, or
 *   `null` when nothing is playing; drives the highlighted row in the Songs surface.
 * @property isCreatePlaylistDialogVisible Whether the create-playlist dialog is open.
 * @property playlistPickerTrack Track awaiting a target playlist selection, if any.
 * @property facetTrackFilter Metadata value (genre, year, composer) narrowing the Songs
 *   surface, or `null` for the whole catalogue.
 * @property qualityFilter Quality pill selected in the Songs section; [LibraryQualityFilter.ALL]
 *   by default. Applied on top of [facetTrackFilter] in [visibleTracks].
 * @property visibleOrderedSections Catalogue sections to render as text tabs: the pinned
 *   [LibraryContentType.OVERVIEW] first, then the others filtered by the user's saved
 *   visibility choice and ordered by their saved display order. Defaults to every section
 *   in its declaration order.
 */
@Immutable
data class LibraryUiModel(
    val tracks: List<Track> = emptyList(),
    val playlists: List<PlaylistUiModel> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val likedSongIds: Set<Long> = emptySet(),
    val recentlyPlayedTrackIds: List<Long> = emptyList(),
    val selectedContentType: LibraryContentType = LibraryContentType.OVERVIEW,
    val gridViews: Map<LibraryContentType, Boolean> =
        LibraryContentType.entries.associateWith { false },
    val sortOrders: Map<LibraryContentType, LibrarySortOrder> =
        LibraryContentType.entries.associateWith { LibrarySortOrder.RECENTLY_ADDED },
    val isRefreshing: Boolean = false,
    val catalogueStaleMessage: String? = null,
    val currentPlayingTrackId: Long? = null,
    val createPlaylistRetry: Int = 0,
    val isCreatePlaylistDialogVisible: Boolean = false,
    val playlistPickerRetry: Int = 0,
    val playlistPickerTrack: Track? = null,
    val visibleOrderedSections: List<LibraryContentType> = LibraryContentType.entries.toList(),
    val facetTrackFilter: LibraryFacetFilter? = null,
    val qualityFilter: LibraryQualityFilter = LibraryQualityFilter.ALL,
) {
    /** Sort strategy currently selected for the visible catalogue section. */
    val sortOrder: LibrarySortOrder
        get() = sortOrderFor(selectedContentType)

    /** Whether the visible catalogue section uses the two-column grid view. */
    val isGridView: Boolean
        get() = isGridViewFor(selectedContentType)

    /**
     * Sort strategy retained for [section], whichever section is selected: each Library pager
     * page reads its own section's choice from this one shared snapshot.
     */
    fun sortOrderFor(section: LibraryContentType): LibrarySortOrder =
        sortOrders[section] ?: LibrarySortOrder.RECENTLY_ADDED

    /** Whether [section] uses the two-column grid view, whichever section is selected. */
    fun isGridViewFor(section: LibraryContentType): Boolean = gridViews[section] ?: false

    /**
     * Tracks rendered in the current Songs surface (and used as its playback queue),
     * optionally narrowed to one metadata facet and then to one [qualityFilter] class.
     *
     * Computed once per immutable snapshot: the Songs list reads it several times per frame.
     */
    val visibleTracks: List<Track> by lazy {
        val facetTracks = facetTrackFilter?.let { filter -> tracks.filter(filter::matches) } ?: tracks
        val quality = qualityFilter.quality ?: return@lazy facetTracks
        facetTracks.filter { track -> track.audioFormat.toLibraryTrackQuality() == quality }
    }

    /**
     * Initial-letter groups of [visibleTracks], or `null` when the Songs section is not
     * sorted by title (the letter headers only make sense in alphabetical order).
     */
    val trackLetterGroups: List<LibraryLetterGroup>? by lazy {
        if (sortOrders[LibraryContentType.TRACKS] == LibrarySortOrder.ALPHABETICAL) {
            visibleTracks.groupByTitleInitial()
        } else {
            null
        }
    }

    /** Track the Panoramica hero resumes: the most recently played one still in the library. */
    val resumeTrack: Track? by lazy {
        val trackMap = tracks.associateBy { it.id }
        recentlyPlayedTrackIds.firstNotNullOfOrNull { id -> trackMap[id] }
    }

    /**
     * Queue the hero's play button starts: [resumeTrack]'s album in disc/track order, or the
     * track alone when it has no indexed album. Empty when there is nothing to resume.
     */
    val resumeQueue: List<Track> by lazy {
        val track = resumeTrack ?: return@lazy emptyList()
        val album = if (track.albumId != 0L) {
            tracks.filter { it.albumId == track.albumId }.sortedByAlbumOrder()
        } else {
            emptyList()
        }
        if (track in album) album else listOf(track)
    }

    /** Albums newest to the user's folders, for the Panoramica "Nuovi nella cartella" row. */
    val recentlyAddedAlbums: List<LibraryRecentAlbum> by lazy { tracks.toRecentlyAddedAlbums() }

    /** Genre groups derived locally from the indexed tracks' metadata. */
    val genreFacets: List<LibraryFacet>
        get() = tracks.toGenreFacets()

    /** Release-year groups derived locally from the indexed tracks' metadata. */
    val yearFacets: List<LibraryFacet>
        get() = tracks.toYearFacets()

    /** Composer groups derived locally from the indexed tracks' metadata. */
    val composerFacets: List<LibraryFacet>
        get() = tracks.toComposerFacets()

    /**
     * Derived ordered list of recently-played [Track] objects, most-recent first.
     *
     * Tracks that appear in [recentlyPlayedTrackIds] but are no longer in [tracks]
     * (e.g. deleted from device) are silently skipped.
     */
    val recentlyPlayedTracks: List<Track>
        get() {
            val trackMap = tracks.associateBy { it.id }
            return recentlyPlayedTrackIds.mapNotNull { id -> trackMap[id] }
        }
}

/** Returns the metadata facets for [contentType], sorted with that section's saved choice. */
internal fun LibraryUiModel.facetsFor(contentType: LibraryContentType): List<LibraryFacet> {
    val facets = when (contentType) {
        LibraryContentType.GENRES -> genreFacets
        LibraryContentType.YEARS -> yearFacets
        LibraryContentType.COMPOSERS -> composerFacets
        else -> emptyList()
    }
    val recentlyPlayedIndex = recentlyPlayedTrackIds.withIndex().associate { (index, id) -> id to index }

    return when (sortOrders[contentType] ?: LibrarySortOrder.RECENTLY_ADDED) {
        LibrarySortOrder.ALPHABETICAL -> facets.sortedBy { it.name.lowercase() }
        LibrarySortOrder.RECENTLY_ADDED -> facets.sortedByDescending { facet ->
            facet.tracks.maxOfOrNull(Track::dateAdded) ?: Long.MIN_VALUE
        }
        LibrarySortOrder.RECENTLY_PLAYED -> facets.sortedWith(
            compareBy<LibraryFacet> { facet ->
                facet.tracks.minOfOrNull { track -> recentlyPlayedIndex[track.id] ?: Int.MAX_VALUE }
                    ?: Int.MAX_VALUE
            }.thenBy { it.name.lowercase() }
        )
    }
}
