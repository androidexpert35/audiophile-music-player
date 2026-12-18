package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.PlaybackStatus
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.RepeatMode
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.ShuffleMode
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.PlayerUiEvent

/** Gives listeners direct access to playback, shuffle, and repeat actions.
 *
 * @param playbackStatus Current state used to choose play or pause.
 * @param shuffleMode Current shuffle state.
 * @param repeatMode Current repeat state.
 * @param onEvent Emits the matching playback intent.
 * @param modifier Modifier applied to the control row.
 */
@Composable
internal fun PlaybackControls(
    playbackStatus: PlaybackStatus,
    shuffleMode: ShuffleMode,
    repeatMode: RepeatMode,
    onEvent: (PlayerUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val isPlaying = playbackStatus == PlaybackStatus.PLAYING
    val shuffleOn = shuffleMode == ShuffleMode.ON
    val repeatOn = repeatMode != RepeatMode.OFF
    val inactive = Color.White.copy(alpha = 0.58f)
    val active = Color(0xFFFFF3D5)

    Row(
        modifier = modifier.fillMaxWidth().height(64.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TransportIconButton(
            icon = Icons.Rounded.Shuffle,
            description = stringResource(R.string.cd_shuffle),
            tint = if (shuffleOn) active else inactive,
            iconSize = 26.dp
        ) {
            onEvent(PlayerUiEvent.SetShuffleMode(if (shuffleOn) ShuffleMode.OFF else ShuffleMode.ON))
        }
        TransportIconButton(
            icon = Icons.Rounded.SkipPrevious,
            description = stringResource(R.string.cd_skip_previous),
            tint = Color.White,
            iconSize = 42.dp
        ) {
            onEvent(PlayerUiEvent.SkipPrevious)
        }
        IconButton(
            onClick = {
                when (playbackStatus) {
                    PlaybackStatus.PLAYING -> onEvent(PlayerUiEvent.Pause)
                    else -> onEvent(PlayerUiEvent.Resume)
                }
            },
            modifier = Modifier.size(60.dp)
        ) {
            AnimatedContent(
                targetState = isPlaying,
                transitionSpec = {
                    (fadeIn(tween(MotionTokens.DurationShort)) +
                        scaleIn(tween(MotionTokens.DurationShort), initialScale = 0.75f))
                        .togetherWith(fadeOut(tween(MotionTokens.DurationShort)) +
                            scaleOut(tween(MotionTokens.DurationShort), targetScale = 0.75f))
                },
                label = "play_pause_icon"
            ) { playing ->
                PlayPauseGlyph(
                    isPlaying = playing,
                    description = stringResource(if (playing) R.string.cd_pause else R.string.cd_play),
                    modifier = Modifier.size(46.dp)
                )
            }
        }
        TransportIconButton(
            icon = Icons.Rounded.SkipNext,
            description = stringResource(R.string.cd_skip_next),
            tint = Color.White,
            iconSize = 42.dp
        ) {
            onEvent(PlayerUiEvent.SkipNext)
        }
        TransportIconButton(
            icon = if (repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
            description = stringResource(R.string.cd_repeat),
            tint = if (repeatOn) active else inactive,
            iconSize = 26.dp
        ) {
            val next = when (repeatMode) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
            onEvent(PlayerUiEvent.SetRepeatMode(next))
        }
    }
}

@Composable
private fun TransportIconButton(
    icon: ImageVector,
    description: String,
    tint: Color,
    iconSize: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit
) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
private fun PlayPauseGlyph(isPlaying: Boolean, description: String, modifier: Modifier) {
    Canvas(modifier.semantics { contentDescription = description }) {
        val w = size.width
        val h = size.height
        if (isPlaying) {
            val barWidth = w * 0.24f
            drawRoundRect(
                color = Color.White,
                topLeft = androidx.compose.ui.geometry.Offset(w * 0.18f, h * 0.08f),
                size = androidx.compose.ui.geometry.Size(barWidth, h * 0.84f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth * 0.3f)
            )
            drawRoundRect(
                color = Color.White,
                topLeft = androidx.compose.ui.geometry.Offset(w * 0.58f, h * 0.08f),
                size = androidx.compose.ui.geometry.Size(barWidth, h * 0.84f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth * 0.3f)
            )
        } else {
            val triangle = Path().apply {
                moveTo(w * 0.23f, h * 0.08f)
                lineTo(w * 0.90f, h * 0.50f)
                lineTo(w * 0.23f, h * 0.92f)
                close()
            }
            drawPath(triangle, Color.White)
        }
    }
}
