package com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq

/**
 * The equalizer as the listener left it.
 *
 * @property isEnabled Whether the equalizer processes playback at all.
 * @property curve The curve being edited or heard.
 * @property activePresetId Preset the curve was loaded from, or null when it comes from none.
 * @property isModified Whether [curve] no longer sounds like the active preset.
 */
data class EqState(
    val isEnabled: Boolean,
    val curve: EqCurve,
    val activePresetId: String?,
    val isModified: Boolean,
) {
    companion object {
        /** First launch: off, with nothing to hear when it is switched on. */
        val DEFAULT = EqState(
            isEnabled = false,
            curve = EqCurve.FLAT,
            activePresetId = EqFactoryPresets.FLAT_ID,
            isModified = false,
        )
    }
}
