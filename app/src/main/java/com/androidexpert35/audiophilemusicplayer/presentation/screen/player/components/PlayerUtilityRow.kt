package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.QueueState
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.LyricsState
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.PlayerUiEvent
import com.androidexpert35.audiophilemusicplayer.R

/**
 * Bottom row of the now-playing screen: Lyrics · output pill · Queue.
 *
 * Owns the queue and lyrics sheet visibility locally, so opening either sheet
 * recomposes only this row, never `PlayerContent`.
 *
 * When the lyrics sheet opens, [PlayerUiEvent.RequestLyrics] is emitted only if lyrics
 * are [LyricsState.Idle] or [LyricsState.Error]; already loaded lyrics render at once.
 * The queue button is drawn at 45 % and disabled while the queue is empty.
 *
 * @param track Currently playing track, shown in the lyrics sheet.
 * @param queueState Current queue snapshot for the queue sheet.
 * @param lyricsState Lyrics [State], read only in click handlers and in [LyricsSheet].
 * @param positionMs Lambda returning the playback position, forwarded to [LyricsSheet].
 * @param telemetryState Telemetry [State] forwarded to [PlayerOutputPill] unread.
 * @param onOutputClick Callback opening the audio telemetry sheet.
 * @param onEvent Callback emitting player intents to the ViewModel.
 * @param modifier Optional [Modifier] for the row.
 */
@Composable
internal fun PlayerUtilityRow(
    track: Track,
    queueState: QueueState,
    lyricsState: State<LyricsState>,
    positionMs: () -> Long,
    telemetryState: State<AudioTelemetry>,
    onOutputClick: () -> Unit,
    onEvent: (PlayerUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Local sheet states — changes here recompose only this narrow composable.
    var showQueueSheet by remember { mutableStateOf(false) }
    var showLyricsSheet by remember { mutableStateOf(false) }
    val isQueueEnabled = queueState.tracks.isNotEmpty()

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        PlayerIconButton(
            onClick = {
                showLyricsSheet = true
                // Only dispatch the fetch event when lyrics haven't been loaded yet —
                // if already Success the sheet will render cached data immediately.
                val current = lyricsState.value
                if (current is LyricsState.Idle || current is LyricsState.Error) {
                    onEvent(PlayerUiEvent.RequestLyrics)
                }
            },
            contentDescription = stringResource(R.string.cd_open_lyrics),
        ) {
            Icon(
                imageVector = Icons.Outlined.Lyrics,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(PlayerLayoutTokens.UtilityIcon),
            )
        }

        PlayerOutputPill(
            telemetryState = telemetryState,
            onClick = onOutputClick,
            modifier = Modifier
                .weight(1f, fill = false)
                .padding(horizontal = PlayerLayoutTokens.TouchSlack),
        )

        PlayerIconButton(
            onClick = { showQueueSheet = true },
            contentDescription = stringResource(R.string.cd_open_playback_queue),
            enabled = isQueueEnabled,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(PlayerLayoutTokens.UtilityIcon),
            )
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
            positionMs = positionMs,
            trackTitle = track.title,
            artistName = track.artistName,
            albumTitle = track.albumTitle,
            albumId = track.albumId,
            onDismiss = { showLyricsSheet = false },
            onEvent = onEvent,
            localArtUri = track.artUri,
        )
    }
}
