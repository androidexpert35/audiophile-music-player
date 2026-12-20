package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding

/**
 * Represents the current step of the initial onboarding and media-indexing journey.
 *
 * The optional "Music and audio" permission is not a step: the library is read through the
 * folders the user grants, so the permission is offered inside [RequiresMusicFolder] as an
 * accelerator and denying it never blocks onboarding.
 */
sealed interface OnboardingState {

    /** The saved selection and index are being checked; nothing actionable is shown yet. */
    data object Checking : OnboardingState

    /**
     * Indicates that the user still has to confirm where their music lives.
     *
     * The library is built only from folders the user picks, so this step is required
     * rather than optional: it is what keeps unrelated audio out of the catalogue and
     * the only way DSD files become readable at all. Several folders can be added before
     * the scan starts; the folders themselves live in [OnboardingUiModel.selectedFolders].
     *
     * @property hasFailedAttempt Whether a previous pick was cancelled or rejected while no
     *   folder was selected yet, so the screen can explain why the app is asking again.
     * @property failure Persistent explanation when the selected folder was rejected.
     */
    data class RequiresMusicFolder(
        val hasFailedAttempt: Boolean = false,
        val failure: OnboardingFailure? = null
    ) : OnboardingState

    /**
     * Keeps a failed scan actionable without requiring another folder grant.
     *
     * @property failure Explanation retained until the user retries or adds a folder.
     * @property canRetry Whether repeating the scan may resolve the failure.
     */
    data class IndexingFailed(val failure: OnboardingFailure, val canRetry: Boolean = failure.canRetry) : OnboardingState

    /**
     * Indicates that the app is currently indexing local audio files.
     *
     * @property progress Normalized progress in the inclusive range `0f..1f`.
     * @property currentFile Display-friendly name of the file currently being indexed.
     */
    data class Scanning(
        val progress: Float,
        val currentFile: String
    ) : OnboardingState

    /** Indicates that indexing finished and the app can continue to the home flow. */
    data object Completed : OnboardingState
}
