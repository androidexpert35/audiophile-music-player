package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryContentType
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryFacetFilter
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryQualityFilter
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryUiModel
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.facetsFor

/** Slightly wider-than-square artwork keeps track grid cards compact. */
private const val TrackGridArtworkAspectRatio = 1.2f

/**
 * Scrollable grid view for every library content type.
 *
 * The sort/toggle row appears as a full-width span at the top of the
 * [LazyVerticalGrid] so it participates in the same scroll physics as the grid
 * cells below.
 *
 * @param section Section this surface draws (a Library pager page, or Songs on the facet
 *   screen); it decides the rows, sort order and list/grid mode, whatever is selected.
 * @param model Current library UI snapshot.
 * @param shellBottomPadding Bottom padding reserving space for the floating shell panel.
 * @param onEvent Callback for user intents.
 */
@Composable
fun LibraryGridContent(
    model: LibraryUiModel,
    section: LibraryContentType,
    playingTrackIdProvider: () -> Long?,
    shellBottomPadding: Dp,
    onEvent: (LibraryUiEvent) -> Unit
) {
    val columnCount = when (section) {
        LibraryContentType.ALBUMS,
        LibraryContentType.ARTISTS,
        LibraryContentType.TRACKS -> 3
        LibraryContentType.OVERVIEW,
        LibraryContentType.PLAYLISTS,
        LibraryContentType.GENRES,
        LibraryContentType.YEARS,
        LibraryContentType.COMPOSERS -> 2
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(columnCount),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = LibraryEditorialTokens.PagePadding,
            end = LibraryEditorialTokens.PagePadding,
            top = 0.dp,
            bottom = shellBottomPadding + 8.dp
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Sort row spans both columns so it always appears full-width. Songs use the
        // Editorial toolbar (play all, shuffle, sort, quality filters) instead.
        item(key = "sort_toggle_row", span = { GridItemSpan(maxLineSpan) }) {
            if (section == LibraryContentType.TRACKS) {
                LibrarySongsToolbar(
                    sortOrder = model.sortOrderFor(section),
                    isGridView = model.isGridViewFor(section),
                    qualityFilter = model.qualityFilter,
                    onPlayAll = { onEvent(LibraryUiEvent.PlayAllTracks) },
                    onShuffle = { onEvent(LibraryUiEvent.ShuffleTracks) },
                    onSetSortOrder = { onEvent(LibraryUiEvent.SetSortOrder(section, it)) },
                    onToggleViewMode = { onEvent(LibraryUiEvent.ToggleViewMode(section)) },
                    onSetQualityFilter = { onEvent(LibraryUiEvent.SetQualityFilter(it)) },
                    // The grid's own 16 dp page inset already pads the sides.
                    horizontalPadding = 0.dp,
                    modifier = Modifier.padding(top = 18.dp, bottom = 6.dp),
                )
            } else {
                LibrarySortToggleRow(
                    sortOrder = model.sortOrderFor(section),
                    isGridView = model.isGridViewFor(section),
                    onSetSortOrder = { onEvent(LibraryUiEvent.SetSortOrder(section, it)) },
                    onToggleViewMode = { onEvent(LibraryUiEvent.ToggleViewMode(section)) }
                )
            }
        }

        when (section) {
            // Panoramica is rendered by LibraryOverviewContent, never by this surface.
            LibraryContentType.OVERVIEW -> Unit

            LibraryContentType.PLAYLISTS -> {
                if (model.playlists.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        LibraryEmptyState(
                            icon = Icons.Filled.LibraryMusic,
                            title = stringResource(R.string.library_empty_playlists_title),
                            message = stringResource(R.string.library_empty_playlists_message),
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                } else {
                    items(items = model.playlists, key = { playlist -> "playlist_grid_${playlist.id}" }) { playlist ->
                        EditorialPlaylistRow(
                            playlist = playlist,
                            onClick = { onEvent(LibraryUiEvent.OpenPlaylistOverview(playlist)) }
                        )
                    }
                }
            }

            LibraryContentType.ALBUMS -> {
                if (model.albums.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        LibraryEmptyState(
                            icon = Icons.Filled.Album,
                            title = stringResource(R.string.library_empty_albums_title),
                            message = stringResource(R.string.library_empty_albums_message),
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                } else {
                    items(
                        items = model.albums,
                        key = { album -> "album_${album.id}" }
                    ) { album ->
                        LibraryAlbumGridItem(
                            album = album,
                            onClick = { onEvent(LibraryUiEvent.OpenAlbumOverview(album)) }
                        )
                    }
                }
            }

            LibraryContentType.ARTISTS -> {
                if (model.artists.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        LibraryEmptyState(
                            icon = Icons.Filled.Person,
                            title = stringResource(R.string.library_empty_artists_title),
                            message = stringResource(R.string.library_empty_artists_message),
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                } else {
                    items(items = model.artists, key = { artist -> "artist_grid_${artist.id}" }) { artist ->
                        LibraryArtistGridItem(
                            artist = artist,
                            onImageRequest = { onEvent(LibraryUiEvent.LoadArtistImage(artist)) },
                            onClick = { onEvent(LibraryUiEvent.OpenArtistDescription(artist)) }
                        )
                    }
                }
            }

            LibraryContentType.GENRES,
            LibraryContentType.YEARS,
            LibraryContentType.COMPOSERS -> {
                val facets = model.facetsFor(section)
                if (facets.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        LibraryEmptyState(
                            icon = Icons.Filled.LibraryMusic,
                            title = stringResource(R.string.library_empty_metadata_title),
                            message = stringResource(R.string.library_empty_metadata_message),
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                } else {
                    items(items = facets, key = { facet -> "facet_grid_${section}_${facet.key}" }) { facet ->
                        LibraryFacetRow(
                            facet = facet,
                            onClick = {
                                onEvent(
                                    LibraryUiEvent.OpenFacetTracks(
                                        LibraryFacetFilter(section, facet.name)
                                    )
                                )
                            },
                        )
                    }
                }
            }

            // TRACKS displays the full local song catalogue.
            LibraryContentType.TRACKS -> {
                if (model.visibleTracks.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        val isFiltered = model.qualityFilter != LibraryQualityFilter.ALL
                        LibraryEmptyState(
                            icon = Icons.Filled.LibraryMusic,
                            title = stringResource(
                                if (isFiltered) R.string.library_quality_filter_empty_title else R.string.library_empty_tracks_title
                            ),
                            message = stringResource(
                                if (isFiltered) R.string.library_quality_filter_empty_message else R.string.library_empty_tracks_message
                            ),
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                } else {
                    items(
                        items = model.visibleTracks,
                        key = { track -> "track_grid_${track.id}" }
                    ) { track ->
                        val isPlaying by remember(track.id, playingTrackIdProvider) {
                            derivedStateOf { playingTrackIdProvider() == track.id }
                        }
                        TrackArtworkCard(
                            track = track,
                            isCurrentlyPlaying = isPlaying,
                            onClick = { onEvent(LibraryUiEvent.PlayTrack(track)) },
                            cardWidth = null,
                            artworkHeight = null,
                            artworkAspectRatio = TrackGridArtworkAspectRatio,
                            showArtistName = true,
                            showDuration = false,
                            onPlayNextClick = { onEvent(LibraryUiEvent.PlayNext(track)) },
                            onAddToQueueClick = { onEvent(LibraryUiEvent.AddToQueue(track)) },
                            onAddToPlaylistClick = { onEvent(LibraryUiEvent.ShowPlaylistPicker(track)) },
                            onGoToAlbumClick = { onEvent(LibraryUiEvent.OpenTrackAlbum(track)) },
                            onGoToArtistClick = { onEvent(LibraryUiEvent.OpenTrackArtist(track)) },
                            actionMenuIconTint = Color.Black,
                        )
                    }
                }
            }
        }
    }
}
