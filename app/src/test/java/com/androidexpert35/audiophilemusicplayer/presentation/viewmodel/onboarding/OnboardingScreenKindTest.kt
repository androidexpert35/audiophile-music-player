package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding

import com.androidexpert35.audiophilemusicplayer.domain.model.common.LibraryResourceError
import com.androidexpert35.audiophilemusicplayer.domain.model.library.MusicFolder
import org.junit.Assert.assertEquals
import org.junit.Test

class OnboardingScreenKindTest {
    @Test
    fun `maps every onboarding composition independently of report and permission flags`() {
        val folder = MusicFolder("id", "Music", "Internal")
        val failure = OnboardingFailure(LibraryResourceError.FOLDER_SAVE_FAILED, "Unable to save folder")
        val cases = listOf(
            OnboardingUiModel() to OnboardingScreenKind.Checking,
            OnboardingUiModel(OnboardingState.RequiresMusicFolder()) to OnboardingScreenKind.Welcome,
            OnboardingUiModel(OnboardingState.RequiresMusicFolder(true)) to OnboardingScreenKind.Welcome,
            OnboardingUiModel(OnboardingState.RequiresMusicFolder(), listOf(folder)) to OnboardingScreenKind.Folders,
            OnboardingUiModel(OnboardingState.RequiresMusicFolder(true, failure), listOf(folder)) to OnboardingScreenKind.Folders,
            OnboardingUiModel(OnboardingState.RequiresMusicFolder(true, failure)) to OnboardingScreenKind.FolderFailed,
            OnboardingUiModel(OnboardingState.Scanning(0.5f, "Music/song.flac")) to OnboardingScreenKind.Scanning,
            OnboardingUiModel(OnboardingState.Completed) to OnboardingScreenKind.Ready,
            OnboardingUiModel(OnboardingState.IndexingFailed(failure)) to OnboardingScreenKind.ScanFailed,
            OnboardingUiModel(OnboardingState.IndexingFailed(failure, false)) to OnboardingScreenKind.ScanFailed,
        )
        cases.forEach { (model, expected) ->
            assertEquals(expected, model.screenKind())
            assertEquals(expected, model.copy(audioPermissionGranted = true, preparingReport = true).screenKind())
            assertEquals(expected, model.copy(reportFailure = "Report failed").screenKind())
        }
    }
}
