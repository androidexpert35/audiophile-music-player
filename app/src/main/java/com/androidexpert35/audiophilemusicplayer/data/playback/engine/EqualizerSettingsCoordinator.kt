package com.androidexpert35.audiophilemusicplayer.data.playback.engine

import android.util.Log
import com.androidexpert35.audiophilemusicplayer.data.playback.eq.EqRuntimeHolder
import com.androidexpert35.audiophilemusicplayer.di.ApplicationScope
import com.androidexpert35.audiophilemusicplayer.domain.repository.EqualizerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Makes playback follow the equalizer while the listener adjusts it.
 *
 * Edits only reach the audio thread, which glides to them. Switching the equalizer on or off is
 * different on the Audiophile engine: off means the untouched bit-perfect path, on means a float
 * one, so the current track is reloaded onto the other output. The Standard engine cross-fades by
 * itself, and a DSD transport is never equalized, so neither reloads.
 *
 * @property equalizerRepository Source of truth for the equalizer.
 * @property runtimeHolder Where the audio threads read the equalizer from.
 * @property engineManager Active-engine coordinator used to reload the track.
 * @property appScope Long-lived scope driving the observer.
 */
@Singleton
class EqualizerSettingsCoordinator @Inject internal constructor(
    private val equalizerRepository: EqualizerRepository,
    private val runtimeHolder: EqRuntimeHolder,
    private val engineManager: AudioEngineManager,
    @param:ApplicationScope private val appScope: CoroutineScope,
) {

    private val started = AtomicBoolean(false)

    /** Starts following the equalizer. Safe to call multiple times. */
    fun start() {
        if (!started.compareAndSet(false, true)) return
        // Published before returning, so the first track of the process already finds it.
        runtimeHolder.update(equalizerRepository.state.value, equalizerRepository.isComparing.value)
        appScope.launch {
            combine(equalizerRepository.state, equalizerRepository.isComparing, ::Pair)
                .collect { (state, isComparing) ->
                    val wasEnabled = runtimeHolder.isEnabled
                    // The reload reads the holder, so the holder comes first.
                    runtimeHolder.update(state, isComparing)
                    if (state.isEnabled != wasEnabled) reloadIfNeeded(state.isEnabled)
                }
        }
    }

    private fun reloadIfNeeded(isEnabled: Boolean) {
        if (engineManager.activeEngineType.value != EngineType.AUDIOPHILE) return
        if (engineManager.currentFormat.value?.isDsd == true) {
            Log.i(TAG, "Equalizer switched → enabled=$isEnabled; DSD transport is never equalized, skipping reload")
            return
        }
        Log.i(TAG, "Equalizer switched → enabled=$isEnabled; reloading track")
        runCatching { engineManager.reloadCurrentTrack() }
            .onFailure { Log.e(TAG, "Failed to reload track after equalizer switch: enabled=$isEnabled", it) }
    }

    private companion object {
        const val TAG = "EqualizerSettings"
    }
}
