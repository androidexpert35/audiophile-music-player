package com.androidexpert35.audiophilemusicplayer.presentation.screen.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioPathStatus
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.BitPerfectDiagnostics
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.DsdOutputMode
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.DsdRate
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputRouteKind
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputStreamInfo
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.TelemetryStatus
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.PlaybackState
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.PlaybackStatus
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.QueueState
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.RepeatMode
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.ShuffleMode
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.AppViewport
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion.OverlayMotionState
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion.rememberOverlayMotionState
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.BlurredBackground
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlaybackControls
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerArtworkCarousel
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerBottomSheet
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerDragHandle
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerEmptyState
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerHeader
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerLayoutTokens
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerSignalLine
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerTelemetrySheetHost
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerUtilityRow
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.SeekBar
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.TrackInfoRow
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.LyricsState
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.PlayerEqualizerState
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.PlayerUiEffect
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.PlayerUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.PlayerUiModel
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.PlayerViewModel
import com.tony.coreui.presentation.components.basescreen.AppBaseScreen
import com.tony.coreui.presentation.components.basescreen.BaseLoadingType
import kotlinx.coroutines.launch

/**
 * Now-playing screen entry point.
 *
 * Collects [PlayerViewModel.uiState], [PlayerViewModel.positionFlow],
 * [PlayerViewModel.telemetryFlow], and [PlayerViewModel.lyricsFlow], then delegates
 * rendering to the stateless [PlayerContent] composable.
 *
 * `telemetryFlow`, `positionFlow`, and `lyricsFlow` are collected without `by` (as
 * [State] references) so that [PlayerScreen] does **not** subscribe to their individual
 * ticks. Only the leaf composables (`PlayerOutputPill`, `PlayerTelemetrySheetHost`,
 * `SeekBar`, `LyricsSheet`) read the [State.value] inside their own composition bodies, scoping
 * recompositions to those narrow leaves.
 *
 * @param isOpen Whether the player overlay is logically visible.
 * @param motion Position of the player layer, driven by its gestures.
 * @param onDismissRequest Callback closing the sheet and returning to the previous destination.
 * @param onOpenEqualizer Callback showing the equalizer above the player.
 * @param coverModifier Marks the large cover, so it can travel to and from the mini player.
 * @param viewModel Hilt-provided ViewModel instance.
 */
