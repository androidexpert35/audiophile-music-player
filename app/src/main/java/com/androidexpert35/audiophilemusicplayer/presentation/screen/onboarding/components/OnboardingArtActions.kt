package com.androidexpert35.audiophilemusicplayer.presentation.screen.onboarding.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.PillButton
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.PillButtonStyle
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsLineIcons
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsRow
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsTileTint
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.settingsCardSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingScreenKind
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingState
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingUiModel
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.screenKind
import com.androidexpert35.audiophilemusicplayer.presentation.screen.onboarding.components.OnboardingEditorialTokens as T

/** Provides the pinned actions and current-file status for the art-led onboarding screens. */
@Composable
internal fun OnboardingArtActions(model: OnboardingUiModel, onEvent: (OnboardingUiEvent) -> Unit) {
    when (model.screenKind()) {
        OnboardingScreenKind.Welcome -> {
            // Column scope supplies the reference 10 dp between actions.
            if ((model.state as? OnboardingState.RequiresMusicFolder)?.hasFailedAttempt == true) {
                Text(
                    stringResource(R.string.onboarding_folder_required),
                    modifier = Modifier.fillMaxWidth().padding(bottom = T.HintTopInset),
                    color = T.Error, fontSize = T.DetailSize, lineHeight = T.DetailHeight,
                    textAlign = TextAlign.Center,
                )
            }
            PillButton(
                stringResource(R.string.onboarding_folder_action),
                { onEvent(OnboardingUiEvent.AddMusicFolderTapped) },
                PillButtonStyle.PRIMARY, Modifier.fillMaxWidth(),
                leadingIcon = SettingsLineIcons.Folder, large = true,
            )
            Text(
                stringResource(R.string.onboarding_folder_picker_hint),
                modifier = Modifier.fillMaxWidth().padding(horizontal = T.HintHorizontalInset).padding(top = T.HintTopInset),
                color = AudiophileOnSurfaceVariant, fontSize = T.HintSize, lineHeight = T.HintHeight,
                textAlign = TextAlign.Center,
                style = LocalTextStyle.current.copy(lineBreak = LineBreak.Heading),
            )
        }
        OnboardingScreenKind.Scanning -> {
            val file = (model.state as OnboardingState.Scanning).currentFile
            SettingsRow(
                icon = SettingsLineIcons.Note, tint = SettingsTileTint.BLUE,
                title = file.substringAfterLast('/').ifBlank { stringResource(R.string.onboarding_scanning_preparing) },
                subtitle = file.substringBeforeLast('/', ""),
                modifier = Modifier.settingsCardSurface().padding(LibraryEditorialTokens.StrokeWidth),
                hideEmptySubtitle = true,
            )
        }
        OnboardingScreenKind.ScanFailed, OnboardingScreenKind.FolderFailed -> {
            val scanFailure = model.state as? OnboardingState.IndexingFailed
            val folderFailure = (model.state as? OnboardingState.RequiresMusicFolder)?.failure
            val canRetry = scanFailure?.canRetry ?: (folderFailure?.canRetry == true)
            if (canRetry) {
                PillButton(
                    stringResource(R.string.onboarding_retry_action),
                    { onEvent(if (scanFailure != null) OnboardingUiEvent.RetryIndexing else OnboardingUiEvent.RetryFolder) },
                    PillButtonStyle.PRIMARY, Modifier.fillMaxWidth(),
                    leadingIcon = SettingsLineIcons.Retry, large = true,
                )
            }
            // The folder list carries its own "add" row; the button stays when it is the only way on.
            if (!canRetry || !model.showsScanFolders()) PillButton(
                stringResource(if (scanFailure != null) R.string.onboarding_choose_another_folder else R.string.onboarding_folder_action),
                { onEvent(OnboardingUiEvent.AddMusicFolderTapped) },
                if (canRetry) PillButtonStyle.OUTLINED else PillButtonStyle.PRIMARY,
                Modifier.fillMaxWidth(), leadingIcon = SettingsLineIcons.Folder, large = true,
            )
            OnboardingReportAction(model, onEvent)
        }
        else -> Unit
    }
}

@Preview(widthDp = 358, locale = "it", showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun ArtActionsPreview() {
    Column { OnboardingArtActions(OnboardingUiModel(OnboardingState.RequiresMusicFolder())) {} }
}
