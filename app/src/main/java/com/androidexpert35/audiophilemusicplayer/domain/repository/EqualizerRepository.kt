package com.androidexpert35.audiophilemusicplayer.domain.repository

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqCurve
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqPreset
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqState
import kotlinx.coroutines.flow.StateFlow

/**
 * Keeps the listener's equalizer: the curve in use, its presets and the comparison mode.
 *
 * Changes are visible in the flows at once, so playback follows a drag; saving them to disk
 * happens afterwards.
 */
interface EqualizerRepository {

    /** The equalizer as it is now. */
    val state: StateFlow<EqState>

    /** The listener's own presets in creation order, followed by the factory ones. */
    val presets: StateFlow<List<EqPreset>>

    /** Whether the original is being heard at matched loudness. Never survives a restart. */
    val isComparing: StateFlow<Boolean>

    /**
     * Switches the equalizer on or off. Switching it off ends the comparison.
     *
     * @param isEnabled Whether playback goes through the equalizer.
     */
    fun setEnabled(isEnabled: Boolean)

    /**
     * Replaces the curve in use and ends the comparison.
     *
     * @param curve New curve; values outside the limits are clamped.
     * @param activePresetId Preset the curve belongs to; differs from the current one only when
     *   undoing the loading of a preset. Unknown ids count as none.
     */
    fun updateCurve(curve: EqCurve, activePresetId: String? = state.value.activePresetId)

    /**
     * Starts or ends the comparison with the original. Ignored while the equalizer is off.
     *
     * @param isComparing Whether to hear the original.
     */
    fun setComparing(isComparing: Boolean)

    /**
     * Makes a preset the curve in use.
     *
     * @param id Identity of the preset.
     * @return False when no such preset exists.
     */
    fun loadPreset(id: String): Boolean

    /**
     * Stores a curve under a name and makes it the one in use.
     *
     * A preset of the listener with the same name, whatever its case, is overwritten.
     *
     * @param name Name typed by the listener; surrounding spaces are dropped.
     * @param curve Curve to store.
     * @return False when the name is blank.
     */
    fun savePreset(name: String, curve: EqCurve = state.value.curve): Boolean

    /**
     * Gives a preset of the listener another name.
     *
     * @param id Identity of the preset.
     * @param name New name; surrounding spaces are dropped.
     * @return False when the name is blank or taken, or the preset is a factory one or unknown.
     */
    fun renamePreset(id: String, name: String): Boolean

    /**
     * Removes a preset of the listener. The curve in use is kept even if it came from it.
     *
     * @param id Identity of the preset.
     * @return False when the preset is a factory one or unknown.
     */
    fun deletePreset(id: String): Boolean
}
