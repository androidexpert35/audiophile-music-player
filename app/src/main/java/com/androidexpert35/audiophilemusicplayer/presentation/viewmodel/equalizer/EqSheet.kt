package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer

/** The bottom sheet of the equalizer screen. */
sealed interface EqSheet {
    /** Load, save, rename and delete presets. */
    data object Presets : EqSheet

    /**
     * Preview of a ParametricEQ text before importing it.
     *
     * @property text The picked file's text, empty when the curve is going to be pasted.
     * @property isUnreadable The picked file could not be read.
     */
    data class Import(val text: String = "", val isUnreadable: Boolean = false) : EqSheet
}
