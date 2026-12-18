package com.androidexpert35.audiophilemusicplayer.data.playback.engine.audiophile

import android.os.Handler

/**
 * Keeps one audio write, USB poll or decoder retry pending on the audio thread.
 *
 * A session restart must remove the old callback before scheduling its successor.
 * Checking a shared playing flag alone would revive every queued callback when
 * the new session starts, multiplying blocking writes between transport commands.
 *
 * @param handler Audio handler that owns all calls, including cancellation.
 * @param iterate Processes one transport block and schedules the next if needed.
 */
internal class BitPerfectWriteLoop(
    private val handler: Handler,
    private val iterate: () -> Unit,
) : Runnable {
    private var pending = false

    /** Schedules at most one continuation, including delayed retries. */
    fun schedule(delayMs: Long = 0L) {
        if (!pending) pending = handler.postDelayed(this, delayMs)
    }

    /** Discards any outstanding work before a seek, pause or session replacement. */
    fun cancel() {
        handler.removeCallbacks(this)
        pending = false
    }

    override fun run() {
        pending = false
        iterate()
    }
}