@Composable
fun PlayerScreen(
    isOpen: Boolean,
    motion: OverlayMotionState,
    onDismissRequest: () -> Unit,
    onOpenEqualizer: () -> Unit,
    coverModifier: Modifier = Modifier,
    viewModel: PlayerViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val positionState: State<Pair<Long, Long>> =
        viewModel.positionFlow.collectAsStateWithLifecycle()

    val telemetryState: State<AudioTelemetry> =
        viewModel.telemetryFlow.collectAsStateWithLifecycle()

    // Collected without `by` so PlayerScreen does not subscribe to lyrics ticks.
    // Only LyricsSheet reads lyricsState.value inside its body.
    val lyricsState: State<LyricsState> =
        viewModel.lyricsFlow.collectAsStateWithLifecycle()

    val currentOnDismissRequest by rememberUpdatedState(onDismissRequest)
    LaunchedEffect(viewModel) {
        viewModel.uiEffect.collect { effect ->
            when (effect) {
                // Launched so a showing snackbar never holds back the player's exit.
                is PlayerUiEffect.PlaybackError -> launch { snackbarHostState.showSnackbar(effect.message) }
                is PlayerUiEffect.LeftForPage -> currentOnDismissRequest()
                is PlayerUiEffect.TrackChanged -> Unit // Could trigger haptic feedback
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        PlayerBottomSheet(
            isOpen = isOpen,
            motion = motion,
            onDismissRequest = onDismissRequest
        ) {
            AppViewport(Modifier.fillMaxSize()) {
                AppBaseScreen(
                    uiState = uiState,
                    onErrorDialogDismiss = viewModel::dismissErrorPopup,
                    loadingType = BaseLoadingType.NONE,
                    statusBarColor = Color.Transparent,
                    useLightStatusIcons = true,
                    containerColor = Color.Transparent,
                    content = { model ->
                        PlayerContent(
                            model = model,
                            positionState = positionState,
                            telemetryState = telemetryState,
                            lyricsState = lyricsState,
                            snackbarHostState = snackbarHostState,
                            onDismissRequest = onDismissRequest,
                            onEvent = viewModel::onEvent,
                            // Collected only inside the open "Go to" menu: the lookups run
                            // while it shows, and a photo landing never recomposes the player.
                            artistImages = { viewModel.artistImagesFlow.collectAsStateWithLifecycle().value },
                            equalizerState = { viewModel.equalizerFlow.collectAsStateWithLifecycle().value },
                            onOpenEqualizer = onOpenEqualizer,
                            coverModifier = coverModifier
                        )
                    }
                )
            }
        }
    }
}

/**
 * Stateless content composable for the now-playing screen (design "Variant B").
 *
 * Top to bottom, straight on the blurred backdrop with no card: drag handle, header
 * (dismiss · "From the album" · more menu), square artwork, title / artist / like,
 * signal line, seek bar, transport row and — pinned to the bottom — the Lyrics ·
 * output · Queue row. The artwork is the only flexible element: it keeps the design
 * size when there is room and shrinks (staying square and centred) on short screens or
 * large font scales before any text or control does. Spare height opens up above the
 * bottom row.
 *
 * Recomposition scoping:
 * 1. The source format and bitrate come directly from the indexed track metadata.
 * 2. [telemetryState] is passed down without reading `.value` here; only
 *    `PlayerOutputPill` and the open telemetry sheet read it.
 * 3. [positionState] reaches `SeekBar` and `LyricsSheet` as lambdas; only they read it.
 * 4. [lyricsState] is forwarded to `PlayerUtilityRow` without reading `.value` here;
 *    only `LyricsSheet` (and the lyrics click handler) read it.
 * 5. Sheet and menu visibility lives in `PlayerHeader` (menu), `PlayerUtilityRow`
 *    (queue, lyrics) and a visibility [State] read only by `PlayerTelemetrySheetHost`,
 *    so opening any overlay never recomposes this tree.
 *
 * @param model Current immutable UI state (no telemetry — delivered separately).
 * @param positionState Live position + duration [State]. Read only inside leaves.
 * @param telemetryState Live telemetry [State]. Read only inside leaves.
 * @param lyricsState Live lyrics [State]. Read only inside `LyricsSheet`.
 * @param snackbarHostState Host for displaying transient error messages.
 * @param onDismissRequest Callback closing the player sheet (header chevron).
 * @param onEvent Callback emitting user intents to the ViewModel.
 * @param artistImages Photos of the credited artists keyed by name; called only inside the
 *   header's open "Go to" menu, so the lookups behind it run only while the menu shows.
 * @param equalizerState State of the equalizer; called only inside the same open menu.
 * @param onOpenEqualizer Callback showing the equalizer above the player.
 */
@Composable
private fun PlayerContent(
    model: PlayerUiModel,
    positionState: State<Pair<Long, Long>>,
    telemetryState: State<AudioTelemetry>,
    lyricsState: State<LyricsState>,
    snackbarHostState: SnackbarHostState,
    onDismissRequest: () -> Unit,
    onEvent: (PlayerUiEvent) -> Unit,
    artistImages: @Composable () -> Map<String, String> = { emptyMap() },
    equalizerState: @Composable () -> PlayerEqualizerState = { PlayerEqualizerState.Off },
    onOpenEqualizer: () -> Unit = {},
    coverModifier: Modifier = Modifier
) {
    val currentTrack = model.playbackState.currentTrack

    Box(modifier = Modifier.fillMaxSize()) {
        // Solid background fallback shown before BlurredBackground renders
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        )

        if (currentTrack != null) {
            BlurredBackground(albumId = currentTrack.albumId)
        }

        AnimatedVisibility(
            visible = currentTrack != null,
            enter = fadeIn(tween(MotionTokens.DurationMedium, easing = MotionTokens.EasingEmphasizedDecelerate)) +
                slideInVertically(
                    animationSpec = tween(MotionTokens.DurationLong, easing = MotionTokens.EasingEmphasizedDecelerate),
                    initialOffsetY = { it / 10 }
                ),
            exit = fadeOut(tween(MotionTokens.DurationShort, easing = MotionTokens.EasingEmphasizedAccelerate)) +
                slideOutVertically(
                    animationSpec = tween(MotionTokens.DurationShort, easing = MotionTokens.EasingEmphasizedAccelerate),
                    targetOffsetY = { it / 12 }
                )
        ) {
            currentTrack?.let { track ->
                // Shared by the signal line and the output pill. Passed down as a State
                // object and read only by PlayerTelemetrySheetHost.
                val telemetrySheetVisible: MutableState<Boolean> = remember { mutableStateOf(false) }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    // Landscape and very short windows cannot fit the fixed controls: the layout
                    // then scrolls with a fixed-size artwork instead of squashing the controls.
                    val isShortWindow = maxHeight < PlayerLayoutTokens.ShortWindowHeight
                    val shortWindowArtwork = min(
                        maxWidth - PlayerLayoutTokens.ScreenPadding * 2,
                        PlayerLayoutTokens.ShortWindowArtwork
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (isShortWindow) Modifier.verticalScroll(rememberScrollState()) else Modifier
                            ),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Everything but the bottom row. It wraps its content, so the spare
                        // height falls between it and the bottom row (SpaceBetween).
                        Column(
                            modifier = if (isShortWindow) {
                                Modifier.fillMaxWidth()
                            } else {
                                Modifier
                                    .weight(1f, fill = false)
                                    .fillMaxWidth()
                            },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Spacer(modifier = Modifier.height(PlayerLayoutTokens.HandleTop))
                            PlayerDragHandle()
                            Spacer(modifier = Modifier.height(PlayerLayoutTokens.HeaderTop))

                            PlayerHeader(
                                albumTitle = track.albumTitle,
                                albumId = track.albumId,
                                artistName = track.artistName,
                                artwork = com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.rememberTrackArtworkData(track),
                                onDismiss = onDismissRequest,
                                onEvent = onEvent,
                                artistImages = artistImages,
                                equalizerState = equalizerState,
                                onOpenEqualizer = onOpenEqualizer,
                                track = track,
                                modifier = Modifier.padding(horizontal = PlayerLayoutTokens.TouchRowPadding)
                            )

                            Spacer(modifier = Modifier.height(PlayerLayoutTokens.ArtworkTop))

                            // Takes whatever height is left (never more than a full-width
                            // square), so short screens shrink the artwork first.
                            PlayerArtworkCarousel(
                                track = track,
                                queueTracks = model.queueState.tracks,
                                onTrackClick = { displayedTrack ->
                                    onEvent(PlayerUiEvent.NavigateToAlbum(displayedTrack.albumId))
                                },
                                onSkipNext = { onEvent(PlayerUiEvent.SkipNext) },
                                onSkipPrevious = { onEvent(PlayerUiEvent.SkipPrevious) },
                                modifier = if (isShortWindow) {
                                    Modifier.size(shortWindowArtwork).then(coverModifier)
                                } else {
                                    Modifier
                                        .weight(1f, fill = false)
                                        .padding(horizontal = PlayerLayoutTokens.ScreenPadding)
                                        .aspectRatio(1f)
                                        .then(coverModifier)
                                }
                            )

                            Spacer(modifier = Modifier.height(PlayerLayoutTokens.TitleTop))

                            TrackInfoRow(
                                title = track.title,
                                artist = track.artistName,
                                isFavorite = model.likedSongIds.contains(track.id),
                                onLikeClick = { onEvent(PlayerUiEvent.ToggleLikeSong(track.id)) },
                                modifier = Modifier.padding(
                                    start = PlayerLayoutTokens.ContentPadding,
                                    end = PlayerLayoutTokens.ContentPadding - PlayerLayoutTokens.TouchSlack
                                )
                            )

                            Spacer(modifier = Modifier.height(PlayerLayoutTokens.SignalTop))

                            PlayerSignalLine(
                                audioFormat = track.audioFormat,
                                bitrateKbps = track.bitrateKbps,
                                onClick = { telemetrySheetVisible.value = true },
                                modifier = Modifier
                                    .align(Alignment.Start)
                                    .padding(horizontal = PlayerLayoutTokens.ContentPadding)
                            )

                            Spacer(modifier = Modifier.height(PlayerLayoutTokens.SeekTop))

                            SeekBar(
                                positionMs = { positionState.value.first },
                                durationMs = { positionState.value.second },
                                onEvent = onEvent,
                                modifier = Modifier.padding(horizontal = PlayerLayoutTokens.ContentPadding)
                            )

                            Spacer(modifier = Modifier.height(PlayerLayoutTokens.TransportTop))

                            PlaybackControls(
                                playbackStatus = model.playbackState.status,
                                shuffleMode = model.queueState.shuffleMode,
                                repeatMode = model.queueState.repeatMode,
                                onEvent = onEvent,
                                modifier = Modifier.padding(horizontal = PlayerLayoutTokens.TransportPadding)
                            )

                            Spacer(modifier = Modifier.height(PlayerLayoutTokens.UtilityMinTop))
                        }

                        PlayerUtilityRow(
                            track = track,
                            queueState = model.queueState,
                            lyricsState = lyricsState,
                            positionMs = { positionState.value.first },
                            telemetryState = telemetryState,
                            onOutputClick = { telemetrySheetVisible.value = true },
                            onEvent = onEvent,
                            modifier = Modifier.padding(horizontal = PlayerLayoutTokens.UtilityPadding)
                        )
                }
                }

                PlayerTelemetrySheetHost(
                    visible = telemetrySheetVisible,
                    audioFormat = track.audioFormat,
                    telemetryState = telemetryState,
                    albumId = track.albumId,
                    onDismiss = { telemetrySheetVisible.value = false }
                )
            }
        }

        if (currentTrack == null) {
            PlayerEmptyState()
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 8.dp)
        )
    }
}

