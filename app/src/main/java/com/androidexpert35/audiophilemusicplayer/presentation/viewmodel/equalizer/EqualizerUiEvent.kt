package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqFilterType

/** What the listener does on the equalizer screen. */
sealed interface EqualizerUiEvent {
    data object NavigateBack : EqualizerUiEvent

    /** The screen left the composition: a running comparison must not outlive it. */
    data object ScreenClosed : EqualizerUiEvent

    data class SetEnabled(val isEnabled: Boolean) : EqualizerUiEvent

    /** Carries the wanted state: committing a typed value can end the comparison just before. */
    data class SetComparing(val isComparing: Boolean) : EqualizerUiEvent
    data object Undo : EqualizerUiEvent

    data class SelectBand(val id: Int) : EqualizerUiEvent

    /** The "+" button. */
    data object AddBand : EqualizerUiEvent

    /** A double tap on empty graph. */
    data class AddBandAt(val frequencyHz: Float, val gainDb: Float) : EqualizerUiEvent

    /** One frame of a point being dragged. */
    data class DragBand(val id: Int, val frequencyHz: Float, val gainDb: Float) : EqualizerUiEvent

    /** A drag or a slider hold ended, so the next change is a new undo step. */
    data object GestureEnded : EqualizerUiEvent

    data class SetType(val type: EqFilterType) : EqualizerUiEvent
    data object ToggleBandEnabled : EqualizerUiEvent
    data object DeleteBand : EqualizerUiEvent

    /** Slider movements of the selected band. */
    data class SetFrequency(val frequencyHz: Float) : EqualizerUiEvent
    data class SetGain(val gainDb: Float) : EqualizerUiEvent
    data class SetQ(val q: Float) : EqualizerUiEvent

    /** An exact field was committed for the band it was opened on. */
    data class TypeValue(val bandId: Int, val parameter: EqParameter, val text: String) : EqualizerUiEvent

    data class SetPreamp(val db: Float) : EqualizerUiEvent
    data object ToggleAutoPreamp : EqualizerUiEvent

    data object OpenPresets : EqualizerUiEvent
    data object CloseSheet : EqualizerUiEvent
    data class LoadPreset(val id: String) : EqualizerUiEvent
    data class SavePreset(val name: String) : EqualizerUiEvent
    data class RenamePreset(val id: String, val name: String) : EqualizerUiEvent
    data class DeletePreset(val id: String) : EqualizerUiEvent

    /** "Import a file" in the preset sheet. */
    data object RequestImport : EqualizerUiEvent

    /** The system picker answered; null when nothing was picked or no picker exists. */
    data class DocumentPicked(val uri: String?) : EqualizerUiEvent

    data class ConfirmImport(val text: String) : EqualizerUiEvent
}
