package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.PlaybackStatus
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.RepeatMode
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.ShuffleMode
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.PlayerUiEvent

/**
 * Transport controls row: Shuffle, Previous, Play/Pause, Next, Repeat.
 *
 * No button has a container except the 68 dp `primary` play/pause disc. Shuffle and
 * repeat are 20 dp glyphs that turn `primary` and show a 4 dp dot when active; repeat
 * cycles OFF → ALL → ONE (ONE keeps the RepeatOne glyph). Toggle state is exposed to
 * accessibility services through `stateDescription`.
 *
 * @param playbackStatus Current [PlaybackStatus] — drives the play/pause icon.
 * @param shuffleMode Current [ShuffleMode] — highlights the shuffle icon when active.
 * @param repeatMode Current [RepeatMode] — cycles through OFF → ALL → ONE icons.
 * @param onEvent Callback to emit [PlayerUiEvent]s for each control action.
 * @param modifier Optional [Modifier] for the root row.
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
    val isShuffleOn = shuffleMode == ShuffleMode.ON
    val isRepeatOn = repeatMode != RepeatMode.OFF

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        ToggleButton(
            icon = Icons.Rounded.Shuffle,
            isActive = isShuffleOn,
            contentDescription = stringResource(R.string.cd_shuffle),
            stateDescription = stringResource(
                if (isShuffleOn) R.string.player_state_on else R.string.player_state_off
            ),
            onClick = {
                val next = if (isShuffleOn) ShuffleMode.OFF else ShuffleMode.ON
                onEvent(PlayerUiEvent.SetShuffleMode(next))
            }
        )

        SkipButton(
            icon = Icons.Rounded.SkipPrevious,
            contentDescription = stringResource(R.string.cd_skip_previous),
            onClick = { onEvent(PlayerUiEvent.SkipPrevious) }
        )

        // --- Play / Pause (hero button) ---
        val playPauseDescription = stringResource(if (isPlaying) R.string.cd_pause else R.string.cd_play)
        Box(
            modifier = Modifier
                .size(PlayerLayoutTokens.PlayButton)
                .shadow(
                    elevation = PlayerLayoutTokens.PlayShadow,
                    shape = CircleShape,
                    ambientColor = MaterialTheme.colorScheme.primary,
                    spotColor = MaterialTheme.colorScheme.primary
                )
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .clickable(role = Role.Button) {
                    when (playbackStatus) {
                        PlaybackStatus.PLAYING -> onEvent(PlayerUiEvent.Pause)
                        // During BUFFERING the engine is loading. If the user taps play
                        // anyway (e.g. the track has been silent for longer than expected),
                        // issuing a Resume gives PlaybackController a chance to run
                        // maybeRecoverResumeStall and nudge a stalled pipeline back to life.
                        else -> onEvent(PlayerUiEvent.Resume)
                    }
                }
                .semantics { contentDescription = playPauseDescription },
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = isPlaying,
                transitionSpec = {
                    (fadeIn(tween(MotionTokens.DurationShort)) +
                        scaleIn(tween(MotionTokens.DurationShort), initialScale = 0.75f))
                        .togetherWith(
                            fadeOut(tween(MotionTokens.DurationShort)) +
                                scaleOut(tween(MotionTokens.DurationShort), targetScale = 0.75f)
                        )
                },
                label = "play_pause_icon"
            ) { playing ->
                Icon(
                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(PlayerLayoutTokens.PlayIcon)
                )
            }
        }

        SkipButton(
            icon = Icons.Rounded.SkipNext,
            contentDescription = stringResource(R.string.cd_skip_next),
            onClick = { onEvent(PlayerUiEvent.SkipNext) }
        )

        ToggleButton(
            icon = if (repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
            isActive = isRepeatOn,
            contentDescription = stringResource(R.string.cd_repeat),
            stateDescription = stringResource(
                when (repeatMode) {
                    RepeatMode.OFF -> R.string.player_state_off
                    RepeatMode.ALL -> R.string.player_repeat_state_all
                    RepeatMode.ONE -> R.string.player_repeat_state_one
                }
            ),
            onClick = {
                val next = when (repeatMode) {
                    RepeatMode.OFF -> RepeatMode.ALL
                    RepeatMode.ALL -> RepeatMode.ONE
                    RepeatMode.ONE -> RepeatMode.OFF
                }
                onEvent(PlayerUiEvent.SetRepeatMode(next))
            }
        )
    }
}

/** Shuffle / repeat toggle: tinted glyph plus a 4 dp `primary` dot while active. */
@Composable
private fun ToggleButton(
    icon: ImageVector,
    isActive: Boolean,
    contentDescription: String,
    stateDescription: String,
    onClick: () -> Unit
) {
    PlayerIconButton(
        onClick = onClick,
        contentDescription = contentDescription,
        stateDescription = stateDescription
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isActive) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(PlayerLayoutTokens.ToggleIcon)
        )
        if (isActive) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = PlayerLayoutTokens.ToggleDotBottom)
                    .size(PlayerLayoutTokens.ToggleDot)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
            )
        }
    }
}

/** 56 dp container-less skip button with a 30 dp `onSurface` glyph. */
@Composable
private fun SkipButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(PlayerLayoutTokens.SkipButton)
            .clickable(
                role = Role.Button,
                interactionSource = null,
                indication = ripple(bounded = false, radius = PlayerLayoutTokens.SkipButton / 2),
                onClick = onClick
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(PlayerLayoutTokens.SkipIcon)
        )
    }
}

@Preview(name = "Transport — playing, repeat all", showBackground = true, backgroundColor = 0xFF090B10, widthDp = 390)
@Composable
private fun PlaybackControlsPreview() {
    AudiophileMusicPlayerTheme {
        PlaybackControls(
            playbackStatus = PlaybackStatus.PLAYING,
            shuffleMode = ShuffleMode.OFF,
            repeatMode = RepeatMode.ALL,
            onEvent = {},
            modifier = Modifier.padding(horizontal = PlayerLayoutTokens.TransportPadding)
        )
    }
}
