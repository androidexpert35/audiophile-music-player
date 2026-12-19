package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.settings

/**
 * Immutable UI state for the Settings hub screen.
 *
 * Holds the live state behind each category row's one-line status subtitle and the
 * "Percorso audio" card; every other control lives in the per-category sub-screens.
 *
 * @property audiophileEngineEnabled Whether the bit-perfect engine is currently preferred.
 * @property isAudiophileEngineSwitchInProgress Whether the engine is hot-swapping after a toggle
 *   on the "Percorso audio" card; the switch is disabled meanwhile.
 * @property isUsbDacConnected Whether a USB DAC is currently connected.
 * @property isUsbDirectOutputReady Whether the connected DAC is permitted and ready for direct
 *   USB output, so the audio path card may say Android is bypassed.
 * @property musicFolderCount Number of folders the library scan is currently scoped to.
 * @property visibleLibrarySectionCount Number of library sections currently visible.
 * @property totalLibrarySectionCount Total number of library sections that exist.
 * @property clearQueueOnExit Whether the playback queue is cleared when the app is
 *   removed from Recents.
 */
data class SettingsUiModel(
    val audiophileEngineEnabled: Boolean = false,
    val isAudiophileEngineSwitchInProgress: Boolean = false,
    val isUsbDacConnected: Boolean = false,
    val isUsbDirectOutputReady: Boolean = false,
    val musicFolderCount: Int = 0,
    val visibleLibrarySectionCount: Int = 0,
    val totalLibrarySectionCount: Int = 0,
    val clearQueueOnExit: Boolean = false,
)
