package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding

import com.androidexpert35.audiophilemusicplayer.domain.model.common.LibraryResourceError

/**
 * Localized information and recovery options for the failure currently visible on screen.
 *
 * @property error Stable support error reported to diagnostics.
 * @property message Localized explanation shown in the recovery screen.
 */
data class OnboardingFailure(val error: LibraryResourceError, val message: String) {
    /** Stable numeric support code. */
    val code: Int get() = error.code
    /** Whether repeating the failed operation may restore access. */
    val canRetry: Boolean get() = error.isRecoverable
}
