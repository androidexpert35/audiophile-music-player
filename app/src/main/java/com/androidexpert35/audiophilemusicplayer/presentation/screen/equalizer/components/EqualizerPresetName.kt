package com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqFactoryPresets
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqPreset

/** Name shown for a preset; factory presets are named by the app, in the listener's language. */
@Composable
internal fun equalizerPresetName(preset: EqPreset?): String = when (preset?.id) {
    null -> stringResource(R.string.equalizer_preset_custom)
    EqFactoryPresets.FLAT_ID -> stringResource(R.string.equalizer_preset_flat)
    EqFactoryPresets.EXTENDED_BASS_ID -> stringResource(R.string.equalizer_preset_extended_bass)
    EqFactoryPresets.VOCAL_ID -> stringResource(R.string.equalizer_preset_vocal)
    EqFactoryPresets.LOW_VOLUME_ID -> stringResource(R.string.equalizer_preset_low_volume)
    else -> preset.name
}
