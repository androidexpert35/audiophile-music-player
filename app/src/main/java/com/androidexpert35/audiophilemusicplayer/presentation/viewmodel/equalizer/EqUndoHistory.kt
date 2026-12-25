package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer

/**
 * Edits the listener can take back, one step per gesture: a drag or a held slider changes the
 * curve on every frame but is undone in one tap. Kept in memory only.
 */
class EqUndoHistory(private val capacity: Int = 40) {
    private val steps = ArrayDeque<EqUndoStep>()
    private var isInGesture = false

    val canUndo: Boolean get() = steps.isNotEmpty()

    /** Records a self-contained edit (add, delete, typed value, type, preset load). */
    fun record(step: EqUndoStep) {
        isInGesture = false
        push(step)
    }

    /** Records an edit that is part of a continuous gesture; only its first change is kept. */
    fun recordGesture(step: EqUndoStep) {
        if (isInGesture) return
        isInGesture = true
        push(step)
    }

    /** The finger left the graph or the slider: the next change is a new step. */
    fun endGesture() {
        isInGesture = false
    }

    /** Takes the latest step off the history, or null when there is nothing to undo. */
    fun undo(): EqUndoStep? {
        isInGesture = false
        return steps.removeLastOrNull()
    }

    private fun push(step: EqUndoStep) {
        steps.addLast(step)
        if (steps.size > capacity) steps.removeFirst()
    }
}
