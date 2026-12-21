package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.shell

import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.BottomNavDestination

/**
 * One-shot side-effects emitted from [AppShellViewModel] to the UI layer.
 */
sealed interface AppShellUiEffect {

    /**
     * Indicates a playback error originating from mini-player controls.
     *
     * @property message Human-readable error description.
     */
    data class PlaybackError(val message: String) : AppShellUiEffect

    /**
     * Reports a tap on the bottom-bar tab that is already open, so its screen can act on it
     * (the Search page focuses its field and opens the keyboard).
     *
     * @property destination The tab tapped again.
     */
    data class DestinationReselected(val destination: BottomNavDestination) : AppShellUiEffect
}

