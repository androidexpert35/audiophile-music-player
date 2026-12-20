package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileSurfaceContainer
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.shell.AppShellUiModel
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.shadow.Shadow

/**
 * Floating glassmorphism panel that composes the mini-player bar and bottom
 * navigation bar into a single surface anchored at the bottom of the screen.
 *
 * The outer [Box] is measured by [onHeightChanged] outside [AnimatedVisibility]
 * so the measured height remains stable during the fade-out transition and the
 * [com.androidexpert35.audiophilemusicplayer.presentation.screen.common.LocalShellBottomPadding]
 * value never jumps while the panel is animating.
 *
 * @param backdrop Captured screen and fade, rendered as siblings of the panel.
 * @param model Current immutable shell UI state supplying track, route, and playback status.
 * @param visible Whether the panel is shown; drives the outer [AnimatedVisibility].
 * @param onPlayPauseClick Callback for the mini-player play/pause action.
 * @param onSkipNextClick Callback for the mini-player skip-next action.
 * @param onMiniPlayerClick Callback that opens the full player overlay.
 * @param onDestinationSelected Callback emitted when a bottom-nav item is tapped.
 * @param onHeightChanged Reports the panel's measured pixel height so the parent
 *   can keep [com.androidexpert35.audiophilemusicplayer.presentation.screen.common.LocalShellBottomPadding]
 *   up to date.
 * @param modifier Optional [Modifier] applied to the outermost measuring container.
 */
@Composable
internal fun ShellBottomPanel(
    backdrop: Backdrop,
    model: AppShellUiModel,
    visible: Boolean,
    onPlayPauseClick: () -> Unit,
    onSkipNextClick: () -> Unit,
    onMiniPlayerClick: () -> Unit,
    onDestinationSelected: (BottomNavDestination) -> Unit,
    onHeightChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentTrack = model.playbackState.currentTrack
    // Keep the last track visible during the exit animation, so the mini-player
    // shrinks with its content instead of snapping to an empty row.
    var lastTrack by remember { mutableStateOf(currentTrack) }
    SideEffect { if (currentTrack != null) lastTrack = currentTrack }

    // Measuring Box sits outside AnimatedVisibility so panelHeightPx stays stable
    // while the panel fades out, preventing a layout jump during the exit animation.
    Box(
        modifier = modifier.widthIn(max = ShellEditorialTokens.MaxWidth).fillMaxWidth()
            .onSizeChanged { onHeightChanged(it.height) },
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(MotionTokens.DurationShort)),
            exit = fadeOut(tween(MotionTokens.DurationShort))
        ) {
            AppViewport(useSystemFontScale = false) {
                val tokens = ShellEditorialTokens
                val panelShape = RoundedCornerShape(tokens.Corner)
                val density = LocalDensity.current
                val bottomInset = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
                // CSS shadow blur is twice its Gaussian sigma. Android's mask filter
                // accepts a radius, using the same radius-to-sigma conversion as blur().
                val shadowRadius = with(density) {
                    ((tokens.ShadowBlur.toPx() / 2f - 0.5f) / 0.57735f).coerceAtLeast(0f).toDp()
                }
                CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                    Column(
                        Modifier.fillMaxWidth()
                            .padding(horizontal = tokens.SideMargin)
                            .padding(bottom = maxOf(tokens.BottomMargin, bottomInset + tokens.InsetGap))
                            .drawBackdrop(
                                backdrop = backdrop,
                                shape = { panelShape },
                                effects = { blur((tokens.BlurSigma.toPx() - 0.5f).coerceAtLeast(0f) / 0.57735f) },
                                highlight = null,
                                shadow = {
                                    Shadow(
                                        radius = shadowRadius,
                                        offset = DpOffset(0.dp, tokens.ShadowOffset),
                                        color = Color.Black.copy(alpha = tokens.ShadowAlpha),
                                    )
                                },
                                onDrawSurface = { drawRect(AudiophileSurfaceContainer.copy(alpha = tokens.FillAlpha)) },
                            )
                            .border(tokens.BorderWidth, Color.White.copy(alpha = tokens.BorderAlpha), panelShape)
                            .pointerInput(Unit) {
                                // Empty panel pixels are part of the chrome, not the underlying list.
                                awaitEachGesture { awaitFirstDown(requireUnconsumed = false) }
                            }
                            .padding(tokens.ContentInset)
                    ) {
                        AnimatedVisibility(
                            visible = currentTrack != null,
                            enter = expandVertically(
                                animationSpec = tween(MotionTokens.DurationMedium),
                                expandFrom = Alignment.Top,
                            ) + fadeIn(tween(MotionTokens.DurationMedium)),
                            exit = shrinkVertically(
                                animationSpec = tween(MotionTokens.DurationShort),
                                shrinkTowards = Alignment.Top,
                            ) + fadeOut(tween(MotionTokens.DurationShort)),
                        ) {
                            (currentTrack ?: lastTrack)?.let { track ->
                                Column {
                                    MiniPlayerBar(
                                        track = track,
                                        playbackRequested = model.playbackState.playbackRequested,
                                        onPlayPauseClick = onPlayPauseClick,
                                        onSkipNextClick = onSkipNextClick,
                                        onMiniPlayerClick = onMiniPlayerClick,
                                    )
                                    Box(Modifier.height(tokens.RowGap))
                                }
                            }
                        }

                        AppBottomNavBar(
                            currentRoute = model.currentRoute,
                            isPlayerOpen = model.isPlayerOpen,
                            onDestinationSelected = onDestinationSelected,
                        )
                    }
                }
            }
        }
    }
}
