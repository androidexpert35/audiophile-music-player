/*
 * Adapted from Kyant0/AndroidLiquidGlass (catalog/components/LiquidSlider.kt).
 * Copyright Kyant. Licensed under the Apache License, Version 2.0:
 * http://www.apache.org/licenses/LICENSE-2.0
 */
package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.liquidglass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Lets the user scrub a 0‥1 value with an iOS 26-style **Liquid Glass** thumb.
 *
 * At rest the thumb is a solid [thumbColor] capsule. While it is held it swells
 * ([LiquidGlassTokens.SeekThumbPressedScale]) and turns into a clear lens that refracts
 * the track under it — with a chromatic fringe — and the glass behind it ([backdrop]).
 *
 * Behaves like the Material slider it replaces: a tap anywhere on the track seeks there,
 * a horizontal drag scrubs ([onValueChange] reports every move) and [onValueChangeFinished]
 * fires on release. Scrubbing starts only past the horizontal touch slop, so a vertical
 * swipe that starts on the track still reaches the parent (the player sheet's
 * swipe-to-dismiss); a gesture taken over that way, or a cancelled pointer input, reports
 * [onValueChangeCancelled] and commits nothing. Accessibility exposes the value as a
 * progress range with a `setProgress` action; the slider is focusable and the left/right
 * arrow keys step it. Mirrored in RTL.
 *
 * @param value Current value in `0f..1f`.
 * @param onValueChange Called with the new value while the user scrubs.
 * @param onValueChangeFinished Called when the user lifts the finger (commit point).
 * @param onValueChangeCancelled Called when the gesture is interrupted (no commit).
 * @param backdrop Glass the thumb refracts besides the track; must not contain the slider.
 * @param activeColor Fill of the track before the thumb.
 * @param inactiveColor Fill of the track after the thumb.
 * @param thumbColor Solid fill of the thumb at rest.
 * @param modifier Width and placement; the slider has a fixed touch height.
 * @param enabled When false the slider ignores input.
 * @param extraBottomTouch Extra touch-sensitive space below the visual slider (e.g. layout
 *   spacing the caller would otherwise add), so it still counts toward the touch target.
 */
