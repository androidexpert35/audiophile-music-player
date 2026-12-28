package com.androidexpert35.audiophilemusicplayer.data.playback.focus

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Verifies the Play intent shared by Media3 commands and focus callbacks. */
class AudioFocusRecoveryTest {
    private val recovery = AudioFocusRecovery()

    @Test
    fun `transient loss retains play intent and completed pause permits exactly one gain`() {
        recovery.command(true)
        assertFalse(recovery.finish(resume = true))
        recovery.interrupt(recoverable = true)
        assertTrue(recovery.phase.value == AudioFocusRecovery.Phase.WAITING)
        assertTrue(recovery.playWhenReady)
        assertTrue(recovery.finish(resume = true))
        assertFalse(recovery.phase.value == AudioFocusRecovery.Phase.WAITING)
        assertFalse(recovery.finish(resume = true))
    }

    @Test
    fun `second loss while restarting retains the request and permits another gain`() {
        recovery.command(true)
        recovery.interrupt(recoverable = true)
        assertTrue(recovery.finish(resume = true))
        assertTrue(recovery.phase.value == AudioFocusRecovery.Phase.RESUMING)
        recovery.interrupt(recoverable = true)
        assertTrue(recovery.finish(resume = true))
        recovery.command(false)
        assertTrue(recovery.phase.value == AudioFocusRecovery.Phase.NONE)
    }

    @Test
    fun `manual pause before or during interruption vetoes later gain`() {
        recovery.interrupt(recoverable = true)
        assertFalse(recovery.finish(resume = true))
        recovery.command(true)
        recovery.interrupt(recoverable = true)
        recovery.command(false)
        assertFalse(recovery.finish(resume = true))
        assertFalse(recovery.playWhenReady)
    }

    @Test
    fun `failed teardown or unsafe route consumes pending recovery without playing`() {
        recovery.command(true)
        recovery.interrupt(recoverable = true)
        assertFalse(recovery.finish(resume = false))
        assertFalse(recovery.playWhenReady)
        assertFalse(recovery.finish(resume = true))
    }

    @Test
    fun `permanent loss clears intent even without a paused engine callback`() {
        recovery.command(true)
        recovery.interrupt(recoverable = false)
        assertFalse(recovery.playWhenReady)
        assertFalse(recovery.phase.value == AudioFocusRecovery.Phase.WAITING)
    }
}
