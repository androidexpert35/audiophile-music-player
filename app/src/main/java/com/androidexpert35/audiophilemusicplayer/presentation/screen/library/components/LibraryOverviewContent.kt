package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.PlaylistUiModel
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryContentType
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryUiModel

/** How many playlists the Panoramica preview lists before "Tutte". */
private const val OVERVIEW_PLAYLIST_LIMIT = 5

/**
 * Panoramica tab: "Riprendi l'ascolto" hero, "Nuovi nella cartella" covers and
 * "Le tue playlist". Everything comes from local data (play history, the indexed folders,
 * M3U playlists); there are no recommendations and nothing online.
 *
 * The hero is hidden while the play history is empty, and the playlist section while
 * there are no playlists. An empty library shows the usual empty state.
 *
 * @param model Current library snapshot.
 * @param shellBottomPadding Space reserved for the floating mini-player and tab bar.
 * @param onEvent Callback for user intents.
 */
@Composable
internal fun LibraryOverviewContent(
    model: LibraryUiModel,
    shellBottomPadding: Dp,
    onEvent: (LibraryUiEvent) -> Unit,
) {
    val pagePadding = Modifier.padding(horizontal = LibraryEditorialTokens.PagePadding)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = shellBottomPadding + 8.dp),
    ) {
        if (model.tracks.isEmpty()) {
            item(key = "overview_empty") {
                LibraryEmptyState(
                    icon = Icons.Filled.LibraryMusic,
                    title = stringResource(R.string.library_empty_tracks_title),
                    message = stringResource(R.string.library_empty_tracks_message),
                    modifier = pagePadding.padding(top = LibraryEditorialTokens.HeroTopGap),
                )
            }
            return@LazyColumn
        }

        model.resumeTrack?.let { track ->
            item(key = "overview_hero", contentType = "hero") {
                val queue = model.resumeQueue
                val position = queue.indexOf(track).takeIf { queue.size > 1 && it >= 0 }?.plus(1)
                LibraryResumeHero(
                    track = track,
                    positionInAlbum = position,
                    albumSize = queue.size,
                    onPlay = { onEvent(LibraryUiEvent.ResumeListening) },
                    onOpen = {
                        onEvent(
                            if (track.albumId != 0L) LibraryUiEvent.OpenTrackAlbum(track) else LibraryUiEvent.ResumeListening
                        )
                    },
                    modifier = pagePadding.padding(top = LibraryEditorialTokens.HeroTopGap),
                )
            }
        }

        item(key = "overview_recent_header", contentType = "section_header") {
            SectionHeader(
                title = stringResource(R.string.library_new_in_folder),
                // "Tutti" leads to the Songs tab, so it only shows while that tab is visible.
                actionLabel = stringResource(R.string.library_see_all)
                    .takeIf { LibraryContentType.TRACKS in model.visibleOrderedSections },
                onAction = { onEvent(LibraryUiEvent.ShowRecentlyAddedSongs) },
                modifier = pagePadding.padding(top = LibraryEditorialTokens.SectionTopGap - 10.dp),
            )
        }
        item(key = "overview_recent_row", contentType = "carousel") {
            LazyRow(
                modifier = Modifier.padding(top = 2.dp),
                contentPadding = PaddingValues(horizontal = LibraryEditorialTokens.PagePadding),
                horizontalArrangement = Arrangement.spacedBy(LibraryEditorialTokens.CarouselGap),
            ) {
                items(items = model.recentlyAddedAlbums, key = { album -> album.key }) { album ->
                    LibraryRecentAlbumCard(
                        album = album,
                        // Untagged files have no album screen, so their card is not clickable.
                        onClick = album.coverTrack.takeIf { it.albumId != 0L }?.let { track ->
                            { onEvent(LibraryUiEvent.OpenTrackAlbum(track)) }
                        },
                    )
                }
            }
        }

        if (model.playlists.isNotEmpty()) {
            item(key = "overview_playlists_header", contentType = "section_header") {
                SectionHeader(
                    title = stringResource(R.string.library_your_playlists),
                    actionLabel = stringResource(R.string.library_see_all_playlists)
                        .takeIf { LibraryContentType.PLAYLISTS in model.visibleOrderedSections },
                    onAction = { onEvent(LibraryUiEvent.SelectContentType(LibraryContentType.PLAYLISTS)) },
                    modifier = pagePadding.padding(top = LibraryEditorialTokens.SectionTopGap - 10.dp),
                )
            }
            items(
                items = model.playlists.take(OVERVIEW_PLAYLIST_LIMIT),
                key = { playlist -> "overview_playlist_${playlist.id}" },
                contentType = { "playlist" },
            ) { playlist ->
                EditorialPlaylistRow(
                    playlist = playlist,
                    onClick = { onEvent(LibraryUiEvent.OpenPlaylistOverview(playlist)) },
                    modifier = pagePadding,
                )
            }
        }
    }
}

private val previewTracks = List(4) { index ->
    Track(
        id = index.toLong() + 1L,
        title = "Track ${index + 1}",
        artistName = "Aria Lenz",
        albumTitle = listOf("Night Sessions", "Polar Studies", "Copper Lines", "Glass Harbour")[index],
        albumId = index.toLong() + 10L,
        durationMs = 240_000L,
        uri = "content://tracks/$index",
        trackNumber = 1,
        discNumber = 1,
        audioFormat = AudioFormat(96_000, 24, 2, AudioCodec.FLAC, isLossless = true),
        fileSizeBytes = 90_000_000L,
        dateAdded = index.toLong(),
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10, heightDp = 844)
@Composable
private fun LibraryOverviewContentPreview() {
    AudiophileMusicPlayerTheme {
        LibraryOverviewContent(
            model = LibraryUiModel(
                tracks = previewTracks,
                recentlyPlayedTrackIds = listOf(1L),
                playlists = listOf(
                    PlaylistUiModel(
                        id = "notti.m3u",
                        name = "Notti Hi-Res",
                        trackCount = 42,
                        albumArtUris = emptyList(),
                        totalDurationMs = 11_880_000L,
                    ),
                ),
            ),
            shellBottomPadding = 0.dp,
            onEvent = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10, name = "Overview – no history")
@Composable
private fun LibraryOverviewContentNoHistoryPreview() {
    AudiophileMusicPlayerTheme {
        LibraryOverviewContent(
            model = LibraryUiModel(tracks = previewTracks),
            shellBottomPadding = 0.dp,
            onEvent = {},
        )
    }
}
