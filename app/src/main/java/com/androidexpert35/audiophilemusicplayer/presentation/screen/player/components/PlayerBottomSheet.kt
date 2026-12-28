package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion.OverlayBackHandler
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion.OverlayMotionState
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens

/**
 * Full-screen container that supports swipe-down dismissal for the now-playing overlay.
 *
 * The sheet does not move itself: the finger, the Back gesture and the settle spring all drive
 * [motion], and `AppNavigator` translates the whole layer from it. With one position there is
 * nothing to add up or reset, a release keeps the finger's speed, and a player caught halfway
 * continues from where it is.
 *
 * Dismissal needs a real downward flick ([MotionTokens.SwipeDismissVelocityThreshold]) or a
 * drag past [MotionTokens.SwipeDismissDistanceFraction] of the screen, so small, slow movements
 * snap back instead of closing the player. [onDismissRequest] is called as soon as the gesture
 * decides, so a quick tap on the mini-player re-opens the player while it is still leaving.
 *
 * @param isOpen Whether the player is currently logically open. Gates Back and the drag so an
 *   off-screen player never interferes with other screens.
 * @param motion Position of the player layer.
 * @param onDismissRequest Callback invoked when a dismiss gesture (or Back) is accepted.
 * @param content Player sheet content slot.
 */
@Composable
internal fun PlayerBottomSheet(
    isOpen: Boolean,
    motion: OverlayMotionState,
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit
) {
    val screenHeightPx = LocalWindowInfo.current.containerSize.height.coerceAtLeast(1).toFloat()
    val dismissVelocity = with(LocalDensity.current) {
        MotionTokens.SwipeDismissVelocityThreshold.toPx()
    } / screenHeightPx

    val currentIsOpen by rememberUpdatedState(isOpen)

    // Registered only while open: the latest handler wins, so the player comes before any
    // handler of the page underneath (such as an open playlist search).
    if (isOpen) {
        OverlayBackHandler(motion, onDismissRequest)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .draggable(
                enabled = isOpen,
                orientation = Orientation.Vertical,
                state = rememberDraggableState { delta -> motion.dragBy(delta / screenHeightPx) },
                onDragStarted = { motion.hold() },
                onDragStopped = { velocityPx ->
                    val velocity = velocityPx / screenHeightPx
                    val isFlick = velocity > dismissVelocity
                    val isPastThreshold =
                        velocity >= 0f && motion.hidden >= MotionTokens.SwipeDismissDistanceFraction
                    if (isFlick || isPastThreshold) {
                        motion.settle(open = false, releaseVelocity = velocity)
                        onDismissRequest()
                    } else {
                        // A drag cut short because the player was closed must not bring it back.
                        motion.settle(
                            open = currentIsOpen,
                            releaseVelocity = velocity,
                            stiffness = MotionTokens.PlayerSnapBackStiffness,
                        )
                    }
                }
            )
    ) {
        content()
    }
}
