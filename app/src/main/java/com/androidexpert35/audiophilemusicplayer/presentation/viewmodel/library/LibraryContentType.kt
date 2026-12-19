package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library

import com.androidexpert35.audiophilemusicplayer.R

/**
 * Enumerates the primary catalogue sections available on the library screen.
 *
 * Each value corresponds to one of the Editorial text tabs rendered in
 * `EditorialTabRow`. [OVERVIEW] ("Panoramica") is pinned first, always visible and
 * the default when the library opens; it is not part of the user-configurable sections
 * ([orderableEntries]). Only one section is active at a time. The first-install order of
 * the other values comes from the stored default (`SettingsPreferences.DEFAULT_LIBRARY_SECTION_ORDER`
 * in the Data layer); their actual visibility and display order are user preferences, see
 * [com.androidexpert35.audiophilemusicplayer.domain.usecase.ObserveLibrarySectionOrderUseCase].
 *
 * @property labelRes String resource for the section's filter chip label.
 */
enum class LibraryContentType(val labelRes: Int) {

    /**
     * Default "Panoramica" section: resume listening, newest folder arrivals and the
     * user's playlists, all derived from local data. Pinned first; never hidden or reordered.
     */
    OVERVIEW(R.string.library_overview_section_label),

    /** Songs section — displays the full local track catalogue. */
    TRACKS(R.string.library_tracks_section_label),

    /** Playlist section — local M3U playlists, favourites included. */
    PLAYLISTS(R.string.library_playlists_section_label),

    /** Albums section — displays indexed albums from the local library. */
    ALBUMS(R.string.library_albums_section_label),

    /** Artists section — displays indexed artists from the local library. */
    ARTISTS(R.string.library_artists_section_label),

    /** Genres section — groups indexed tracks by their source genre tags. */
    GENRES(R.string.library_genres_section_label),

    /** Years section — groups indexed tracks by their source release years. */
    YEARS(R.string.library_years_section_label),

    /** Composers section — groups indexed tracks by their source composer tags. */
    COMPOSERS(R.string.library_composers_section_label),
    ;

    companion object {
        /**
         * Sections the user can hide and reorder from Library Sections settings, in their
         * first-install order: every value except the pinned [OVERVIEW].
         */
        val orderableEntries: List<LibraryContentType> = entries.filterNot { it == OVERVIEW }
    }
}
