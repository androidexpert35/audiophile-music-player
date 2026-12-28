package com.androidexpert35.audiophilemusicplayer.presentation.screen.library

import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.CreatePlaylistDialog
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Album
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.LocalShellBottomPadding
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.PlaylistPickerDialog
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion.AlbumCoverOrigin
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion.rememberAlbumCoverArrival
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.AlbumEditorialRelatedSection
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.AlbumEditorialActions
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.AlbumEditorialSignalLine
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LetterHeader
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.AlbumEditorialHero
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.AlbumEditorialBackground
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.AlbumEditorialTopBar
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.AlbumEditorialTrackRow
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryEmptyState
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryViewport
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.AlbumOverviewUiEffect
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.AlbumOverviewUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.AlbumOverviewUiModel
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.AlbumOverviewViewModel
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.albumFormatGroups
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.albumFormatKey
import com.androidexpert35.audiophilemusicplayer.presentation.theme.EditorialRoboto
import com.tony.coreui.presentation.components.basescreen.AppBaseScreen
import com.tony.coreui.presentation.components.basescreen.BaseLoadingType

/**
 * Album detail screen entry point.
 *
 * Presents an immersive album page — a large square album artwork hero, the album
 * title with artist info and audio characteristics (codec, bit depth, sample rate)
 * below the art, a primary action bar (play, shuffle, like, album overflow), and an ordered
 * tracklist with now-playing highlighting. A transparent floating top bar overlays the content with a back
 * arrow; the album title fades into the bar as the user scrolls past the hero.
 *
 * The persistent mini-player and bottom navigation bar are provided by the app shell
 * in the parent composition; this screen only manages content inside the content area.
 *
 * @param albumId Stable album identifier passed from the navigation back-stack entry.
 * @param viewModel Hilt-provided album overview ViewModel instance.
 */
