package com.androidexpert35.audiophilemusicplayer.data.playback.eq

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqState
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Hands the listener's equalizer to the audio threads of both playback engines.
 *
 * The only equalizer state that crosses threads. An audio thread reads it once per chunk, without a
 * lock; [com.androidexpert35.audiophilemusicplayer.data.playback.engine.EqualizerSettingsCoordinator]
 * is the only writer.
 */
@Singleton
internal class EqRuntimeHolder @Inject constructor() {

    /** Curve and comparison mode to apply. Follows every edit, also while the equalizer is off. */
    @Volatile
    var settings: EqRuntimeSettings = EqRuntimeSettings(EqState.DEFAULT.curve)
        private set

    /** Whether the listener has switched the equalizer on. */
    @Volatile
    var isEnabled: Boolean = EqState.DEFAULT.isEnabled
        private set

    /**
     * Publishes the equalizer as the listener has set it.
     *
     * @param state Switch and curve in use.
     * @param isComparing Whether the original is being heard at matched loudness.
     */
    fun update(state: EqState, isComparing: Boolean) {
        val next = EqRuntimeSettings(state.curve, isComparing)
        // The processor skips its work when it sees the same instance again.
        if (next != settings) settings = next
        isEnabled = state.isEnabled
    }
}
