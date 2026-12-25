package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer

/** One-off feedback of the equalizer screen. */
sealed interface EqualizerUiEffect {
    /** A short explanation shown in a snackbar. */
    data class Message(val text: String) : EqualizerUiEffect

    /** Opens the system document picker for a ParametricEQ text file. */
    data object OpenDocumentPicker : EqualizerUiEffect
}
