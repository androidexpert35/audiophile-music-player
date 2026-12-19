package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.settings

import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsCategory

/**
 * User intents emitted from the Settings hub screen.
 */
sealed interface SettingsUiEvent {
    /** Opens the sub-screen for the tapped category. */
    data class OpenCategory(val category: SettingsCategory) : SettingsUiEvent

    /**
     * Toggles the audiophile (bit-perfect) engine from the "Percorso audio" card. Handled with
     * the same use case, guard and error fallback as
     * [AudioEngineSettingsUiEvent.SetAudiophileEngineEnabled].
     */
    data class SetAudiophileEngineEnabled(val enabled: Boolean) : SettingsUiEvent
}
