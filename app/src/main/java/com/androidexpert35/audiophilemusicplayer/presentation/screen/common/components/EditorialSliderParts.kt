package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Parts that turn the Material 3 `Slider` into the Editorial slim slider: a rounded track, a
 * round thumb with a halo and a layout box that cancels the half-thumb inset. They are shared
 * by the player seek bar and the volume pill, each passing its own sizes.
 */

/**
 * Width of the played part of a track.
 *
 * Pure so tests can check the geometry that [EditorialSliderTrack] draws.
 *
 * @param trackWidth Full track width, in any unit.
 * @param fraction Slider position; values outside `[0, 1]` are clamped.
 * @return `trackWidth * fraction`, in the same unit.
 */
internal fun editorialSliderActiveWidth(trackWidth: Float, fraction: Float): Float =
    trackWidth * fraction.coerceIn(0f, 1f)

/**
 * Near-zero-width thumb. M3 still gives it its 4 dp minimum handle width, which insets the
 * track by 2 dp per side; [editorialSliderBounds] cancels that inset. The dot and its halo are
 * drawn around the narrow box, centred on the exact position, and are not clipped.
 *
 * @param color Thumb colour.
 * @param haloColor Halo colour.
 * @param haloWidth Current halo width around the thumb.
 * @param thumbSize Thumb diameter.
 * @param maxHaloWidth Widest halo, which sizes the box.
 * @param modifier Modifier for the thumb box (for example a test tag).
 */
@Composable
internal fun EditorialSliderThumb(
    color: Color,
    haloColor: Color,
    haloWidth: Dp,
    thumbSize: Dp,
    maxHaloWidth: Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .width(0.dp)
            .height(thumbSize + maxHaloWidth * 2)
            .drawBehind {
                val thumbRadius = thumbSize.toPx() / 2f
                drawCircle(color = haloColor, radius = thumbRadius + haloWidth.toPx(), center = center)
                drawCircle(color = color, radius = thumbRadius, center = center)
            }
    )
}

/**
 * Rounded track: the full inactive bar, then the played part in [activeColor].
 *
 * @param sliderState State that supplies the position.
 * @param activeColor Colour of the played part.
 * @param inactiveColor Colour of the full bar.
 * @param trackHeight Track thickness; the corner radius is half of it.
 * @param modifier Modifier for the track canvas (for example a test tag).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditorialSliderTrack(
    sliderState: SliderState,
    activeColor: Color,
    inactiveColor: Color,
    trackHeight: Dp,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(trackHeight)
    ) {
        val fraction = sliderState.coercedValueAsFraction.coerceIn(0f, 1f)
        val corner = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(color = inactiveColor, cornerRadius = corner)
        if (fraction > 0f) {
            drawRoundRect(
                color = activeColor,
                topLeft = Offset.Zero,
                size = Size(editorialSliderActiveWidth(size.width, fraction), size.height),
                cornerRadius = corner
            )
        }
    }
}

/**
 * Fits the M3 slider to the design box.
 *
 * Vertically, the slider keeps its own 48 dp touch height but reports only [height] to
 * the parent, centred on it, so the surrounding spacing follows the visual height while
 * the touch area overlaps the gaps above and below. Horizontally, it is widened by
 * [thumbInset] on each side, which cancels M3's half-thumb track inset so the track runs
 * edge to edge as in the design.
 *
 * @param height Layout height reported to the parent.
 * @param thumbInset Half of M3's minimum thumb width.
 */
internal fun Modifier.editorialSliderBounds(height: Dp, thumbInset: Dp): Modifier =
    layout { measurable, constraints ->
        val insetPx = thumbInset.roundToPx()
        val width = constraints.maxWidth
        val placeable = measurable.measure(
            Constraints.fixedWidth(width + insetPx * 2).copy(minHeight = 0, maxHeight = Constraints.Infinity)
        )
        val reportedHeight = height.roundToPx()
        layout(width, reportedHeight) {
            placeable.place(-insetPx, (reportedHeight - placeable.height) / 2)
        }
    }