// ---------------------------------------------------------------------------
// Previews
// ---------------------------------------------------------------------------

/** Renders [PlayerContent] inside the sheet with fixed preview states. */
@Composable
private fun PlayerPreviewFrame(model: PlayerUiModel, telemetry: AudioTelemetry) {
    val snackbarHostState = remember { SnackbarHostState() }
    val positionState: State<Pair<Long, Long>> = remember {
        mutableStateOf(model.playbackState.positionMs to model.playbackState.durationMs)
    }
    val telemetryState: State<AudioTelemetry> = remember { mutableStateOf(telemetry) }
    val lyricsState: State<LyricsState> = remember { mutableStateOf(LyricsState.Idle) }

    AudiophileMusicPlayerTheme {
        PlayerBottomSheet(
            isOpen = true,
            motion = rememberOverlayMotionState(isOpen = true),
            onDismissRequest = {}
        ) {
            PlayerContent(
                model = model,
                positionState = positionState,
                telemetryState = telemetryState,
                lyricsState = lyricsState,
                snackbarHostState = snackbarHostState,
                onDismissRequest = {},
                onEvent = {}
            )
        }
    }
}

@Preview(name = "Player — Hi-Res FLAC, USB bit-perfect", widthDp = 390, heightDp = 844,
    showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun PlayerScreenPlayingPreview() {
    PlayerPreviewFrame(previewPlayerUiModel(previewTrack()), previewAudioTelemetry())
}

@Preview(name = "Player — Empty", widthDp = 390, heightDp = 844,
    showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun PlayerScreenEmptyPreview() {
    PlayerPreviewFrame(PlayerUiModel(), AudioTelemetry.IDLE)
}

@Preview(name = "Player — lossy MP3, speaker", widthDp = 390, heightDp = 844,
    showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun PlayerScreenLossyPreview() {
    val track = previewTrack().copy(
        audioFormat = AudioFormat(44_100, 16, 2, AudioCodec.MP3, false),
        fileSizeBytes = 22_600_000L,
    )
    PlayerPreviewFrame(
        previewPlayerUiModel(track),
        AudioTelemetry(
            streamInfo = OutputStreamInfo.Pcm(AudioCodec.MP3, 44_100, 16, 320),
            bitPerfectDiagnostics = BitPerfectDiagnostics(outputRouteKind = OutputRouteKind.BUILT_IN),
        )
    )
}

@Preview(name = "Player — native DSD64", widthDp = 390, heightDp = 844,
    showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun PlayerScreenDsdPreview() {
    val track = previewTrack().copy(
        audioFormat = AudioFormat(DsdRate.DSD64.sampleRateHz, 1, 2, AudioCodec.DSD_64, true),
    )
    PlayerPreviewFrame(
        previewPlayerUiModel(track),
        previewAudioTelemetry().copy(
            streamInfo = OutputStreamInfo.Dsd(
                codec = AudioCodec.DSD_64,
                sourceContainer = "DSF",
                sourceDsdRate = DsdRate.DSD64,
                outputMode = DsdOutputMode.NativeDsd(maxRate = DsdRate.DSD64),
            )
        )
    )
}

@Preview(name = "Player — Bluetooth, not bit-perfect", widthDp = 390, heightDp = 844,
    showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun PlayerScreenBluetoothPreview() {
    PlayerPreviewFrame(
        previewPlayerUiModel(previewTrack()),
        previewAudioTelemetry().copy(
            isDirectPlayback = TelemetryStatus.INACTIVE,
            isBitPerfect = TelemetryStatus.INACTIVE,
            bitPerfectDiagnostics = BitPerfectDiagnostics(outputRouteKind = OutputRouteKind.BLUETOOTH),
        )
    )
}

@Preview(name = "Player — very long title and artist", widthDp = 390, heightDp = 844,
    showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun PlayerScreenLongTextPreview() {
    val track = previewTrack().copy(
        title = "Symphony No. 9 in D minor, Op. 125 \"Choral\": IV. Presto — Allegro assai",
        artistName = "Berliner Philharmoniker, Herbert von Karajan, Gundula Janowitz, Hilde Rössel-Majdan",
        albumTitle = "Beethoven: The Complete Symphonies (Remastered 2024 Deluxe Edition)",
    )
    PlayerPreviewFrame(previewPlayerUiModel(track), previewAudioTelemetry())
}

@Preview(name = "Player — font scale 1.3", widthDp = 390, heightDp = 844, fontScale = 1.3f,
    showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun PlayerScreenLargeFontPreview() {
    PlayerPreviewFrame(previewPlayerUiModel(previewTrack()), previewAudioTelemetry())
}

@Preview(name = "Player — 360 × 640 dp", widthDp = 360, heightDp = 640,
    showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun PlayerScreenSmallDevicePreview() {
    PlayerPreviewFrame(previewPlayerUiModel(previewTrack()), previewAudioTelemetry())
}

// ---------------------------------------------------------------------------
// Preview data helpers
// ---------------------------------------------------------------------------

private fun previewPlayerUiModel(track: Track): PlayerUiModel = PlayerUiModel(
    playbackState = PlaybackState(
        status = PlaybackStatus.PLAYING,
        currentTrack = track,
        positionMs = 97_000L,
        durationMs = track.durationMs,
        playbackSpeed = 1.0f
    ),
    queueState = QueueState(
        tracks = listOf(track),
        currentIndex = 0,
        repeatMode = RepeatMode.ALL,
        shuffleMode = ShuffleMode.OFF
    ),
    likedSongIds = setOf(track.id)
)

private fun previewAudioTelemetry(): AudioTelemetry = AudioTelemetry(
    streamInfo = OutputStreamInfo.Pcm(
        codec = AudioCodec.FLAC,
        sampleRateHz = 96_000,
        bitDepth = 24,
        bitrateKbps = 3_200,
    ),
    isOffloaded = TelemetryStatus.ACTIVE,
    isDirectPlayback = TelemetryStatus.ACTIVE,
    isBitPerfect = TelemetryStatus.ACTIVE,
    bitPerfectDiagnostics = BitPerfectDiagnostics(
        pathStatus = AudioPathStatus.DIRECT_BIT_PERFECT,
        outputRouteKind = OutputRouteKind.USB,
    ),
)

private fun previewTrack(): Track = Track(
    id = 1L,
    title = "Nocturne in Blue",
    artistName = "Aria Lenz",
    albumTitle = "Night Sessions",
    albumId = 7L,
    durationMs = 565_000L,
    uri = "content://media/external/audio/media/1",
    trackNumber = 1,
    discNumber = 1,
    audioFormat = AudioFormat(
        sampleRateHz = 96_000,
        bitDepth = 24,
        channelCount = 2,
        codec = AudioCodec.FLAC,
        isLossless = true
    ),
    fileSizeBytes = 226_000_000L,
    dateAdded = 0L
)

@Preview(name = "Player — landscape (scrolls)", widthDp = 844, heightDp = 390,
    showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun PlayerScreenLandscapePreview() {
    PlayerPreviewFrame(previewPlayerUiModel(previewTrack()), previewAudioTelemetry())
}
