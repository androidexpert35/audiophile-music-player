package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.domain.model.track.extractNavigableArtistNames
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.estimateBitrateKbps
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.LyricsState
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.PlayerUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.PlayerUiModel
import kotlin.math.roundToInt

/**
 * Connects the track actions and transport to the player, keeping sheet visibility
 * local and subscribing to fast playback updates only in the controls that use them.
 */
@Composable
internal fun PlayerContextSection(
    track: Track,
    model: PlayerUiModel,
    lyricsState: State<LyricsState>,
    telemetryState: State<AudioTelemetry>,
    positionState: State<Pair<Long, Long>>,
    onEvent: (PlayerUiEvent) -> Unit,
    anchors: FloatArray? = null,
    modifier: Modifier = Modifier
) {
    val queueState = model.queueState
    val fallbackBitrate = remember(track.fileSizeBytes, track.durationMs) { estimateBitrateKbps(track) }
    // Local dialog / sheet states — changes here recompose only this narrow composable.
    var showQueueSheet by remember { mutableStateOf(false) }
    var showLyricsSheet by remember { mutableStateOf(false) }
    var showDestinationDialog by remember { mutableStateOf(false) }

    // Memoize artist navigation choices once per track — extracting and splitting
    // the artist string is O(N) and should not run on every recomposition.
    val artistChoices = remember(track.artistName) {
        extractNavigableArtistNames(track.artistName)
    }
    val canOpenAlbum = track.albumId != 0L && track.albumTitle.isNotBlank()
    val canOpenDestinations = canOpenAlbum || artistChoices.isNotEmpty()

    PlayerTelemetrySection(
        audioFormat = track.audioFormat,
        telemetryState = telemetryState,
        fallbackBitrateKbps = fallbackBitrate,
        albumId = track.albumId
    ) { openDetails ->
        BoxWithConstraints(modifier) {
            val inset = (maxWidth * ControlsInsetFraction).coerceIn(16.dp, 44.dp)
            // Allow large accessibility fonts or a short multi-window viewport to scroll.
            AnchoredControls(
                panelHeight = maxHeight,
                anchors = anchors ?: PanelControlAnchors,
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            ) {
                TrackInfoRow(
                    title = track.title,
                    supportingText = track.artistName.ifBlank { track.albumTitle },
                    isFavorite = track.id in model.likedSongIds,
                    onLikeClick = { onEvent(PlayerUiEvent.ToggleLikeSong(track.id)) },
                    onDestinationClick = { showDestinationDialog = true },
                    isDestinationEnabled = canOpenDestinations,
                    modifier = Modifier.padding(horizontal = inset)
                )
                SeekBar(
                    positionMs = { positionState.value.first },
                    durationMs = { positionState.value.second },
                    onEvent = onEvent,
                    quality = {
                        AudioInfoRow(
                            telemetryState = telemetryState,
                            onClick = openDetails
                        )
                    },
                    modifier = Modifier.padding(horizontal = inset)
                )
                PlaybackControls(
                    playbackStatus = model.playbackState.status,
                    shuffleMode = queueState.shuffleMode,
                    repeatMode = queueState.repeatMode,
                    onEvent = onEvent,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = inset)
                )
                PlayerVolumeRow(Modifier.fillMaxWidth().padding(horizontal = inset))
                PlayerContextActionsRow(
                    isQueueEnabled = queueState.tracks.isNotEmpty(),
                    onQueueClick = { showQueueSheet = true },
                    onLyricsClick = {
                        showLyricsSheet = true
                        val current = lyricsState.value
                        if (current is LyricsState.Idle || current is LyricsState.Error) {
                            onEvent(PlayerUiEvent.RequestLyrics)
                        }
                    },
                    onAudioClick = openDetails
                )
            }
        }
    }

    if (showQueueSheet) {
        PlaybackQueueSheet(
            tracks = queueState.tracks,
            currentIndex = queueState.currentIndex,
            onDismiss = { showQueueSheet = false },
            onMove = { fromIndex, toIndex ->
                onEvent(PlayerUiEvent.MoveQueueItem(fromIndex, toIndex))
            },
            onClear = {
                showQueueSheet = false
                onEvent(PlayerUiEvent.ClearQueue)
            },
            onTrackSelected = { selectedTrack ->
                showQueueSheet = false
                onEvent(PlayerUiEvent.Play(selectedTrack, queueState.tracks))
            }
        )
    }

    if (showLyricsSheet) {
        LyricsSheet(
            lyricsState = lyricsState,
            positionMs = { positionState.value.first },
            trackTitle = track.title,
            artistName = track.artistName,
            albumTitle = track.albumTitle,
            albumId = track.albumId,
            onDismiss = { showLyricsSheet = false },
            onEvent = onEvent,
            localArtUri = track.artUri,
        )
    }

    if (showDestinationDialog) {
        TrackDestinationDialog(
            trackTitle = track.title,
            albumTitle = track.albumTitle.takeIf { it.isNotBlank() },
            artistNames = artistChoices,
            onDismiss = { showDestinationDialog = false },
            onOpenAlbum = track.albumId
                .takeIf { it != 0L }
                ?.let { albumId ->
                    {
                        showDestinationDialog = false
                        onEvent(PlayerUiEvent.NavigateToAlbum(albumId))
                    }
                },
            onOpenArtist = { artistName ->
                showDestinationDialog = false
                onEvent(PlayerUiEvent.NavigateToArtist(artistName))
            }
        )
    }
}

