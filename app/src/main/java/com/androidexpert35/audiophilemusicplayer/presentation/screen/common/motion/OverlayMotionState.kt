package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Single position of a full-screen layer that slides over the app (player, equalizer).
 *
 * The finger, the Back gesture and the settle spring all write the same [hidden] value, so
 * the layer never adds two animations up and any motion can be caught, reversed or continued
 * at its current speed.
 *
 * @param scope Composition scope running the settle spring.
 * @param initiallyOpen Whether the layer starts on screen.
 */
@Stable
class OverlayMotionState(private val scope: CoroutineScope, initiallyOpen: Boolean) {

    /** Share of the layer that is off-screen: `0` fully shown, `1` fully hidden. */
    var hidden by mutableFloatStateOf(if (initiallyOpen) SHOWN else HIDDEN)
        private set

    private var target = hidden
    private var velocity = 0f
    private var settleJob: Job? = null

    /**
     * Stops any running motion so the caller can drive the layer directly.
     */
    fun hold() {
        settleJob?.cancel()
        settleJob = null
        velocity = 0f
    }

    /**
     * Moves the layer with the finger, synchronously and within its travel.
     *
     * @param delta Change of [hidden], as a share of the layer's size.
     */
    fun dragBy(delta: Float) = moveTo(hidden + delta)

    /**
     * Places the layer at an exact position, for gestures that report progress.
     *
     * @param value New [hidden] value, limited to the layer's travel.
     */
    fun moveTo(value: Float) {
        hold()
        hidden = value.coerceIn(SHOWN, HIDDEN)
    }

    /**
     * Springs the layer fully in or out, continuing from its current position.
     *
     * @param open Whether the layer ends on screen.
     * @param releaseVelocity Speed the finger left it with, in layer sizes per second; `null`
     *   continues at the speed of the motion being replaced.
     * @param stiffness Spring stiffness.
     */
    fun settle(
        open: Boolean,
        releaseVelocity: Float? = null,
        stiffness: Float = MotionTokens.PlayerSlideStiffness,
    ) {
        val newTarget = if (open) SHOWN else HIDDEN
        // The state change that follows a gesture asks for the motion the gesture already began.
        if (releaseVelocity == null && newTarget == target && settleJob?.isActive == true) return
        val initialVelocity = releaseVelocity ?: velocity
        settleJob?.cancel()
        target = newTarget
        if (hidden == newTarget) {
            velocity = 0f
            return
        }
        settleJob = scope.launch {
            animate(
                initialValue = hidden,
                targetValue = newTarget,
                initialVelocity = initialVelocity,
                animationSpec = spring(
                    dampingRatio = MotionTokens.PlayerSlideDamping,
                    stiffness = stiffness,
                    visibilityThreshold = VISIBILITY_THRESHOLD,
                ),
            ) { value, speed ->
                hidden = value.coerceIn(SHOWN, HIDDEN)
                velocity = speed
            }
            hidden = newTarget
            velocity = 0f
        }
    }

    private companion object {
        const val SHOWN = 0f
        const val HIDDEN = 1f

        /** Below half a pixel on the tallest phones. */
        const val VISIBILITY_THRESHOLD = 0.0002f
    }
}

/**
 * Remembers the position of a full-screen layer and springs it whenever [isOpen] changes.
 *
 * @param isOpen Whether the layer is logically open.
 * @return The layer's position, also driven by its gestures.
 */
@Composable
fun rememberOverlayMotionState(isOpen: Boolean): OverlayMotionState {
    val scope = rememberCoroutineScope()
    val state = remember(scope) { OverlayMotionState(scope, isOpen) }
    LaunchedEffect(state, isOpen) { state.settle(open = isOpen) }
    return state
}

/**
 * Whether an open layer covers the pages.
 *
 * A page's own Back handler must stay off meanwhile: after a rotation it can register later than
 * the layer's one and would otherwise win.
 */
val LocalPagesCovered = compositionLocalOf { false }

/**
 * Lets the system Back gesture preview, complete or abandon the closing of a layer.
 *
 * The preview starts from wherever the layer is, so Back during an opening does not jump.
 * Compose it only while the layer is open: the latest handler wins over the page underneath.
 *
 * @param motion Position of the layer.
 * @param onClose Marks the layer closed once Back is confirmed.
 */
@Composable
fun OverlayBackHandler(motion: OverlayMotionState, onClose: () -> Unit) {
    PredictiveBackHandler { progress ->
        val start = motion.hidden
        try {
            progress.collect { event ->
                motion.moveTo(start + (1f - start) * event.progress * MotionTokens.BackPreviewFraction)
            }
            motion.settle(open = false)
            onClose()
        } catch (cancelled: CancellationException) {
            motion.settle(open = true, stiffness = MotionTokens.PlayerSnapBackStiffness)
            throw cancelled
        }
    }
}
