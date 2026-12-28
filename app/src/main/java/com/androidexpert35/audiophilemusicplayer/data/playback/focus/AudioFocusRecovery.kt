package com.androidexpert35.audiophilemusicplayer.data.playback.focus

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Tracks the listener's Play intent independently of a focus-induced engine pause on Main. */
internal class AudioFocusRecovery {
    /** A gain can precede the engine's asynchronous transition back to PLAYING. */
    enum class Phase { NONE, WAITING, RESUMING }

    private val pending = MutableStateFlow(Phase.NONE)

    /** Retain the current focus request only while recovery is possible. */
    val phase = pending.asStateFlow()

    /** Media3 intent survives only pauses initiated by a recoverable interruption. */
    var playWhenReady = false
        private set

    /** Explicit transport commands supersede any pending recovery. */
    fun command(play: Boolean) {
        pending.value = Phase.NONE
        playWhenReady = play
    }

    /** Never arm a resume if the user paused before Android delivered the loss. */
    fun interrupt(recoverable: Boolean) {
        playWhenReady = playWhenReady && recoverable
        pending.value = if (playWhenReady) Phase.WAITING else Phase.NONE
    }

    /** Consume at most one gain after teardown, or cancel without starting the engine. */
    fun finish(resume: Boolean): Boolean {
        if (pending.value == Phase.NONE) return false
        if (!resume) {
            command(false)
            return false
        }
        if (pending.value != Phase.WAITING) return false
        pending.value = Phase.RESUMING
        return true
    }
}