@Composable
fun AlbumOverviewScreen(
    albumId: Long,
    viewModel: AlbumOverviewViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    // Trigger the initial data load whenever the album ID changes.
    LaunchedEffect(albumId) {
        viewModel.onEvent(AlbumOverviewUiEvent.Initialize(albumId))
    }

    // Collect one-shot queue, playlist, and playback feedback.
    LaunchedEffect(Unit) {
        viewModel.uiEffect.collect { effect ->
            when (effect) {
                is AlbumOverviewUiEffect.PlaybackError ->
                    snackbarHostState.showSnackbar(effect.message)

                is AlbumOverviewUiEffect.QueueUpdated ->
                    snackbarHostState.showSnackbar(effect.message)

                is AlbumOverviewUiEffect.TrackAddedToPlaylist -> {
                    Toast.makeText(
                        context,
                        context.getString(
                            R.string.playlist_track_added_success,
                            effect.trackTitle,
                            effect.playlistName
                        ),
                        Toast.LENGTH_SHORT
                    ).show()
                }
                is AlbumOverviewUiEffect.AlbumAddedToPlaylist -> {
                    Toast.makeText(
                        context,
                        context.getString(
                            R.string.playlist_album_added_success,
                            effect.albumTitle,
                            effect.playlistName
                        ),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    val coverArrival = rememberAlbumCoverArrival(albumId)

    // The cover wash extends behind the transparent system status bar.
    AppBaseScreen(
        uiState = uiState,
        onErrorDialogDismiss = viewModel::dismissErrorPopup,
        loadingType = BaseLoadingType.OVERLAY,
        statusBarColor = Color.Transparent,
        useLightStatusIcons = true,
        containerColor = Color.Transparent,
        content = { model ->
            AlbumOverviewContent(
                model = model,
                coverArrival = coverArrival,
                snackbarHostState = snackbarHostState,
                onEvent = viewModel::onEvent
            )
        }
    )
}

/**
 * Stateless content composable for the album detail screen.
 *
 * Renders a [LazyColumn] whose items cover the full hero section, the action row,
 * optional disc headers, and the ordered track list. [AlbumEditorialTopBar] floats
 * on top as a separate Box layer; its alpha is driven by a draw-phase-only lambda so
 * it never recomposes on scroll. Per-item `isCurrentlyPlaying` state is scoped with
 * [derivedStateOf] so only the two rows that swap playing state recompose on track change.
 *
 * @param model Current immutable album detail state.
 * @param coverArrival Cover that opened this page and travels to the hero, when there is one.
 * @param snackbarHostState Host for transient playback error messages.
 * @param onEvent Callback emitting user intents to the ViewModel.
 */
@Composable
private fun AlbumOverviewContent(
    model: AlbumOverviewUiModel,
    coverArrival: AlbumCoverOrigin? = null,
    snackbarHostState: SnackbarHostState,
    onEvent: (AlbumOverviewUiEvent) -> Unit
) {
    val shellBottomPadding = LocalShellBottomPadding.current
    LibraryViewport(
        shellBottomPadding = shellBottomPadding,
        modifier = Modifier.fillMaxSize().background(AudiophileBlack),
        useSystemFontScale = false,
    ) { scaledShellBottomPadding ->
        ProvideTextStyle(TextStyle(fontFamily = EditorialRoboto)) {
            val listState = rememberLazyListState()
            val collapseStartPx = with(LocalDensity.current) { 100.dp.toPx() }
            val collapseDistancePx = with(LocalDensity.current) { 240.dp.toPx() }

            // Alpha ramps 0 → 1 across the first 350 px of scroll within the hero item,
            // then locks at 1 once any subsequent item reaches the top of the viewport.
            // derivedStateOf avoids redundant State object changes when the computed
            // Float has not actually changed between frames.
            val topBarAlphaState = remember(collapseStartPx, collapseDistancePx) {
                derivedStateOf {
                    when {
                        listState.firstVisibleItemIndex >= 1 -> 1f
                        listState.firstVisibleItemScrollOffset > 0 ->
                            ((listState.firstVisibleItemScrollOffset - collapseStartPx) / collapseDistancePx).coerceIn(0f, 1f)
                        else -> 0f
                    }
                }
            }

            // Stable lambda — created once, reads topBarAlphaState.value at call-site.
            // AlbumEditorialTopBar passes this lambda into drawBehind / graphicsLayer blocks,
            // so those draw layers redraw on scroll without recomposing the top bar composable.
            val topBarAlphaProvider: () -> Float = remember(topBarAlphaState) { { topBarAlphaState.value } }

            // rememberUpdatedState keeps the same State<Long?> reference across recompositions,
            // so the stable playingTrackIdProvider lambda never changes identity. This lets
            // each item's derivedStateOf scope its isCurrentlyPlaying recomposition independently:
            // only the two rows that actually swap playing state recompose on track change.
            val currentPlayingTrackIdState = rememberUpdatedState(model.currentPlayingTrackId)
            val playingTrackIdProvider: () -> Long? = remember { { currentPlayingTrackIdState.value } }

            // Multi-disc grouping is expensive — memoize against tracklist identity so the
            // CPU only regroups when track data changes, not on scroll or playing-track changes.
            val tracksByDisc = remember(model.tracks) {
                model.tracks
                    .groupBy { track -> track.discNumber.coerceAtLeast(1) }
                    .entries
                    .sortedBy { it.key }
            }

            val mainQuality = remember(model.tracks) {
                model.tracks.albumFormatGroups().maxByOrNull { it.value.size }?.key
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AudiophileBlack)
            ) {
                AlbumEditorialBackground(
                    model.album,
                    Modifier.fillMaxWidth().height(600.dp)
                        .graphicsLayer { alpha = 1f - topBarAlphaProvider() },
                )

                // ── Layer 1: Main scrollable content ───────────────────────────────────
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().statusBarsPadding(),
                    contentPadding = PaddingValues(top = 64.dp, bottom = scaledShellBottomPadding + 24.dp)
                ) {
                    // Hero — album artwork + title + artist info row
                    item(key = "hero") {
                        AlbumEditorialHero(
                            album = model.album,
                            arrival = coverArrival,
                            onArtistClick = {
                                model.album?.let { onEvent(AlbumOverviewUiEvent.OpenArtist(it.artistName)) }
                            },
                        )
                    }

                    item(key = "signal") {
                        AlbumEditorialSignalLine(model, Modifier.padding(top = 10.dp))
                    }
                    item(key = "actions") {
                        AlbumEditorialActions(
                            isLiked = model.isLiked,
                            onPlay = { onEvent(AlbumOverviewUiEvent.PlayAlbum) },
                            onShuffle = { onEvent(AlbumOverviewUiEvent.ShuffleAlbum) },
                            onLike = { onEvent(AlbumOverviewUiEvent.ToggleLike) },
                            modifier = Modifier.padding(top = 18.dp, bottom = 8.dp),
                        )
                    }

                    // ── Tracklist ──────────────────────────────────────────────────────
                    if (model.tracks.isEmpty()) {
                        item(key = "empty") {
                            LibraryEmptyState(
                                icon = Icons.Filled.Album,
                                    title = stringResource(R.string.album_overview_empty_tracks_title),
                                    message = stringResource(R.string.album_overview_empty_tracks_message),
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp)
                            )
                        }
                    } else {
                        tracksByDisc.forEach { (disc, discTracks) ->
                            if (model.discCount > 1) {
                                item(key = "disc_$disc") {
                                    LetterHeader(
                                        letter = stringResource(R.string.library_disc_label, disc),
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 3.dp),
                                    )
                                }
                            }
                            itemsIndexed(items = discTracks, key = { _, track -> track.id }) { index, track ->
                                val isPlaying by remember(track.id) {
                                    derivedStateOf { playingTrackIdProvider() == track.id }
                                }
                                AlbumEditorialTrackRow(
                                    track = track,
                                    trackNumber = if (track.trackNumber > 0) track.trackNumber else index + 1,
                                    isPlaying = isPlaying,
                                    showSpec = track.audioFormat.albumFormatKey() != mainQuality,
                                    onClick = { onEvent(AlbumOverviewUiEvent.PlayTrack(track)) },
                                    onPlayNext = { onEvent(AlbumOverviewUiEvent.PlayNext(track)) },
                                    onAddToQueue = { onEvent(AlbumOverviewUiEvent.AddToQueue(track)) },
                                    onAddToPlaylist = { onEvent(AlbumOverviewUiEvent.ShowTrackOptions(track)) },
                                    onGoToArtist = { onEvent(AlbumOverviewUiEvent.OpenArtist(track.artistName)) },
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                )
                            }
                        }
                    }

                    if (model.relatedAlbums.isNotEmpty()) {
                        item(key = "related_albums") {
                            AlbumEditorialRelatedSection(
                                artistName = model.album?.artistName.orEmpty(),
                                albums = model.relatedAlbums,
                                onArtistClick = { model.album?.let { onEvent(AlbumOverviewUiEvent.OpenArtist(it.artistName)) } },
                                onAlbumClick = { onEvent(AlbumOverviewUiEvent.OpenAlbum(it)) },
                                modifier = Modifier.padding(top = 32.dp),
                            )
                        }
                    }

                    item(key = "bottom_spacer") { Spacer(modifier = Modifier.height(8.dp)) }
                }

                AlbumEditorialTopBar(
                    title = model.album?.title.orEmpty(),
                    album = model.album, albumDurationMs = model.tracks.sumOf { it.durationMs },
                    albumTracks = model.tracks,
                    collapseFraction = topBarAlphaProvider,
                    onBack = { onEvent(AlbumOverviewUiEvent.NavigateBack) },
                    onPlayNext = { onEvent(AlbumOverviewUiEvent.PlayAlbumNext) },
                    onAddToQueue = { onEvent(AlbumOverviewUiEvent.AddAlbumToQueue) },
                    onAddToPlaylist = { onEvent(AlbumOverviewUiEvent.ShowAlbumPlaylistPicker) },
                    modifier = Modifier.align(Alignment.TopStart).statusBarsPadding(),
                )

                if (model.isCreatePlaylistDialogVisible) {
                    CreatePlaylistDialog(
                    retry = model.createPlaylistRetry,
                        onDismiss = { onEvent(AlbumOverviewUiEvent.DismissCreatePlaylistDialog) },
                        onConfirm = { onEvent(AlbumOverviewUiEvent.CreatePlaylist(it)) },
                    )
                } else if (model.playlistPickerTracks.isNotEmpty()) {
                    PlaylistPickerDialog(
                    retry = model.playlistPickerRetry,
                        track = model.playlistPickerTracks.singleOrNull().takeUnless { model.isAlbumPlaylistPicker },
                        album = model.album.takeIf { model.isAlbumPlaylistPicker },
                        onCreate = { onEvent(AlbumOverviewUiEvent.ShowCreatePlaylistDialog) },
                        playlists = model.playlists,
                        onDismiss = { onEvent(AlbumOverviewUiEvent.DismissPlaylistPicker) },
                        onPlaylistSelected = { playlistId ->
                            onEvent(AlbumOverviewUiEvent.AddTrackToPlaylist(playlistId))
                        }
                    )
                }

                // ── Layer 4: Snackbar ─────────────────────────────────────────────────
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = scaledShellBottomPadding + 8.dp)
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Previews
// ---------------------------------------------------------------------------

@Preview(name = "AlbumOverviewScreen — Content", showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun AlbumOverviewContentPreview() {
    AudiophileMusicPlayerTheme {
        AlbumOverviewContent(
            model = previewAlbumOverviewUiModel(),
            snackbarHostState = remember { SnackbarHostState() },
            onEvent = {}
        )
    }
}

@Preview(name = "AlbumOverviewScreen — Liked", showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun AlbumOverviewContentLikedPreview() {
    AudiophileMusicPlayerTheme {
        AlbumOverviewContent(
            model = previewAlbumOverviewUiModel().copy(isLiked = true, currentPlayingTrackId = 2L),
            snackbarHostState = remember { SnackbarHostState() },
            onEvent = {}
        )
    }
}

// ---------------------------------------------------------------------------
// Preview helpers
// ---------------------------------------------------------------------------

/**
 * Constructs a realistic sample model for the album overview screen previews.
 *
 * @return Preview-only [AlbumOverviewUiModel] populated with Kind of Blue data.
 */
private fun previewAlbumOverviewUiModel(): AlbumOverviewUiModel {
    val album = Album(
        id = 1L,
        title = "Kind of Blue",
        artistName = "Miles Davis",
        artUri = null,
        trackCount = 5,
        year = 1959
    )
    val tracks = listOf(
        previewTrack(1L, "So What", 1, 545_000L),
        previewTrack(2L, "Freddie Freeloader", 2, 578_000L),
        previewTrack(3L, "Blue in Green", 3, 327_000L),
        previewTrack(4L, "All Blues", 4, 692_000L),
        previewTrack(5L, "Flamenco Sketches", 5, 566_000L)
    )
    return AlbumOverviewUiModel(
        album = album,
        tracks = tracks,
        currentPlayingTrackId = null,
        isLiked = false,
        totalDurationMs = tracks.sumOf { it.durationMs },
        totalSizeBytes = 220_000_000L,
        discCount = 1,
        losslessTrackCount = 5,
        hiResTrackCount = 5,
        maxSampleRateHz = 96_000,
        maxBitDepth = 24,
        codecSummary = "FLAC"
    )
}

private fun previewTrack(id: Long, title: String, trackNum: Int, durationMs: Long): Track =
    Track(
        id = id,
        title = title,
        artistName = "Miles Davis",
        albumTitle = "Kind of Blue",
        albumId = 1L,
        durationMs = durationMs,
        uri = "content://tracks/$id",
        trackNumber = trackNum,
        discNumber = 1,
        audioFormat = AudioFormat(
            sampleRateHz = 96_000,
            bitDepth = 24,
            channelCount = 2,
            codec = AudioCodec.FLAC,
            isLossless = true
        ),
        fileSizeBytes = 44_000_000L,
        dateAdded = 1_700_000_000L - id * 10_000L
    )
