package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding

/** Selects the Editorial composition for the current onboarding state. */
enum class OnboardingScreenKind {
    Checking, Welcome, Folders, Scanning, Ready, ScanFailed, FolderFailed
}

/** Resolves the screen solely from the immutable onboarding model. */
fun OnboardingUiModel.screenKind(): OnboardingScreenKind = when (val step = state) {
    OnboardingState.Checking -> OnboardingScreenKind.Checking
    is OnboardingState.RequiresMusicFolder -> when {
        selectedFolders.isNotEmpty() -> OnboardingScreenKind.Folders
        step.failure != null -> OnboardingScreenKind.FolderFailed
        else -> OnboardingScreenKind.Welcome
    }
    is OnboardingState.Scanning -> OnboardingScreenKind.Scanning
    OnboardingState.Completed -> OnboardingScreenKind.Ready
    is OnboardingState.IndexingFailed -> OnboardingScreenKind.ScanFailed
}
