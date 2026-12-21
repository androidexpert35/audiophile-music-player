package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import android.view.WindowManager
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetDefaults
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.offset
import androidx.compose.ui.window.DialogWindowProvider
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens

/**
 * Full-height modal sheet that slides with the same calm, iOS-like motion as the player
 * overlay, so every sheet opened from the player (lyrics, queue, audio details) feels the
 * same as swiping the player itself.
 *
 * Material's [ModalBottomSheet] takes its motion from [MaterialTheme.motionScheme]: the
 * default spatial spring for showing and for settling after a drag, and the *fast effects*
 * spring for hiding, which makes a dismissed sheet drop abruptly. This wrapper provides a
 * motion scheme whose spatial and fast-effects specs are the player's slide spring
 * ([MotionTokens.PlayerSlideStiffness], no bounce) to the sheet only; its [content] gets the
 * app's own motion scheme back, so buttons and other components inside are unchanged.
 * The nested [MaterialTheme] also re-provides the default ripple indication, text-selection
 * colors and `bodyLarge` text style inside the sheet, so custom values of those set around
 * the sheet by a caller would not reach its content.
 * Pair it with [rememberSmoothSheetState] for the player's dismiss thresholds.
 *
 * @param onDismissRequest Invoked once the sheet has been dismissed (swipe, scrim, Back).
 * @param modifier Applied to the sheet.
 * @param sheetState Sheet state; defaults to [rememberSmoothSheetState].
 * @param containerColor Sheet background.
 * @param scrimColor Color of the scrim behind the sheet.
 * @param shape Sheet outline.
 * @param dragHandle Optional drag handle above the content.
 * @param contentWindowInsets Insets consumed by the sheet content.
 * @param properties Sheet window behavior; use [DarkSheetProperties] when the sheet draws its
 *   own dark background, whose system-bar icons Material cannot infer from [containerColor].
 * @param content Sheet body.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SmoothModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberSmoothSheetState(),
    containerColor: Color = BottomSheetDefaults.ContainerColor,
    scrimColor: Color = BottomSheetDefaults.ScrimColor,
    shape: Shape = BottomSheetDefaults.ExpandedShape,
    dragHandle: @Composable (() -> Unit)? = { BottomSheetDefaults.DragHandle() },
    contentWindowInsets: @Composable () -> WindowInsets = { BottomSheetDefaults.modalWindowInsets },
    properties: ModalBottomSheetProperties = ModalBottomSheetDefaults.properties,
    content: @Composable ColumnScope.() -> Unit,
) {
    val appMotionScheme = MaterialTheme.motionScheme
    val sheetMotionScheme = remember(appMotionScheme) { SmoothSheetMotionScheme(appMotionScheme) }
    // Dim the platform applied behind the sheet's window before it was cleared (see below).
    var windowDim by remember { mutableFloatStateOf(0f) }

    MaterialTheme(motionScheme = sheetMotionScheme) {
        ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            sheetState = sheetState,
            shape = shape,
            containerColor = containerColor,
            scrimColor = scrimColor.withWindowDim(windowDim),
            dragHandle = dragHandle,
            contentWindowInsets = contentWindowInsets,
            properties = properties,
        ) {
            val sheetScope = this
            // Material's sheet window inherits `backgroundDimEnabled` from the platform dialog
            // theme, so the window manager dims the screen on top of the scrim. The scrim fades
            // with the sheet, but that dim stays until the window is gone and then fades on its
            // own, leaving a grey veil after a swipe dismiss. Fold it into the scrim instead.
            val window = (LocalView.current.parent as? DialogWindowProvider)?.window
            SideEffect {
                if (window != null && window.attributes.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND != 0) {
                    windowDim = window.attributes.dimAmount.coerceIn(0f, 1f)
                    window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                    window.setDimAmount(0f)
                }
            }
            // Restore the app's motion and viewport for everything inside the separate window.
            MaterialTheme(motionScheme = appMotionScheme) {
                RestoreViewportDensity {
                    sheetScope.content()
                }
            }
        }
    }
}

/**
 * This scrim with a black window dim of [dim] composited in, so the sheet looks as dark as
 * before the dim was cleared: `1 - (1 - a)(1 - dim)`.
 */
