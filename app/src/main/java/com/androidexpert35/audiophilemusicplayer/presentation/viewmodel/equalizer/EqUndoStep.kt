package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqCurve

/**
 * What one Undo brings back.
 *
 * @property curve The curve before the edit.
 * @property activePresetId The preset in use before the edit.
 * @property selectedBandId The band that was selected before the edit.
 */
data class EqUndoStep(
    val curve: EqCurve,
    val activePresetId: String?,
    val selectedBandId: Int?,
)