/**
 * Places the five control rows at the vertical positions Apple Music uses below its cover,
 * as fractions ([anchors]) of [panelHeight]: metadata, seek track, transport (centred between seek
 * and volume), volume, and the shortcut row just above the bottom inset.
 *
 * Children are positioned by their visual anchor (the seek bar by its track, the others by
 * their centre). Rows are then nudged apart so they never overlap and never leave the panel;
 * if they cannot fit, the layout grows past [panelHeight] and the parent scrolls.
 */
@Composable
private fun AnchoredControls(
    panelHeight: Dp,
    anchors: FloatArray,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val width = constraints.maxWidth
        val placeables = measurables.map { it.measure(Constraints(minWidth = width, maxWidth = width)) }
        val panel = panelHeight.roundToPx()
        val seekTrackCenter = SeekTrackCenter.roundToPx()
        val tops = IntArray(placeables.size) { index ->
            val anchor = if (index == SEEK_INDEX) seekTrackCenter else placeables[index].height / 2
            (panel * anchors.getOrElse(index) { 1f }).roundToInt() - anchor
        }
        // Keep everything inside the panel bottom-up, then resolve overlaps top-down.
        var limit = panel
        for (index in placeables.indices.reversed()) {
            tops[index] = minOf(tops[index], limit - placeables[index].height)
            limit = tops[index] + TouchPaddingOverlap.roundToPx()
        }
        // Rows may overlap by the invisible padding of their 48 dp touch targets.
        val allowedOverlap = TouchPaddingOverlap.roundToPx()
        var floor = 0
        for (index in placeables.indices) {
            tops[index] = maxOf(tops[index], floor)
            floor = tops[index] + placeables[index].height - allowedOverlap
        }
        layout(width, maxOf(panel, floor + allowedOverlap)) {
            placeables.forEachIndexed { index, placeable -> placeable.place(0, tops[index]) }
        }
    }
}

/** Horizontal inset of the control rows, as a fraction of the panel width. */
private const val ControlsInsetFraction = 0.084f

/**
 * Default vertical anchor of each control row as a fraction of the panel height, used when
 * the caller does not supply screen-derived anchors (side-by-side landscape layout).
 */
private val PanelControlAnchors = floatArrayOf(0.170f, 0.321f, 0.565f, 0.796f, 0.908f)
private const val SEEK_INDEX = 1

/** The seek slider's 6 dp track is centred in its 48 dp minimum touch target. */
private val SeekTrackCenter = 24.dp
private val TouchPaddingOverlap = 8.dp
