package com.androidexpert35.audiophilemusicplayer.presentation.screen.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.TelemetryStatus
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.PlaybackState
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.PlaybackStatus
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.QueueState
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.RepeatMode
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.ShuffleMode
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.ARTWORK_SHADOW_ROOM
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.BlurredBackground
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerArtworkCarousel
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerBottomSheet
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerContextSection
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerDragHandle
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerEmptyState
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.LyricsState
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.PlayerUiEffect
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.PlayerUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.PlayerUiModel
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.PlayerViewModel
import com.tony.coreui.presentation.components.basescreen.AppBaseScreen
import com.tony.coreui.presentation.components.basescreen.BaseLoadingType

/**
 * Now-playing screen entry point.
 *
 * Collects [PlayerViewModel.uiState], [PlayerViewModel.positionFlow],
 * [PlayerViewModel.telemetryFlow], and [PlayerViewModel.lyricsFlow], then delegates
 * rendering to the stateless [PlayerContent] composable.
 *
 * `telemetryFlow`, `positionFlow`, and `lyricsFlow` are collected without `by` (as
 * [State] references) so that [PlayerScreen] does **not** subscribe to their individual
 * ticks. Only the leaf composables (`AudioInfoRow`, `SeekBar`, `LyricsSheet`) read the
 * [State.value] inside their own composition bodies, scoping recompositions to those
 * narrow leaves.
 *
 * @param isOpen Whether the player overlay is logically visible. Used by
 *   [PlayerBottomSheet] to reset its internal drag offset when the player reopens.
 * @param onDismissRequest Callback closing the sheet and returning to the previous destination.
 * @param viewModel Hilt-provided ViewModel instance.
 */
@Composable
fun PlayerScreen(
    isOpen: Boolean,
    onDismissRequest: () -> Unit,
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

    LaunchedEffect(viewModel) {
        viewModel.uiEffect.collect { effect ->
            when (effect) {
                is PlayerUiEffect.PlaybackError -> snackbarHostState.showSnackbar(effect.message)
                is PlayerUiEffect.TrackChanged -> Unit // Could trigger haptic feedback
            }
        }
    }



    Box(modifier = Modifier.fillMaxSize()) {
        PlayerBottomSheet(
            isOpen = isOpen,
            onDismissRequest = onDismissRequest
        ) {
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
                        onEvent = viewModel::onEvent
                    )
                }
            )
        }
    }
}

/**
 * Places a rounded, shadowed square cover over the blurred album background, with the
 * controls anchored in the space beneath it (beside it on wide landscape windows).
 * Position and telemetry are read only in their respective controls.
 *
 * @param model Current immutable UI state (no telemetry — delivered separately).
 * @param positionState Live position + duration [State]. Read only inside `SeekBar`.
 * @param telemetryState Live telemetry [State]. Read only inside `AudioInfoRow`.
 * @param lyricsState Live lyrics [State]. Read only inside `LyricsSheet`.
 * @param snackbarHostState Host for displaying transient error messages.
 * @param onEvent Callback emitting user intents to the ViewModel.
 */