@Composable
internal fun LiquidGlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    onValueChangeCancelled: () -> Unit,
    backdrop: Backdrop,
    activeColor: Color,
    inactiveColor: Color,
    thumbColor: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    extraBottomTouch: Dp = 0.dp
) {
    val currentValue by rememberUpdatedState(value.coerceIn(0f, 1f))
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)
    val currentOnValueChangeCancelled by rememberUpdatedState(onValueChangeCancelled)

    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val animationScope = rememberCoroutineScope()
    val pressProgress = remember { Animatable(0f, 0.001f) }
    val trackBackdrop = rememberLayerBackdrop()
    val thumbBackdrop = rememberCombinedBackdrop(backdrop, trackBackdrop)
    // Written in layout, read only in draw/layer lambdas: resizing never recomposes.
    val widthPx = remember { mutableIntStateOf(0) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(LiquidGlassTokens.SeekTouchHeight + extraBottomTouch)
            .onSizeChanged { widthPx.intValue = it.width }
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(currentValue, 0f..1f)
                if (enabled) {
                    setProgress { target ->
                        currentOnValueChange(target.coerceIn(0f, 1f))
                        currentOnValueChangeFinished()
                        true
                    }
                } else {
                    disabled()
                }
            }
            .onKeyEvent { event ->
                if (!enabled || event.type != KeyEventType.KeyDown) return@onKeyEvent false
                val direction = when (event.key) {
                    Key.DirectionRight -> 1f
                    Key.DirectionLeft -> -1f
                    else -> return@onKeyEvent false
                }
                val step = LiquidGlassTokens.SeekKeyStep * direction * (if (isLtr) 1f else -1f)
                currentOnValueChange((currentValue + step).coerceIn(0f, 1f))
                currentOnValueChangeFinished()
                true
            }
            .focusable(enabled)
            .pointerInput(enabled, isLtr) {
                if (!enabled) return@pointerInput
                val thumbWidthPx = LiquidGlassTokens.SeekThumbWidth.toPx()
                fun fractionAt(x: Float): Float {
                    val usable = (size.width - thumbWidthPx).coerceAtLeast(1f)
                    val fraction = ((x - thumbWidthPx / 2f) / usable).coerceIn(0f, 1f)
                    return if (isLtr) fraction else 1f - fraction
                }
                awaitEachGesture {
                    // The down is left unconsumed: until the horizontal slop is crossed the
                    // gesture may still belong to the sheet's vertical drag.
                    val down = awaitFirstDown(requireUnconsumed = false)
                    animationScope.launch { pressProgress.animateTo(1f, PressSpring) }
                    var committed = false
                    try {
                        val slopChange = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                            change.consume()
                        }
                        if (slopChange == null) {
                            // Lifted before any horizontal drag → tap-to-seek; consumed by
                            // someone else (vertical sheet drag) → cancelled.
                            val up = currentEvent.changes.firstOrNull { it.id == down.id }
                            if (up != null && up.changedToUpIgnoreConsumed() && !up.isConsumed) {
                                up.consume()
                                currentOnValueChange(fractionAt(down.position.x))
                                committed = true
                            }
                        } else {
                            currentOnValueChange(fractionAt(slopChange.position.x))
                            committed = horizontalDrag(slopChange.id) { change ->
                                change.consume()
                                currentOnValueChange(fractionAt(change.position.x))
                            }
                        }
                    } catch (cancelled: CancellationException) {
                        currentOnValueChangeCancelled()
                        throw cancelled
                    } finally {
                        animationScope.launch { pressProgress.animateTo(0f, PressSpring) }
                    }
                    if (committed) currentOnValueChangeFinished() else currentOnValueChangeCancelled()
                }
            }
            // Visual slider sits above the extra touch band.
            .padding(bottom = extraBottomTouch)
    ) {
        // Track, recorded into [trackBackdrop] so the held thumb bends it.
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height(LiquidGlassTokens.SeekTrackHeight)
                .layerBackdrop(trackBackdrop)
                .drawBehind {
                    val thumbWidthPx = LiquidGlassTokens.SeekThumbWidth.toPx()
                    val visual = if (isLtr) currentValue else 1f - currentValue
                    val thumbCenter = thumbWidthPx / 2f + visual * (size.width - thumbWidthPx)
                    val radius = CornerRadius(size.height / 2f)
                    drawRoundRect(color = inactiveColor, cornerRadius = radius)
                    if (isLtr) {
                        drawRoundRect(
                            color = activeColor,
                            size = Size(thumbCenter, size.height),
                            cornerRadius = radius
                        )
                    } else {
                        drawRoundRect(
                            color = activeColor,
                            topLeft = Offset(thumbCenter, 0f),
                            size = Size(size.width - thumbCenter, size.height),
                            cornerRadius = radius
                        )
                    }
                }
        )

        // Thumb: solid at rest, a refracting droplet while held.
        Box(
            modifier = Modifier
                .align(AbsoluteAlignment.CenterLeft)
                .graphicsLayer {
                    val thumbWidthPx = LiquidGlassTokens.SeekThumbWidth.toPx()
                    val visual = if (isLtr) currentValue else 1f - currentValue
                    translationX = visual * (widthPx.intValue - thumbWidthPx).coerceAtLeast(0f)
                }
                .drawBackdrop(
                    backdrop = thumbBackdrop,
                    shape = { Capsule() },
                    effects = {
                        val progress = pressProgress.value
                        lens(
                            refractionHeight = LiquidGlassTokens.SeekThumbLensHeight.toPx() * progress,
                            refractionAmount = LiquidGlassTokens.SeekThumbLensAmount.toPx() * progress,
                            chromaticAberration = true
                        )
                    },
                    highlight = { Highlight.Default.copy(alpha = pressProgress.value) },
                    shadow = { Shadow(
                            radius = LiquidGlassTokens.SeekThumbShadowRadius,
                            color = Color.Black.copy(alpha = LiquidGlassTokens.ButtonShadowAlpha)
                        ) },
                    innerShadow = {
                        val progress = pressProgress.value
                        InnerShadow(
                            radius = LiquidGlassTokens.SeekThumbInnerShadowRadius * progress,
                            alpha = progress
                        )
                    },
                    layerBlock = {
                        val scale = lerp(1f, LiquidGlassTokens.SeekThumbPressedScale, pressProgress.value)
                        scaleX = scale
                        scaleY = scale
                    },
                    onDrawSurface = {
                        drawRect(thumbColor, alpha = 1f - pressProgress.value)
                    }
                )
                .size(
                    width = LiquidGlassTokens.SeekThumbWidth,
                    height = LiquidGlassTokens.SeekThumbHeight
                )
        )
    }
}

private val PressSpring = spring(1f, 1000f, 0.001f)
