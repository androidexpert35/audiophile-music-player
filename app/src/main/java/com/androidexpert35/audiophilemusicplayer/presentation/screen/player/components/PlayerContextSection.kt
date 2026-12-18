package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.domain.model.track.extractNavigableArtistNames
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.estimateBitrateKbps
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.LyricsState
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.PlayerUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.PlayerUiModel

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
            val inset = (maxWidth * 0.075f).coerceIn(16.dp, 44.dp)
            // Allow large accessibility fonts or a short multi-window viewport to scroll.
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = inset, vertical = 10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                TrackInfoRow(
                    title = track.title,
                    supportingText = track.artistName.ifBlank { track.albumTitle },
                    isFavorite = track.id in model.likedSongIds,
                    onLikeClick = { onEvent(PlayerUiEvent.ToggleLikeSong(track.id)) },
                    onDestinationClick = { showDestinationDialog = true },
                    isDestinationEnabled = canOpenDestinations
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
                    }
                )
                PlaybackControls(
                    playbackStatus = model.playbackState.status,
                    shuffleMode = queueState.shuffleMode,
                    repeatMode = queueState.repeatMode,
                    onEvent = onEvent,
                    modifier = Modifier.fillMaxWidth()
                )
                PlayerVolumeRow(Modifier.fillMaxWidth())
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
