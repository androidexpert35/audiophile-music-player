/*
 * Adapted from Kyant0/AndroidLiquidGlass (catalog/utils/DampedDragAnimation.kt).
 * Copyright Kyant. Licensed under the Apache License, Version 2.0:
 * http://www.apache.org/licenses/LICENSE-2.0
 */
package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.liquidglass

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.MutatorMutex
import androidx.compose.runtime.Stable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Spring-driven state for a draggable liquid-glass "droplet" (the iOS-style tab
 * selection indicator).
 *
 * - [value] follows the finger with a stiff spring, so the droplet glides between slots.
 * - [pressProgress] goes 0 → 1 while the finger is down; callers use it to fade in the
 *   lens refraction, chromatic dispersion, highlight and shadow.
 * - [scaleX] / [scaleY] swell the droplet on press with slightly different dampings,
 *   which produces the jelly wobble; [velocity] lets callers stretch it along the drag.
 *
 * All animations run in [animationScope] (a composition-bound scope).
 */
@Stable
internal class DampedDragAnimation(
    private val animationScope: CoroutineScope,
    initialValue: Float,
    private val valueRange: ClosedFloatingPointRange<Float>,
    visibilityThreshold: Float,
    private val initialScale: Float,
    private val pressedScale: Float,
    private val onDragStarted: DampedDragAnimation.(position: Offset) -> Unit,
    private val onDragStopped: DampedDragAnimation.(outcome: DragOutcome) -> Unit,
    private val onDrag: DampedDragAnimation.(size: IntSize, dragAmount: Offset) -> Unit,
) {

    private val valueAnimationSpec = spring(1f, 1000f, visibilityThreshold)
    private val velocityAnimationSpec = spring(0.5f, 300f, visibilityThreshold * 10f)
    private val pressProgressAnimationSpec = spring(1f, 1000f, 0.001f)
    private val scaleXAnimationSpec = spring(0.6f, 250f, 0.001f)
    private val scaleYAnimationSpec = spring(0.7f, 250f, 0.001f)

    private val valueAnimation = Animatable(initialValue, visibilityThreshold)
    private val velocityAnimation = Animatable(0f, 5f)
    private val pressProgressAnimation = Animatable(0f, 0.001f)
    private val scaleXAnimation = Animatable(initialScale, 0.001f)
    private val scaleYAnimation = Animatable(initialScale, 0.001f)

    private val mutatorMutex = MutatorMutex()
    private val velocityTracker = VelocityTracker()

    val value: Float get() = valueAnimation.value
    val targetValue: Float get() = valueAnimation.targetValue
    val pressProgress: Float get() = pressProgressAnimation.value
    val scaleX: Float get() = scaleXAnimation.value
    val scaleY: Float get() = scaleYAnimation.value
    val velocity: Float get() = velocityAnimation.value

    /** Gesture modifier to attach to the droplet. Observes only; never consumes. */
    val modifier: Modifier = Modifier.pointerInput(this) {
        val touchSlop = viewConfiguration.touchSlop
        var dragDistance = 0f
        inspectDragGestures(
            onDragStart = { down ->
                dragDistance = 0f
                onDragStarted(down.position)
                press()
            },
            onDragEnd = {
                onDragStopped(if (dragDistance < touchSlop) DragOutcome.Tap else DragOutcome.Drag)
                release()
            },
            onDragCancel = {
                onDragStopped(DragOutcome.Cancel)
                release()
            }
        ) { _, dragAmount ->
            dragDistance += dragAmount.getDistance()
            onDrag(size, dragAmount)
        }
    }

    private fun press() {
        velocityTracker.resetTracking()
        animationScope.launch {
            launch { pressProgressAnimation.animateTo(1f, pressProgressAnimationSpec) }
            launch { scaleXAnimation.animateTo(pressedScale, scaleXAnimationSpec) }
            launch { scaleYAnimation.animateTo(pressedScale, scaleYAnimationSpec) }
        }
    }

    private fun release() {
        animationScope.launch {
            withFrameNanos { }
            if (value != targetValue) {
                // Keep the droplet "lifted" until it has almost settled on its slot.
                val threshold = (valueRange.endInclusive - valueRange.start) * 0.025f
                snapshotFlow { valueAnimation.value }
                    .filter { abs(it - valueAnimation.targetValue) < threshold }
                    .first()
            }
            launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
            launch { scaleXAnimation.animateTo(initialScale, scaleXAnimationSpec) }
            launch { scaleYAnimation.animateTo(initialScale, scaleYAnimationSpec) }
        }
    }

    /** Jumps to [value] without animation (e.g. first resolved selection). */
    fun snapToValue(value: Float) {
        animationScope.launch { valueAnimation.snapTo(value.coerceIn(valueRange)) }
    }

    /** Moves the droplet toward [value] while the finger is dragging. */
    fun updateValue(value: Float) {
        val target = value.coerceIn(valueRange)
        animationScope.launch {
            valueAnimation.animateTo(target, valueAnimationSpec) { updateVelocity() }
        }
    }

    /** Animates the droplet to [value] with a brief press/release "hop". */
    fun animateToValue(value: Float) {
        animationScope.launch {
            mutatorMutex.mutate {
                press()
                val target = value.coerceIn(valueRange)
                launch { valueAnimation.animateTo(target, valueAnimationSpec) }
                if (velocity != 0f) {
                    launch { velocityAnimation.animateTo(0f, velocityAnimationSpec) }
                }
                release()
            }
        }
    }

    private fun updateVelocity() {
        velocityTracker.addPosition(SystemClock.uptimeMillis(), Offset(value, 0f))
        val span = valueRange.endInclusive - valueRange.start
        val targetVelocity = if (span > 0f) velocityTracker.calculateVelocity().x / span else 0f
        animationScope.launch { velocityAnimation.animateTo(targetVelocity, velocityAnimationSpec) }
    }
}

/** How a droplet gesture ended. */
internal enum class DragOutcome {
    /** Released without moving past the touch slop. */
    Tap,

    /** Released after a real drag. */
    Drag,

    /** Interrupted by the system (focus loss, heads-up, consumed pointer): never navigate. */
    Cancel
}
