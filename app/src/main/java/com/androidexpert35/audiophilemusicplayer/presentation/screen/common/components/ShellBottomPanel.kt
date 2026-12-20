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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpOffset
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileSurfaceContainer
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.shadow.Shadow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileGlassHighlight
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.shell.AppShellUiModel

/**
 * Floating glassmorphism panel that composes the mini-player bar and bottom
 * navigation bar into a single surface anchored at the bottom of the screen.
 *
 * The outer [Box] is measured by [onHeightChanged] outside [AnimatedVisibility]
 * so the measured height remains stable during the fade-out transition and the
 * [com.androidexpert35.audiophilemusicplayer.presentation.screen.common.LocalShellBottomPadding]
 * value never jumps while the panel is animating.
 *
 * @param model Current immutable shell UI state supplying track, route, and playback status.
 * @param visible Whether the panel is shown; drives the outer [AnimatedVisibility].
 * @param onPlayPauseClick Callback for the mini-player play/pause action.
 * @param onSkipPreviousClick Callback for the mini-player skip-previous action.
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
    onSkipPreviousClick: () -> Unit,
    onSkipNextClick: () -> Unit,
    onMiniPlayerClick: () -> Unit,
    onDestinationSelected: (BottomNavDestination) -> Unit,
    onHeightChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentTrack = model.playbackState.currentTrack


    // Measuring Box sits outside AnimatedVisibility so panelHeightPx stays stable
    // while the panel fades out, preventing a layout jump during the exit animation.
    Box(modifier = modifier.widthIn(max = ShellEditorialTokens.MaxWidth).fillMaxWidth().onSizeChanged { onHeightChanged(it.height) }) {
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
                                        radius = ((tokens.ShadowBlur / 2f).value / 0.57735f).dp,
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
                            expandFrom = Alignment.Top
                        ) + fadeIn(tween(MotionTokens.DurationMedium)),
                        exit = shrinkVertically(
                            animationSpec = tween(MotionTokens.DurationShort),
                            shrinkTowards = Alignment.Top
                        ) + fadeOut(tween(MotionTokens.DurationShort))
                    ) {
                        currentTrack?.let { track ->
                            Column {
                            MiniPlayerBar(
                                track = track,
                                playbackStatus = model.playbackState.status,
                                onPlayPauseClick = onPlayPauseClick,
                                onSkipPreviousClick = onSkipPreviousClick,
                                onSkipNextClick = onSkipNextClick,
                                onMiniPlayerClick = onMiniPlayerClick
                            )
                            Box(Modifier.height(tokens.RowGap))
                            }
                        }
                    }

                    AppBottomNavBar(
                        currentRoute = model.currentRoute,
                        isPlayerOpen = model.isPlayerOpen,
                        onDestinationSelected = onDestinationSelected,
                        modifier = Modifier
                    )
                    }
                }
            }
        }
    }
}

