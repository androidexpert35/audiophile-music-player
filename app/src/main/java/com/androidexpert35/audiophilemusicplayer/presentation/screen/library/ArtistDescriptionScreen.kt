package com.androidexpert35.audiophilemusicplayer.presentation.screen.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SnackbarHost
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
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
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.ArtistDescriptionHeroSection
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.ArtistEditorialActions
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.ArtistEditorialAlbumCarousel
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.ArtistEditorialBackButton
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.EditorialTrackRow
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryViewport
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.SectionHeader
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.EditorialRoboto
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.ArtistDescriptionUiEffect
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.ArtistDescriptionUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.ArtistDescriptionUiModel
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.ArtistDescriptionViewModel
import com.tony.coreui.presentation.components.basescreen.AppBaseScreen
import com.tony.coreui.presentation.components.basescreen.BaseLoadingType

/**
 * Artist description screen entry point.
 *
 * Presents an Editorial artist profile with an immersive portrait or discography
 * mosaic, ranked personal listening history, and local album carousels.
 *
 * The hero extends behind the transparent Android status bar. White system icons
 * remain legible over the hero's dedicated dark top scrim, while a semi-transparent
 * back button provides navigation without an opaque top bar.
 *
 * @param artistName Artist name passed from the navigation back-stack entry.
 * @param viewModel Hilt-provided artist description ViewModel instance.
 */
@Composable
fun ArtistDescriptionScreen(
    artistName: String,
    viewModel: ArtistDescriptionViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // Trigger the initial data load whenever the artist name changes.
    LaunchedEffect(artistName) {
        viewModel.onEvent(ArtistDescriptionUiEvent.Initialize(artistName))
    }

    // Collect one-shot playback errors and surface them via the snackbar.
    LaunchedEffect(Unit) {
        viewModel.uiEffect.collect { effect ->
            when (effect) {
                is ArtistDescriptionUiEffect.PlaybackError -> {
                    snackbarHostState.showSnackbar(effect.message)
                }
            }
        }
    }

    // Edge-to-edge presentation: the transparent status bar overlays
    // a darkened strip of the hero and explicitly uses white system icons.
    AppBaseScreen(
        uiState = uiState,
        onErrorDialogDismiss = viewModel::dismissErrorPopup,
        loadingType = BaseLoadingType.OVERLAY,
        statusBarColor = Color.Transparent,
        useLightStatusIcons = true,
        containerColor = Color.Transparent,
        content = { model ->
            ArtistDescriptionContent(
                model = model,
                snackbarHostState = snackbarHostState,
                onEvent = viewModel::onEvent
            )
        }
    )
}

/**
 * Stateless content composable for the artist description screen.
 *
 * Uses a [LazyColumn] so that all sections (hero, popular tracks, album carousel,
 * appears-on row) participate in a single unified scroll. The hero image is the
 * first item and extends beneath the transparent Android status bar.
 *
 * A semi-transparent circular back button is overlaid in the top-left corner
 * so it remains reachable regardless of the scroll position.
 *
 * @param model Current immutable artist description state.
 * @param snackbarHostState Host for transient playback error messages.
 * @param onEvent Callback emitting user intents to the ViewModel.
 */
@Composable
private fun ArtistDescriptionContent(
    model: ArtistDescriptionUiModel,
    snackbarHostState: SnackbarHostState,
    onEvent: (ArtistDescriptionUiEvent) -> Unit
) {
    val shellBottomPadding = LocalShellBottomPadding.current
    val statusTopPx = WindowInsets.statusBars.getTop(LocalDensity.current)
    val tracksByAlbum = remember(model.allTracks) { model.allTracks.groupBy { it.albumId } }
    val playingTrackId = rememberUpdatedState(model.currentPlayingTrackId)

    Box(Modifier.fillMaxSize().background(AudiophileBlack)
        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))) {
        LibraryViewport(
            shellBottomPadding = shellBottomPadding,
            modifier = Modifier.fillMaxHeight().widthIn(max = 448.5.dp).fillMaxWidth()
                .align(Alignment.TopCenter),
            useSystemFontScale = false,
        ) { scaledShellBottomPadding ->
            ProvideTextStyle(
                TextStyle(
                    fontFamily = EditorialRoboto,
                    letterSpacing = 0.sp,
                    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
                )
            ) {
                Box(Modifier.fillMaxSize()) {
                    val statusTop = with(LocalDensity.current) { statusTopPx.toDp() }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = scaledShellBottomPadding + 24.dp),
                    ) {
                        item(key = "hero") {
                            ArtistDescriptionHeroSection(model)
                        }
                        item(key = "actions") {
                            ArtistEditorialActions(
                                isFollowed = model.isFollowed,
                                onPlay = { onEvent(ArtistDescriptionUiEvent.PlayArtist) },
                                onShuffle = { onEvent(ArtistDescriptionUiEvent.ShuffleArtist) },
                                onFollow = { onEvent(ArtistDescriptionUiEvent.ToggleFollow) },
                                modifier = Modifier.padding(top = 16.dp),
                            )
                        }
                        if (model.popularTracks.isNotEmpty()) {
                            item(key = "popular_header") {
                                SectionHeader(
                                    title = stringResource(R.string.artist_description_popular_tracks_title),
                                    modifier = Modifier.padding(horizontal = LibraryEditorialTokens.PagePadding)
                                        .padding(top = LibraryEditorialTokens.SectionTopGap),
                                )
                            }
                            itemsIndexed(model.popularTracks.take(5), key = { _, track -> track.id }) { index, track ->
                                val isPlaying by remember(track.id) {
                                    derivedStateOf { playingTrackId.value == track.id }
                                }
                                EditorialTrackRow(
                                    track = track,
                                    rank = index + 1,
                                    isCurrentlyPlaying = isPlaying,
                                    onClick = { onEvent(ArtistDescriptionUiEvent.PlayTrack(track)) },
                                    modifier = Modifier.padding(
                                        horizontal = LibraryEditorialTokens.PagePadding - LibraryEditorialTokens.TrackRowInset,
                                    ),
                                )
                            }
                        }
                        if (model.albums.isNotEmpty()) {
                            item(key = "albums") {
                                ArtistEditorialAlbumCarousel(
                                    albums = model.albums,
                                    tracksByAlbum = tracksByAlbum,
                                    isAppearance = false,
                                    onAlbumClick = { onEvent(ArtistDescriptionUiEvent.OpenAlbum(it)) },
                                )
                            }
                        }
                        if (model.appearsOnAlbums.isNotEmpty()) {
                            item(key = "appears_on") {
                                ArtistEditorialAlbumCarousel(
                                    albums = model.appearsOnAlbums,
                                    tracksByAlbum = tracksByAlbum,
                                    isAppearance = true,
                                    onAlbumClick = { onEvent(ArtistDescriptionUiEvent.OpenAlbum(it)) },
                                )
                            }
                        }
                    }

                    ArtistEditorialBackButton(
                        onBack = { onEvent(ArtistDescriptionUiEvent.NavigateBack) },
                        modifier = Modifier.align(Alignment.TopStart)
                            .padding(start = 16.dp, top = statusTop + 12.dp),
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
                .navigationBarsPadding().padding(bottom = shellBottomPadding + 8.dp),
        )
    }
}

