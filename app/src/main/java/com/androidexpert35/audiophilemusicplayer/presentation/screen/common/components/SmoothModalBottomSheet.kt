package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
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
 * Pair it with [rememberSmoothSheetState] for the player's dismiss thresholds.
 *
 * @param onDismissRequest Invoked once the sheet has been dismissed (swipe, scrim, Back).
 * @param modifier Applied to the sheet.
 * @param sheetState Sheet state; defaults to [rememberSmoothSheetState].
 * @param containerColor Sheet background.
 * @param scrimColor Color of the scrim behind the sheet.
 * @param shape Sheet outline.
 * @param dragHandle Optional drag handle above the content.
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
    content: @Composable ColumnScope.() -> Unit,
) {
    val appMotionScheme = MaterialTheme.motionScheme
    val sheetMotionScheme = remember(appMotionScheme) { SmoothSheetMotionScheme(appMotionScheme) }

    MaterialTheme(motionScheme = sheetMotionScheme) {
        ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            sheetState = sheetState,
            shape = shape,
            containerColor = containerColor,
            scrimColor = scrimColor,
            dragHandle = dragHandle,
        ) {
            val columnScope = this
            // Restore the app's motion for everything inside the sheet.
            MaterialTheme(motionScheme = appMotionScheme) {
                columnScope.content()
            }
        }
    }
}

/**
 * Sheet state for [SmoothModalBottomSheet]: hidden and fully expanded positions only, and a
 * slow drag must pass [MotionTokens.SwipeDismissDistanceFraction] of the window height to
 * dismiss. Note: Material3 1.5.0 ignores `SheetState.velocityThreshold` (flings use
 * foundation's fixed 125 dp/s), so [MotionTokens.SwipeDismissVelocityThreshold] is passed
 * for forward compatibility but does not filter flicks on modal sheets yet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun rememberSmoothSheetState(): SheetState {
    val density by rememberUpdatedState(LocalDensity.current)
    val windowHeightPx by rememberUpdatedState(
        LocalWindowInfo.current.containerSize.height.toFloat()
    )
    return remember {
        SheetState(
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            positionalThreshold = { windowHeightPx * MotionTokens.SwipeDismissDistanceFraction },
            velocityThreshold = {
                with(density) { MotionTokens.SwipeDismissVelocityThreshold.toPx() }
            },
        )
    }
}

/** [base] with the sheet's travel springs replaced by the player's slide spring. */
@Suppress("UNCHECKED_CAST")
private class SmoothSheetMotionScheme(private val base: MotionScheme) : MotionScheme by base {
    private val slide = spring<Any>(
        dampingRatio = MotionTokens.PlayerSlideDamping,
        stiffness = MotionTokens.PlayerSlideStiffness,
    )

    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = slide as FiniteAnimationSpec<T>

    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = slide as FiniteAnimationSpec<T>
}
