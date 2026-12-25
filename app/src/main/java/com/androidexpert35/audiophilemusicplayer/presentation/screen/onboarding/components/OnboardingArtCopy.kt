package com.androidexpert35.audiophilemusicplayer.presentation.screen.onboarding.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.tooling.preview.Preview
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.common.LibraryResourceError
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimary
import com.androidexpert35.audiophilemusicplayer.presentation.theme.EditorialRobotoMono
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingScreenKind
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingState
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingUiModel
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.screenKind
import com.androidexpert35.audiophilemusicplayer.presentation.screen.onboarding.components.OnboardingEditorialTokens as T

/** Displays the localized headline, progress or support code and explanation of the current step. */
@Composable
internal fun OnboardingArtCopy(model: OnboardingUiModel) {
    val kind = model.screenKind()
    if (kind == OnboardingScreenKind.Checking || kind == OnboardingScreenKind.Folders) return
    val failure = when (val state = model.state) {
        is OnboardingState.RequiresMusicFolder -> state.failure
        is OnboardingState.IndexingFailed -> state.failure
        else -> null
    }
    val scanning = model.state as? OnboardingState.Scanning
    val headline = when (kind) {
        OnboardingScreenKind.Welcome -> R.string.onboarding_folder_title
        OnboardingScreenKind.Scanning -> R.string.onboarding_scanning_title
        OnboardingScreenKind.Ready -> R.string.onboarding_completed_title
        OnboardingScreenKind.ScanFailed -> R.string.onboarding_scan_failed_title
        OnboardingScreenKind.FolderFailed -> R.string.onboarding_folder_failed_title
        OnboardingScreenKind.Checking, OnboardingScreenKind.Folders -> return
    }
    val withFolders = model.showsScanFolders()
    val body = when {
        withFolders && failure?.error == LibraryResourceError.STORAGE_UNAVAILABLE ->
            stringResource(R.string.onboarding_scan_storage_message)
        withFolders && failure?.error == LibraryResourceError.SCAN_READ_FAILED ->
            stringResource(R.string.onboarding_scan_read_message)
        else -> failure?.message
    } ?: stringResource(when (kind) {
        OnboardingScreenKind.Welcome -> R.string.onboarding_folder_message
        OnboardingScreenKind.Scanning -> R.string.onboarding_scanning_message
        else -> R.string.onboarding_completed_message
    })
    Column(
        Modifier.fillMaxWidth().then(
            if (failure != null) Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite } else Modifier
        )
    ) {
        when {
            kind == OnboardingScreenKind.Welcome -> Text(
                stringResource(R.string.app_name).uppercase(),
                color = AudiophileOnSurfaceVariant,
                fontSize = T.OverlineSize, lineHeight = T.OverlineHeight,
                fontWeight = FontWeight.Bold, letterSpacing = T.OverlineTracking,
            )
            scanning != null -> Text(
                stringResource(R.string.onboarding_scanning_progress, (scanning.progress * 100).toInt()),
                modifier = Modifier.semantics {
                    progressBarRangeInfo = ProgressBarRangeInfo(scanning.progress.coerceIn(0f, 1f), 0f..1f)
                },
                color = AudiophilePrimary, fontFamily = EditorialRobotoMono,
                fontSize = T.DetailSize, lineHeight = T.OverlineHeight, fontWeight = FontWeight.Medium,
            )
            failure != null -> Text(
                stringResource(R.string.library_error_title, failure.code),
                color = T.Error, fontFamily = EditorialRobotoMono,
                fontSize = T.DetailSize, lineHeight = T.OverlineHeight, fontWeight = FontWeight.Medium,
            )
            else -> Spacer(Modifier.height(T.ReadyGap - T.HeadlineGap))
        }
        Text(
            // Beside the folder list the headline takes one line; its break is only for the tall layout.
            stringResource(headline).let { if (withFolders) it.replace('\n', ' ') else it },
            modifier = Modifier.padding(top = T.HeadlineGap).testTag("onboarding_headline").semantics { heading() },
            color = AudiophileOnSurface, fontSize = if (withFolders) T.ScanFoldersHeadlineSize else T.HeadlineSize,
            lineHeight = if (withFolders) T.ScanFoldersHeadlineLineHeight else T.HeadlineLineHeight,
            fontWeight = FontWeight.ExtraBold, letterSpacing = T.HeadlineTracking,
        )
        Text(
            body, modifier = Modifier.padding(top = T.BodyGap),
            color = AudiophileOnSurfaceVariant, fontSize = T.BodySize, lineHeight = T.BodyHeight,
            style = LocalTextStyle.current.copy(lineBreak = LineBreak.Paragraph),
        )
    }
}

@Preview(widthDp = 358, locale = "it", showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun ArtCopyPreview() = OnboardingArtCopy(OnboardingUiModel(OnboardingState.Scanning(0.62f, "")))
