package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryQualityFilter
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryContentType
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryUiModel

/** Inset that puts a row's 8 dp inner padding on the 16 dp page edge, as the artboard does. */
private val RowOuterInset = LibraryEditorialTokens.PagePadding - LibraryEditorialTokens.TrackRowInset

/**
 * Editorial Songs (Brani) list: toolbar, quality filters, then the rows, grouped under
 * initial-letter headers while the section is sorted by title.
 *
 * Keeps the per-row `derivedStateOf` over [playingTrackIdProvider]: a track change
 * recomposes only the two rows that swap playing state, never the whole list.
 *
 * @param section Section this surface draws (a Library pager page, or Songs on the facet
 *   screen); it decides the rows, sort order and list/grid mode, whatever is selected.
 * @param model Current library snapshot; reads [LibraryUiModel.visibleTracks] and
 *   [LibraryUiModel.trackLetterGroups].
 * @param playingTrackIdProvider Stable provider of the playing track id.
 * @param shellBottomPadding Space reserved for the floating mini-player and tab bar.
 * @param onEvent Callback for user intents.
 */
@Composable
internal fun LibrarySongsListContent(
    model: LibraryUiModel,
    section: LibraryContentType,
    playingTrackIdProvider: () -> Long?,
    shellBottomPadding: Dp,
    onEvent: (LibraryUiEvent) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 18.dp, bottom = shellBottomPadding + 8.dp),
    ) {
        item(key = "songs_toolbar", contentType = "songs_toolbar") {
            LibrarySongsToolbar(
                sortOrder = model.sortOrderFor(section),
                isGridView = model.isGridViewFor(section),
                qualityFilter = model.qualityFilter,
                onPlayAll = { onEvent(LibraryUiEvent.PlayAllTracks) },
                onShuffle = { onEvent(LibraryUiEvent.ShuffleTracks) },
                onSetSortOrder = { onEvent(LibraryUiEvent.SetSortOrder(section, it)) },
                onToggleViewMode = { onEvent(LibraryUiEvent.ToggleViewMode(section)) },
                onSetQualityFilter = { onEvent(LibraryUiEvent.SetQualityFilter(it)) },
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }

        val groups = model.trackLetterGroups
        when {
            model.visibleTracks.isEmpty() -> item(key = "songs_empty", contentType = "empty") {
                SongsEmptyState(isFiltered = model.qualityFilter != LibraryQualityFilter.ALL)
            }
            groups != null -> groups.forEach { group ->
                item(key = "letter_${group.letter}", contentType = "letter_header") {
                    LetterHeader(
                        letter = group.letter,
                        modifier = Modifier.padding(horizontal = LibraryEditorialTokens.PagePadding),
                    )
                }
                trackRows(group.tracks, model.likedSongIds, playingTrackIdProvider, onEvent)
            }
            else -> {
                item(key = "songs_top_gap", contentType = "gap") {
                    Spacer(modifier = Modifier.height(LibraryEditorialTokens.TrackRowInset))
                }
                trackRows(model.visibleTracks, model.likedSongIds, playingTrackIdProvider, onEvent)
            }
        }
    }
}

private fun LazyListScope.trackRows(
    tracks: List<Track>,
    likedIds: Set<Long>,
    playingTrackIdProvider: () -> Long?,
    onEvent: (LibraryUiEvent) -> Unit,
) {
    items(items = tracks, key = { track -> "track_${track.id}" }, contentType = { "track" }) { track ->
        val isPlaying by remember(track.id, playingTrackIdProvider) {
            derivedStateOf { playingTrackIdProvider() == track.id }
        }
        EditorialTrackRow(
            track = track,
            isCurrentlyPlaying = isPlaying,
            onClick = { onEvent(LibraryUiEvent.PlayTrack(track)) },
            onPlayNextClick = { onEvent(LibraryUiEvent.PlayNext(track)) },
            onAddToQueueClick = { onEvent(LibraryUiEvent.AddToQueue(track)) },
            onAddToPlaylistClick = { onEvent(LibraryUiEvent.ShowPlaylistPicker(track)) },
            onGoToAlbumClick = { onEvent(LibraryUiEvent.OpenTrackAlbum(track)) },
            onGoToArtistClick = { onEvent(LibraryUiEvent.OpenTrackArtist(track)) },
            isLiked = track.id in likedIds,
            onToggleLikeClick = { onEvent(LibraryUiEvent.ToggleLikeSong(track)) },
            modifier = Modifier.padding(horizontal = RowOuterInset),
        )
    }
}

@Composable
private fun SongsEmptyState(isFiltered: Boolean) {
    LibraryEmptyState(
        icon = Icons.Filled.LibraryMusic,
        title = stringResource(
            if (isFiltered) R.string.library_quality_filter_empty_title else R.string.library_empty_tracks_title
        ),
        message = stringResource(
            if (isFiltered) R.string.library_quality_filter_empty_message else R.string.library_empty_tracks_message
        ),
        modifier = Modifier.padding(horizontal = LibraryEditorialTokens.PagePadding, vertical = 16.dp),
    )
}
