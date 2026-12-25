package com.androidexpert35.audiophilemusicplayer.presentation.screen.onboarding.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.common.LibraryResourceError
import com.androidexpert35.audiophilemusicplayer.domain.model.library.MusicFolder
import com.androidexpert35.audiophilemusicplayer.domain.model.library.MusicFolderStatus
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsLineIcons
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsRow
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsTileTint
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.settingsCardSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimary
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingFailure
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingState
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingUiModel
import com.androidexpert35.audiophilemusicplayer.presentation.screen.onboarding.components.OnboardingEditorialTokens as T

/** Whether a failed scan has saved folders to list, which switches the screen to its compact layout. */
internal fun OnboardingUiModel.showsScanFolders(): Boolean =
    state is OnboardingState.IndexingFailed && selectedFolders.isNotEmpty()

/**
 * Lists the saved folders under a scan failure so the user can remove the one that blocks it.
 *
 * Folders already known to be unreadable are marked. Every folder can be removed, because a read
 * failure does not say which one caused it.
 *
 * @param model Current onboarding model; its folders are listed in order.
 * @param onEvent Receives the remove and add actions.
 * @param modifier Optional [Modifier] for the root.
 */
@Composable
internal fun OnboardingScanFolders(
    model: OnboardingUiModel,
    onEvent: (OnboardingUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val canRetry = (model.state as? OnboardingState.IndexingFailed)?.canRetry == true
    Column(modifier) {
        Column(Modifier.settingsCardSurface().padding(LibraryEditorialTokens.StrokeWidth)) {
            model.selectedFolders.forEachIndexed { index, folder ->
                key(folder.id) {
                    ScanFolderRow(folder, showDivider = index > 0) {
                        onEvent(OnboardingUiEvent.RemoveFolderTapped(folder.id))
                    }
                }
            }
            // Without a retry the pinned button already offers another folder.
            if (canRetry) {
                SettingsRow(
                    SettingsLineIcons.Plus, SettingsTileTint.TEAL,
                    stringResource(R.string.onboarding_add_another_folder_action), "",
                    onClick = { onEvent(OnboardingUiEvent.AddMusicFolderTapped) },
                    showDivider = true, showChevron = false,
                    titleColor = AudiophilePrimary, hideEmptySubtitle = true,
                )
            }
        }
        Text(
            stringResource(R.string.onboarding_remove_folder_hint),
            modifier = Modifier.padding(top = T.ActionGap, bottom = T.BodyGap).padding(horizontal = T.CardPadding),
            fontSize = T.HintSize, lineHeight = T.HintHeight, color = AudiophileOnSurfaceVariant,
        )
    }
}

@Composable
private fun ScanFolderRow(folder: MusicFolder, showDivider: Boolean, onRemove: () -> Unit) {
    val name = folder.displayPath.ifBlank { folder.storageLabel }
    val problem = when (folder.status) {
        MusicFolderStatus.AVAILABLE -> null
        MusicFolderStatus.STORAGE_UNAVAILABLE -> R.string.onboarding_folder_unavailable
        MusicFolderStatus.NEEDS_REAUTHORIZATION -> R.string.onboarding_folder_access_lost
    }
    val ink = if (problem != null) T.Error else AudiophileOnSurfaceVariant
    SettingsRow(
        icon = SettingsLineIcons.Folder,
        tint = if (problem != null) SettingsTileTint.CORAL else SettingsTileTint.GOLD,
        title = name,
        subtitle = problem?.let { stringResource(it, folder.storageLabel) } ?: folder.storageLabel,
        showDivider = showDivider,
        subtitleColor = ink,
        // The problem must stay readable with large text, not only as a colour.
        subtitleMaxLines = if (problem != null) 2 else 1,
        trailing = { RemoveAction(name, ink, onRemove) },
    )
}

@Composable
private fun RemoveAction(folderName: String, ink: Color, onRemove: () -> Unit) {
    val description = stringResource(R.string.cd_onboarding_remove_folder, folderName)
    Box(
        Modifier
            .heightIn(min = T.TextActionHeight)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onRemove)
            .semantics { contentDescription = description }
            .padding(horizontal = T.HintHorizontalInset),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(R.string.onboarding_remove_folder_action),
            color = ink, fontSize = T.TextActionSize, fontWeight = FontWeight.SemiBold, maxLines = 1,
        )
    }
}

@Preview(widthDp = 358, locale = "it", showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun ScanFoldersPreview() = OnboardingScanFolders(
    OnboardingUiModel(
        OnboardingState.IndexingFailed(OnboardingFailure(LibraryResourceError.STORAGE_UNAVAILABLE, "")),
        listOf(
            MusicFolder("internal", "Music", "Memoria interna"),
            MusicFolder("sd", "FLAC/Hi-Res", "Scheda SD", MusicFolderStatus.STORAGE_UNAVAILABLE),
        ),
    ),
    onEvent = {},
)
