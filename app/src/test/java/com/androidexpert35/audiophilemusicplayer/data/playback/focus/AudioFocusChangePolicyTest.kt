package com.androidexpert35.audiophilemusicplayer.data.playback.focus

import android.media.AudioManager
import com.androidexpert35.audiophilemusicplayer.data.playback.engine.EngineType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Verifies the focus policy used to protect exclusive USB ownership. */
class AudioFocusChangePolicyTest {

    @Test
    fun `given focus gain when resolved then playback may continue`() {
        assertEquals(
            AudioFocusState.GRANTED,
            AudioFocusChangePolicy.resolve(AudioManager.AUDIOFOCUS_GAIN),
        )
    }

    @Test
    fun `temporary loss and duck permit recovery on platform outputs`() {
        val losses = listOf(
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK,
        )

        losses.forEach { focusChange ->
            assertEquals(
                AudioFocusState.TRANSIENT_LOSS,
                AudioFocusChangePolicy.resolve(focusChange),
            )
            val state = AudioFocusChangePolicy.resolve(focusChange)
            assertTrue(AudioFocusChangePolicy.canResume(state, EngineType.STANDARD, null))
            assertTrue(AudioFocusChangePolicy.canResume(state, EngineType.AUDIOPHILE, 7))
            assertFalse(AudioFocusChangePolicy.canResume(state, EngineType.AUDIOPHILE, 0))
            assertFalse(AudioFocusChangePolicy.canResume(state, EngineType.AUDIOPHILE, null))
        }
    }

    @Test
    fun `permanent loss denial and unknown events never allow automatic recovery`() {
        assertEquals(AudioFocusState.LOST, AudioFocusChangePolicy.resolve(AudioManager.AUDIOFOCUS_LOSS))
        assertEquals(AudioFocusState.LOST, AudioFocusChangePolicy.resolve(12345))
        for (state in listOf(AudioFocusState.DENIED, AudioFocusState.LOST)) {
            EngineType.entries.forEach { engine ->
                assertFalse(AudioFocusChangePolicy.canResume(state, engine, 7))
            }
        }
    }
}
