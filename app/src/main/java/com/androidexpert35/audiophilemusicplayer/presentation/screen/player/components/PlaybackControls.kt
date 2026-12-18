package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.PlaybackStatus
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.RepeatMode
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.ShuffleMode
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.liquidglass.LiquidGlassButton
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.liquidglass.LiquidGlassTokens
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.PlayerUiEvent
import com.kyant.backdrop.Backdrop
import com.kyant.shapes.Capsule

/**
 * Transport controls row: Shuffle, Previous, Play/Pause, Next, Repeat.
 *
 * Five evenly-spaced circular **Liquid Glass** buttons: each refracts the player card
 * behind it at its rim, swells and glows under the finger. The central play/pause is the
 * large accent-filled hero; skip buttons are generously sized for comfortable touch
 * targets while shuffle/repeat remain compact secondary actions and take the accent
 * container tint when active.
 *
 * @param playbackStatus Current [PlaybackStatus] — drives the play/pause icon.
 * @param shuffleMode Current [ShuffleMode] — highlights the shuffle icon when active.
 * @param repeatMode Current [RepeatMode] — cycles through OFF → ALL → ONE icons.
 * @param backdrop The frosted player card the buttons sample; must not contain this row.
 * @param onEvent Callback to emit [PlayerUiEvent]s for each control action.
 * @param modifier Optional [Modifier] for the root row.
 */
@Composable
internal fun PlaybackControls(
    playbackStatus: PlaybackStatus,
    shuffleMode: ShuffleMode,
    repeatMode: RepeatMode,
    backdrop: Backdrop,
    onEvent: (PlayerUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val isPlaying = playbackStatus == PlaybackStatus.PLAYING
    val colors = MaterialTheme.colorScheme
    val idleTint = colors.surfaceContainerHigh.copy(alpha = LiquidGlassTokens.ButtonTintAlpha)
    val activeTint = colors.primaryContainer.copy(alpha = LiquidGlassTokens.ActiveButtonTintAlpha)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // --- Shuffle ---
        val shuffleOn = shuffleMode == ShuffleMode.ON
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            GlassIconButton(
                icon = Icons.Filled.Shuffle,
                contentDescription = stringResource(R.string.cd_shuffle),
                backdrop = backdrop,
                size = 44.dp,
                iconSize = 20.dp,
                surfaceColor = if (shuffleOn) activeTint else idleTint,
                iconTint = if (shuffleOn) colors.primary else colors.onSurfaceVariant,
                onClick = {
                    val next = if (shuffleOn) ShuffleMode.OFF else ShuffleMode.ON
                    onEvent(PlayerUiEvent.SetShuffleMode(next))
                }
            )
        }

        // --- Skip Previous ---
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            GlassIconButton(
                icon = Icons.Filled.SkipPrevious,
                contentDescription = stringResource(R.string.cd_skip_previous),
                backdrop = backdrop,
                size = 52.dp,
                iconSize = 28.dp,
                surfaceColor = idleTint,
                iconTint = colors.onSurface,
                onClick = { onEvent(PlayerUiEvent.SkipPrevious) }
            )
        }

        // --- Play / Pause (hero button) ---
        Box(modifier = Modifier.weight(1.4f), contentAlignment = Alignment.Center) {
            LiquidGlassButton(
                onClick = {
                    when (playbackStatus) {
                        PlaybackStatus.PLAYING -> onEvent(PlayerUiEvent.Pause)
                        // During BUFFERING the engine is loading. If the user taps play
                        // anyway (e.g. the track has been silent for longer than expected),
                        // issuing a Resume gives PlaybackController a chance to run
                        // maybeRecoverResumeStall and nudge a stalled pipeline back to life.
                        else -> onEvent(PlayerUiEvent.Resume)
                    }
                },
                backdrop = backdrop,
                shape = Capsule(),
                surfaceColor = colors.primary.copy(alpha = LiquidGlassTokens.AccentButtonTintAlpha),
                modifier = Modifier.size(72.dp)
            ) {
                AnimatedContent(
                    targetState = isPlaying,
                    transitionSpec = {
                        (fadeIn(tween(MotionTokens.DurationShort)) +
                            scaleIn(tween(MotionTokens.DurationShort), initialScale = 0.75f))
                            .togetherWith(
                                fadeOut(tween(150)) +
                                    scaleOut(tween(150), targetScale = 0.75f)
                            )
                    },
                    label = "play_pause_icon"
                ) { playing ->
                    Icon(
                        imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(
                            if (playing) R.string.cd_pause else R.string.cd_play
                        ),
                        tint = colors.onPrimary,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
        }

        // --- Skip Next ---
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            GlassIconButton(
                icon = Icons.Filled.SkipNext,
                contentDescription = stringResource(R.string.cd_skip_next),
                backdrop = backdrop,
                size = 52.dp,
                iconSize = 28.dp,
                surfaceColor = idleTint,
                iconTint = colors.onSurface,
                onClick = { onEvent(PlayerUiEvent.SkipNext) }
            )
        }

        // --- Repeat ---
        val repeatOn = repeatMode != RepeatMode.OFF
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            GlassIconButton(
                icon = if (repeatMode == RepeatMode.ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                contentDescription = stringResource(R.string.cd_repeat),
                backdrop = backdrop,
                size = 44.dp,
                iconSize = 20.dp,
                surfaceColor = if (repeatOn) activeTint else idleTint,
                iconTint = if (repeatOn) colors.primary else colors.onSurfaceVariant,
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
}

/** Circular glass button holding a single icon (shuffle, skip and repeat). */
@Composable
private fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    backdrop: Backdrop,
    size: Dp,
    iconSize: Dp,
    surfaceColor: Color,
    iconTint: Color,
    onClick: () -> Unit
) {
    LiquidGlassButton(
        onClick = onClick,
        backdrop = backdrop,
        shape = Capsule(),
        surfaceColor = surfaceColor,
        modifier = Modifier.size(size)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(iconSize)
        )
    }
}
