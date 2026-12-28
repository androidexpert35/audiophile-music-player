package com.androidexpert35.audiophilemusicplayer.data.playback.focus

import android.media.AudioManager
import com.androidexpert35.audiophilemusicplayer.data.playback.engine.EngineType

/** Maps Android focus callbacks to the conservative policy required by bit-perfect playback. */
internal object AudioFocusChangePolicy {

    /**
     * Allow automatic recovery only on platform playback paths. A raw USB sink
     * has no Android audio session, and an unknown Audiophile route fails closed.
     */
    fun canResume(state: AudioFocusState, engine: EngineType, audioSessionId: Int?): Boolean =
        state == AudioFocusState.TRANSIENT_LOSS &&
            (engine == EngineType.STANDARD || (audioSessionId ?: 0) > 0)

    /**
     * Converts a platform focus callback into app-owned focus state.
     *
     * Ducking is treated as loss because applying a gain reduction would alter
     * the bit-perfect signal, while ignoring it would keep the DAC unavailable
     * to the application that requested focus.
     */
    fun resolve(focusChange: Int): AudioFocusState = when (focusChange) {
        AudioManager.AUDIOFOCUS_GAIN -> AudioFocusState.GRANTED
        AudioManager.AUDIOFOCUS_LOSS -> AudioFocusState.LOST
        AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
        AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> AudioFocusState.TRANSIENT_LOSS
        else -> AudioFocusState.LOST
    }
}
