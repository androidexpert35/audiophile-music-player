package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqBand
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqCurve
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqLimits
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqPreset

/**
 * Everything the equalizer screen shows.
 *
 * @property isEnabled The equalizer switch.
 * @property availability Whether the equalizer can act on what is playing.
 * @property curve The curve being shaped.
 * @property selectedBandId The band the band card edits, null when there are no bands.
 * @property sampleRateHz Rate the curve is drawn at: the playing track's, else 48 kHz.
 * @property isComparing The original, level matched, is playing instead of the curve.
 * @property canUndo There is an edit to take back.
 * @property presets The listener's presets followed by the factory ones.
 * @property activePresetId The preset the curve comes from.
 * @property isModified The curve no longer matches that preset.
 * @property preampDb Level change applied before the filters.
 * @property peakAfterPreampDb Highest point of the curve once the preamp is applied.
 * @property compareLevelDb Level applied to the original while comparing.
 * @property sheet The bottom sheet on screen, null when none.
 */
data class EqualizerUiModel(
    val isEnabled: Boolean = false,
    val availability: EqAvailability = EqAvailability.AVAILABLE,
    val curve: EqCurve = EqCurve.FLAT,
    val selectedBandId: Int? = null,
    val sampleRateHz: Int = DEFAULT_SAMPLE_RATE_HZ,
    val isComparing: Boolean = false,
    val canUndo: Boolean = false,
    val presets: List<EqPreset> = emptyList(),
    val activePresetId: String? = null,
    val isModified: Boolean = false,
    val preampDb: Double = 0.0,
    val peakAfterPreampDb: Double = 0.0,
    val compareLevelDb: Double = 0.0,
    val sheet: EqSheet? = null,
) {
    val selectedBand: EqBand? get() = curve.bands.firstOrNull { it.id == selectedBandId }

    /** DSD is playing: switch, graph and controls are disabled. */
    val isLocked: Boolean get() = availability == EqAvailability.DSD_TRANSPORT

    /** The curve is what is heard now; otherwise it is drawn dashed. */
    val isLive: Boolean
        get() = isEnabled && availability == EqAvailability.AVAILABLE && !isComparing

    val canCompare: Boolean get() = isEnabled && availability == EqAvailability.AVAILABLE

    val canAddBand: Boolean get() = curve.bands.size < EqLimits.MAX_BANDS

    companion object {
        const val DEFAULT_SAMPLE_RATE_HZ = 48_000
    }
}
