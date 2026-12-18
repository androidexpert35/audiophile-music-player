package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding

import androidx.compose.runtime.Immutable
import com.androidexpert35.audiophilemusicplayer.domain.model.library.MusicFolder

/**
 * Immutable UI model for the onboarding screen.
 *
 * @property state Current onboarding step rendered by the Compose screen.
 * @property selectedFolders Folders already granted, shown on the folder step so the user can
 *   add more before continuing. Cancelling a later pick never removes them.
 * @property audioPermissionGranted Whether the optional "Music and audio" permission is held;
 *   it only speeds up scans of internal storage and SD cards, so the offer is hidden once granted.
 * @property preparingReport Prevents duplicate drafts while diagnostics are prepared.
 * @property reportFailure Actionable feedback if report preparation or email launch failed.
 */
@Immutable
data class OnboardingUiModel(
    val state: OnboardingState = OnboardingState.Checking,
    val selectedFolders: List<MusicFolder> = emptyList(),
    val audioPermissionGranted: Boolean = false,
    val preparingReport: Boolean = false,
    val reportFailure: String? = null
)
