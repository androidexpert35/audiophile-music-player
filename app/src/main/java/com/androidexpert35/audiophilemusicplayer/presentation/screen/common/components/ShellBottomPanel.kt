package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.liquidglass.LiquidGlassTokens
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.shell.AppShellUiModel
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.RoundedRectangle

/** Continuous-corner (squircle) outline of the floating glass panel. */
private val PanelShape = RoundedRectangle(32.dp)

/**
 * Floating **Liquid Glass** panel that composes the mini-player bar and bottom
 * navigation bar into a single surface anchored at the bottom of the screen.
 *
 * The panel samples the screen content behind it ([backdrop]) and renders it as glass:
 * saturation boost (vibrancy), frosted blur, and an edge **lens** that bends the
 * content near the rim — so lists visibly refract as they scroll underneath. A specular
 * rim highlight and a soft drop shadow lift it off the page; a light surface tint keeps
 * the controls legible over busy artwork.
 *
 * The outer [Box] is measured by [onHeightChanged] outside [AnimatedVisibility]
 * so the measured height remains stable during the fade-out transition and the
 * [com.androidexpert35.audiophilemusicplayer.presentation.screen.common.LocalShellBottomPadding]
 * value never jumps while the panel is animating.
 *
 * @param model Current immutable shell UI state supplying track, route, and playback status.
 * @param backdrop Screen content captured behind the shell, sampled by the glass.
 * @param visible Whether the panel is shown; drives the outer [AnimatedVisibility].
 * @param onPlayPauseClick Callback for the mini-player play/pause action.
 * @param onSkipPreviousClick Callback for the mini-player skip-previous action.
 * @param onSkipNextClick Callback for the mini-player skip-next action.
 * @param onMiniPlayerClick Callback that opens the full player overlay.
 * @param onDestinationSelected Callback emitted when a bottom-nav destination is chosen.
 * @param onHeightChanged Reports the panel's measured pixel height so the parent
 *   can keep [com.androidexpert35.audiophilemusicplayer.presentation.screen.common.LocalShellBottomPadding]
 *   up to date.
 * @param modifier Optional [Modifier] applied to the outermost measuring container.
 */
@Composable
internal fun ShellBottomPanel(
    model: AppShellUiModel,
    backdrop: Backdrop,
    visible: Boolean,
    onPlayPauseClick: () -> Unit,
    onSkipPreviousClick: () -> Unit,
    onSkipNextClick: () -> Unit,
    onMiniPlayerClick: () -> Unit,
    onDestinationSelected: (BottomNavDestination) -> Unit,
    onHeightChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val glassTint = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = LiquidGlassTokens.TintAlpha)

    // Measuring Box sits outside AnimatedVisibility so panelHeightPx stays stable
    // while the panel fades out, preventing a layout jump during the exit animation.
    Box(modifier = modifier.onSizeChanged { onHeightChanged(it.height) }) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(MotionTokens.DurationShort)),
            exit = fadeOut(tween(MotionTokens.DurationShort))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                // Glass on a background sibling: drawBackdrop clips its own content to the
                // shape, so keeping the controls outside it lets the pressed tab droplet
                // swell past the panel edge, as on iOS. The pointer sink stops touches on
                // the glass's non-interactive areas from reaching the list underneath.
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .pointerInput(Unit) {
                            awaitPointerEventScope { while (true) awaitPointerEvent() }
                        }
                        .drawBackdrop(
                            backdrop = backdrop,
                            shape = { PanelShape },
                            effects = {
                                vibrancy()
                                blur(LiquidGlassTokens.PanelBlur.toPx())
                                lens(
                                    refractionHeight = LiquidGlassTokens.PanelLensHeight.toPx(),
                                    refractionAmount = LiquidGlassTokens.PanelLensAmount.toPx(),
                                    depthEffect = true
                                )
                            },
                            highlight = { Highlight.Default },
                            shadow = {
                                Shadow(radius = 24.dp, color = Color.Black.copy(alpha = 0.35f))
                            },
                            onDrawSurface = { drawRect(glassTint) }
                        )
                )

                PanelContent(
                    model = model,
                    backdrop = backdrop,
                    onPlayPauseClick = onPlayPauseClick,
                    onSkipPreviousClick = onSkipPreviousClick,
                    onSkipNextClick = onSkipNextClick,
                    onMiniPlayerClick = onMiniPlayerClick,
                    onDestinationSelected = onDestinationSelected
                )
            }
        }
    }
}

/** Mini-player (when a track is loaded) stacked above the Liquid Glass tab bar. */
@Composable
private fun PanelContent(
    model: AppShellUiModel,
    backdrop: Backdrop,
    onPlayPauseClick: () -> Unit,
    onSkipPreviousClick: () -> Unit,
    onSkipNextClick: () -> Unit,
    onMiniPlayerClick: () -> Unit,
    onDestinationSelected: (BottomNavDestination) -> Unit
) {
    val currentTrack = model.playbackState.currentTrack
    Column {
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
                MiniPlayerBar(
                    track = track,
                    playbackStatus = model.playbackState.status,
                    onPlayPauseClick = onPlayPauseClick,
                    onSkipPreviousClick = onSkipPreviousClick,
                    onSkipNextClick = onSkipNextClick,
                    onMiniPlayerClick = onMiniPlayerClick
                )
            }
        }

        AppBottomNavBar(
            backdrop = backdrop,
            currentRoute = model.currentRoute,
            onDestinationSelected = onDestinationSelected,
            // Tight under the mini-player; same top/bottom margin when the bar is alone.
            modifier = Modifier.padding(
                start = 6.dp,
                end = 6.dp,
                top = if (currentTrack != null) 0.dp else 4.dp,
                bottom = 4.dp
            )
        )
    }
}