private fun Color.withWindowDim(dim: Float): Color =
    if (dim <= 0f) this else copy(alpha = 1f - (1f - alpha) * (1f - dim))

/*
 * Material wraps a modal sheet in `consumeWindowInsets` by its current offset, so inside the
 * sheet any inset *padding* (including `contentWindowInsets`) shrinks while the sheet is
 * dragged: a tall sheet then changes height or shifts its content under the finger and jumps.
 * These modifiers read the raw inset in measure instead (`getTop` ignores consumption), so
 * sheet geometry stays fixed during a drag. Pass `contentWindowInsets` without the top side.
 */

/** Caps the height at the incoming maximum less the top of [insets], so the sheet stops below it. */
internal fun Modifier.belowTopInset(insets: WindowInsets): Modifier = layout { measurable, constraints ->
    val topInsetPx = insets.getTop(this)
    val capped = if (constraints.hasBoundedHeight) {
        constraints.copy(maxHeight = (constraints.maxHeight - topInsetPx).coerceAtLeast(constraints.minHeight))
    } else {
        constraints
    }
    val placeable = measurable.measure(capped)
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

/** Pads the top by the raw top of [insets], for content drawn under the status bar. */
internal fun Modifier.fixedTopInsetPadding(insets: WindowInsets): Modifier = layout { measurable, constraints ->
    val top = insets.getTop(this)
    val inner = constraints.offset(vertical = -top)
    val placeable = measurable.measure(inner)
    val height = constraints.constrainHeight(placeable.height + top)
    layout(placeable.width, height) { placeable.place(0, top) }
}

/** Keeps system-bar icons light over sheets that are always dark, whatever the app theme. */
@OptIn(ExperimentalMaterial3Api::class)
internal val DarkSheetProperties = ModalBottomSheetProperties(
    isAppearanceLightStatusBars = false,
    isAppearanceLightNavigationBars = false,
)

/**
 * Sheet state for [SmoothModalBottomSheet]: hidden and fully expanded positions only, and a
 * slow drag must pass [MotionTokens.SwipeDismissDistanceFraction] of the window height to
 * dismiss. Note: Material3 1.5.0 ignores `SheetState.velocityThreshold` (flings use
 * foundation's fixed 125 dp/s), so [MotionTokens.SwipeDismissVelocityThreshold] is passed
 * for forward compatibility but does not filter flicks on modal sheets yet.
 *
 * Material measures that threshold from the expanded position whatever the sheet's height,
 * so a sheet that wraps short content would need a drag longer than itself: such sheets
 * pass a fixed [dismissDistance] (e.g. [MotionTokens.SwipeDismissShortSheetDistance]).
 *
 * @param dismissDistance Fixed slow-drag distance that dismisses, or `null` for
 *   [MotionTokens.SwipeDismissDistanceFraction] of the window height.
 * @return A remembered [SheetState] limited to hidden and expanded.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun rememberSmoothSheetState(dismissDistance: Dp? = null): SheetState {
    val distance by rememberUpdatedState(dismissDistance)
    val density by rememberUpdatedState(currentSystemDensity())
    val windowHeightPx by rememberUpdatedState(
        LocalWindowInfo.current.containerSize.height.toFloat()
    )
    return remember {
        SheetState(
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            positionalThreshold = {
                distance?.let { with(density) { it.toPx() } }
                    ?: (windowHeightPx * MotionTokens.SwipeDismissDistanceFraction)
            },
            velocityThreshold = {
                with(density) { MotionTokens.SwipeDismissVelocityThreshold.toPx() }
            },
        )
    }
}

/** [base] with the sheet's travel springs replaced by the player's slide spring. */
@Suppress("UNCHECKED_CAST")
private class SmoothSheetMotionScheme(private val base: MotionScheme) : MotionScheme by base {
    // Sheet travel is a Float offset in px: stop at 1 px instead of the default 0.01 px tail,
    // which kept the dismissed dialog window (and its touch blocking) alive ~0.4 s longer.
    private val slide = spring(
        dampingRatio = MotionTokens.PlayerSlideDamping,
        stiffness = MotionTokens.PlayerSlideStiffness,
        visibilityThreshold = 1f,
    )

    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = slide as FiniteAnimationSpec<T>

    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = slide as FiniteAnimationSpec<T>
}