// ---------------------------------------------------------------------------
// Previews
// ---------------------------------------------------------------------------

@Preview(
    name = "ArtistDescriptionScreen — Pixel",
    widthDp = 411, heightDp = 860,
    showBackground = true,
    backgroundColor = 0xFF090B10
)
@Composable
private fun ArtistDescriptionScreenPlayingPreview() {
    AudiophileMusicPlayerTheme {
        val snackbarHostState = remember { SnackbarHostState() }
        ArtistDescriptionContent(
            model = previewArtistDescriptionUiModel(),
            snackbarHostState = snackbarHostState,
            onEvent = {}
        )
    }
}

@Preview(name = "ArtistDescriptionScreen — 384 dp", widthDp = 384, heightDp = 844, showBackground = true)
@Preview(
    name = "ArtistDescriptionScreen — Samsung/Oppo",
    widthDp = 360, heightDp = 800,
    showBackground = true,
    backgroundColor = 0xFF090B10
)
@Composable
private fun ArtistDescriptionScreenNoImagePreview() {
    AudiophileMusicPlayerTheme {
        val snackbarHostState = remember { SnackbarHostState() }
        ArtistDescriptionContent(
            model = previewArtistDescriptionUiModel().copy(artistImageUrl = null),
            snackbarHostState = snackbarHostState,
            onEvent = {}
        )
    }
}

/**
 * Builds a realistic sample model for the artist description screen previews.
 *
 * Uses Miles Davis as the subject with a curated subset of his real catalogue
 * so that the popular tracks row, album carousel, and appears-on row all render.
 *
 * @return Preview-only [ArtistDescriptionUiModel].
 */
private fun previewArtistDescriptionUiModel(): ArtistDescriptionUiModel {
    val albumKOB = Album(id = 1L, title = "Kind of Blue", artistName = "Miles Davis", artUri = null, trackCount = 5, year = 1959)
    val albumBB = Album(id = 2L, title = "Bitches Brew", artistName = "Miles Davis", artUri = null, trackCount = 4, year = 1970)
    val albumFeat = Album(id = 3L, title = "Giant Steps", artistName = "John Coltrane", artUri = null, trackCount = 8, year = 1960)

    val tracks = listOf(
        previewTrack(1L, "So What", albumKOB),
        previewTrack(2L, "Freddie Freeloader", albumKOB),
        previewTrack(3L, "Blue in Green", albumKOB),
        previewTrack(4L, "Pharaoh's Dance", albumBB),
        previewTrack(5L, "Miles Runs the Voodoo Down", albumBB)
    )

    return ArtistDescriptionUiModel(
        artistName = "Miles Davis",
        artistImageUrl = null,
        popularTracks = tracks,
        allTracks = tracks,
        albums = listOf(albumKOB, albumBB),
        appearsOnAlbums = listOf(albumFeat),
        currentPlayingTrackId = 1L,
        isFollowed = false,
        albumCount = 2,
        totalDurationMs = tracks.sumOf { it.durationMs },
        losslessTrackCount = 5,
        hiResTrackCount = 3,
        maxSampleRateHz = 96_000,
        maxBitDepth = 24,
        codecSummary = "FLAC"
    )
}

private fun previewTrack(id: Long, title: String, album: Album): Track = Track(
    id = id,
    title = title,
    artistName = "Miles Davis",
    albumTitle = album.title,
    albumId = album.id,
    durationMs = 300_000L + id * 30_000L,
    uri = "content://tracks/$id",
    trackNumber = id.toInt(),
    discNumber = 1,
    audioFormat = AudioFormat(
        sampleRateHz = 96_000,
        bitDepth = 24,
        channelCount = 2,
        codec = AudioCodec.FLAC,
        isLossless = true
    ),
    fileSizeBytes = 50_000_000L,
    dateAdded = 1_700_000_000L - id * 10_000L
)