@Composable
internal fun PlayerContent(
    model: PlayerUiModel,
    positionState: State<Pair<Long, Long>>,
    telemetryState: State<AudioTelemetry>,
    lyricsState: State<LyricsState>,
    snackbarHostState: SnackbarHostState,
    onEvent: (PlayerUiEvent) -> Unit
) {
    val currentTrack = model.playbackState.currentTrack

    Box(modifier = Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        if (currentTrack != null) {
            BlurredBackground(albumId = currentTrack.albumId, localArtUri = currentTrack.artUri)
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
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val controls: @Composable (Modifier, FloatArray?) -> Unit = { bounds, anchors ->
                        PlayerContextSection(
                            track = track,
                            model = model,
                            lyricsState = lyricsState,
                            telemetryState = telemetryState,
                            positionState = positionState,
                            onEvent = onEvent,
                            anchors = anchors,
                            modifier = bounds.windowInsetsPadding(
                                WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
                            ).navigationBarsPadding()
                        )
                    }
                    val artwork: @Composable (Modifier, Dp) -> Unit = { bounds, horizontalInset ->
                        PlayerArtworkCarousel(
                            track = track,
                            queueTracks = model.queueState.tracks,
                            onTrackClick = { onEvent(PlayerUiEvent.NavigateToAlbum(it.albumId)) },
                            onSkipNext = { onEvent(PlayerUiEvent.SkipNext) },
                            onSkipPrevious = { onEvent(PlayerUiEvent.SkipPrevious) },
                            horizontalInset = horizontalInset,
                            modifier = bounds
                        )
                    }
                    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

                    val handleTop = if (maxWidth > maxHeight && maxWidth >= 600.dp) {
                        Row(Modifier.fillMaxSize()) {
                            artwork(
                                Modifier.weight(1f).fillMaxSize().statusBarsPadding().navigationBarsPadding(),
                                24.dp
                            )
                            controls(Modifier.weight(1.15f).fillMaxSize().statusBarsPadding(), null)
                        }
                        statusBarHeight + DragHandleTop
                    } else {
                        // Apple Music proportions, as fractions of the whole screen height (the
                        // reference and typical Android phones share a ~2.17 aspect ratio, so
                        // screen-relative anchors reproduce its layout regardless of how tall the
                        // system bars are): handle, square cover spanning 86.5 % of the width, then
                        // each control row.
                        val navigationBarHeight = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                        val handle = maxOf(
                            statusBarHeight + DragHandleTop,
                            maxHeight * HandleCenterFraction - DragHandleHeight / 2
                        )
                        val artworkTop = maxOf(
                            handle + DragHandleHeight + ArtworkTopGap,
                            maxHeight * ArtworkTopFraction
                        )
                        val artworkInset = maxWidth * ArtworkInsetFraction
                        val artworkSize = (maxWidth - artworkInset * 2)
                            .coerceAtMost(maxHeight - artworkTop - navigationBarHeight - MinControlsHeight)
                            .coerceAtLeast(0.dp)
                        val panelTop = artworkTop + artworkSize
                        val panelHeight = (maxHeight - panelTop - navigationBarHeight).coerceAtLeast(1.dp)
                        val anchors = FloatArray(ScreenControlAnchors.size) { index ->
                            (maxHeight * ScreenControlAnchors[index] - panelTop) / panelHeight
                        }
                        artwork(
                            Modifier.padding(top = (artworkTop - ARTWORK_SHADOW_ROOM).coerceAtLeast(0.dp))
                                .fillMaxWidth()
                                .height(artworkSize + ARTWORK_SHADOW_ROOM * 2),
                            artworkInset
                        )
                        controls(Modifier.padding(top = panelTop).fillMaxSize(), anchors)
                        handle
                    }
                    PlayerDragHandle(Modifier.align(Alignment.TopCenter).padding(top = handleTop))
                }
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

private val DragHandleTop = 10.dp
private val DragHandleHeight = 5.dp
private val ArtworkTopGap = 19.dp
private const val ArtworkInsetFraction = 0.0675f
private val MinControlsHeight = 330.dp

// Measured on the Apple Music now-playing screen, as fractions of the full screen height.
private const val HandleCenterFraction = 0.0853f
private const val ArtworkTopFraction = 0.1105f

/** Metadata, seek track, transport, volume and shortcut rows. */
private val ScreenControlAnchors = floatArrayOf(0.5857f, 0.6539f, 0.7636f, 0.8676f, 0.918f)

// ---------------------------------------------------------------------------
// Previews
// ---------------------------------------------------------------------------

@Preview(name = "Player Screen - Playing", showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun PlayerScreenPlayingPreview() {
    val snackbarHostState = remember { SnackbarHostState() }
    val previewModel = previewPlayerUiModel()
    val positionState: State<Pair<Long, Long>> = remember {
        mutableStateOf(previewModel.playbackState.positionMs to previewModel.playbackState.durationMs)
    }
    val telemetryState: State<AudioTelemetry> = remember {
        mutableStateOf(previewAudioTelemetry())
    }
    val lyricsState: State<LyricsState> = remember { mutableStateOf(LyricsState.Idle) }

    AudiophileMusicPlayerTheme {
        PlayerBottomSheet(
            isOpen = true,
            onDismissRequest = {}
        ) {
            PlayerContent(
                model = previewModel,
                positionState = positionState,
                telemetryState = telemetryState,
                lyricsState = lyricsState,
                snackbarHostState = snackbarHostState,
                onEvent = {}
            )
        }
    }
}

@Preview(name = "Player Screen - Empty", showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun PlayerScreenEmptyPreview() {
    val snackbarHostState = remember { SnackbarHostState() }
    val positionState: State<Pair<Long, Long>> = remember { mutableStateOf(0L to 0L) }
    val telemetryState: State<AudioTelemetry> = remember { mutableStateOf(AudioTelemetry.IDLE) }
    val lyricsState: State<LyricsState> = remember { mutableStateOf(LyricsState.Idle) }

    AudiophileMusicPlayerTheme {
        PlayerBottomSheet(
            isOpen = true,
            onDismissRequest = {}
        ) {
            PlayerContent(
                model = PlayerUiModel(),
                positionState = positionState,
                telemetryState = telemetryState,
                lyricsState = lyricsState,
                snackbarHostState = snackbarHostState,
                onEvent = {}
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Preview data helpers
// ---------------------------------------------------------------------------

private fun previewPlayerUiModel(): PlayerUiModel {
    val track = previewTrack()
    return PlayerUiModel(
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
        )
    )
}

private fun previewAudioTelemetry(): AudioTelemetry = AudioTelemetry(
    streamInfo = com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputStreamInfo.Pcm(
        codec = AudioCodec.FLAC,
        sampleRateHz = 96_000,
        bitDepth = 24,
        bitrateKbps = 3_200,
    ),
    isOffloaded = TelemetryStatus.ACTIVE,
    isDirectPlayback = TelemetryStatus.ACTIVE,
    isBitPerfect = TelemetryStatus.ACTIVE,
)

private fun previewTrack(): Track = Track(
    id = 1L,
    title = "So What",
    artistName = "Miles Davis",
    albumTitle = "Kind of Blue",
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
