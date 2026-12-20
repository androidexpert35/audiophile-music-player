package com.androidexpert35.audiophilemusicplayer.presentation.screen.onboarding.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.common.LibraryResourceError
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.PillButton
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.PillButtonStyle
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.settingsCardSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant
import com.androidexpert35.audiophilemusicplayer.presentation.theme.EditorialRobotoMono
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingFailure
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingUiModel
import com.androidexpert35.audiophilemusicplayer.presentation.screen.onboarding.components.OnboardingEditorialTokens as T

/** Exposes failure recovery while retaining previously selected folders and Continue. */
@Composable
internal fun OnboardingFolderFailureCard(
    failure: OnboardingFailure,
    model: OnboardingUiModel,
    onEvent: (OnboardingUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().settingsCardSurface().padding(LibraryEditorialTokens.StrokeWidth).padding(T.CardPadding).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(T.ActionGap)) {
        Text(stringResource(R.string.library_error_title, failure.code), color = T.Error,
            fontFamily = EditorialRobotoMono, fontSize = T.DetailSize, lineHeight = T.DetailHeight)
        Text(failure.message, color = AudiophileOnSurfaceVariant, fontSize = T.DetailSize, lineHeight = T.DetailHeight)
        if (failure.canRetry) {
            PillButton(stringResource(R.string.onboarding_retry_action), { onEvent(OnboardingUiEvent.RetryFolder) },
                PillButtonStyle.OUTLINED, Modifier.fillMaxWidth(), centered = true)
        }
        OnboardingReportAction(model, onEvent, outlined = true)
    }
}

@Preview(widthDp = 358, showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun FolderFailureCardPreview() = OnboardingFolderFailureCard(
    OnboardingFailure(LibraryResourceError.FOLDER_SAVE_FAILED, "Unable to save folder."), OnboardingUiModel(), {}
)
