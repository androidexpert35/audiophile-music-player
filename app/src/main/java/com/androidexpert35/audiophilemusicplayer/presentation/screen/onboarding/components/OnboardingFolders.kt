package com.androidexpert35.audiophilemusicplayer.presentation.screen.onboarding.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.library.MusicFolder
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.PillButton
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.PillButtonStyle
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.SectionHeader
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsLineIcons
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsRow
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsTileTint
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.settingsCardSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimary
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingState
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingUiModel
import com.androidexpert35.audiophilemusicplayer.presentation.screen.onboarding.components.OnboardingEditorialTokens as T

/** Shows the selected folder card and optional permission offer above a pinned Continue button. */
@Composable
internal fun OnboardingFolders(model: OnboardingUiModel, onEvent: (OnboardingUiEvent) -> Unit) {
    val density = LocalDensity.current
    val top = maxOf(T.FolderTop, with(density) { WindowInsets.statusBars.getTop(this).toDp() } + T.StatusGap)
    val bottom = maxOf(T.BottomInset, with(density) { WindowInsets.navigationBars.getBottom(this).toDp() } + T.NavigationGap)
    val listState = rememberLazyListState()
    val failure = (model.state as? OnboardingState.RequiresMusicFolder)?.failure
    Column(Modifier.fillMaxSize().padding(horizontal = T.PageInset).padding(bottom = bottom)) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(top = top, bottom = T.BodyGap),
            state = listState,
        ) {
            item {
                Text(
                    stringResource(R.string.onboarding_selected_folders_title),
                    modifier = Modifier.testTag("onboarding_headline").semantics { heading() },
                    fontSize = T.HeadlineSize, lineHeight = LibraryEditorialTokens.TitleLineHeight,
                    color = AudiophileOnSurface, fontWeight = FontWeight.ExtraBold, letterSpacing = T.HeadlineTracking,
                )
                Text(
                    stringResource(R.string.onboarding_selected_folders_message),
                    modifier = Modifier.padding(top = T.FolderSubtitleGap),
                    fontSize = T.BodySize, lineHeight = T.BodyHeight, color = AudiophileOnSurfaceVariant,
                )
            }
            if (failure != null) {
                item {
                    OnboardingFolderFailureCard(failure, model, onEvent, Modifier.padding(top = T.FolderCardGap))
                }
            }
            item {
                Column(Modifier.padding(top = T.FolderCardGap).settingsCardSurface().padding(LibraryEditorialTokens.StrokeWidth)) {
                    model.selectedFolders.forEachIndexed { index, folder ->
                        key(folder.id) {
                            SettingsRow(
                                SettingsLineIcons.Folder, SettingsTileTint.GOLD,
                                folder.displayPath.ifBlank { folder.storageLabel }, folder.storageLabel,
                                showDivider = index > 0,
                            )
                        }
                    }
                    SettingsRow(
                        SettingsLineIcons.Plus, SettingsTileTint.TEAL,
                        stringResource(R.string.onboarding_add_another_folder_action), "",
                        onClick = { onEvent(OnboardingUiEvent.AddMusicFolderTapped) },
                        showDivider = model.selectedFolders.isNotEmpty(),
                        showChevron = false, titleColor = AudiophilePrimary, hideEmptySubtitle = true,
                    )
                }
                Text(
                    stringResource(R.string.onboarding_folder_picker_hint),
                    modifier = Modifier.padding(top = T.BodyGap).padding(horizontal = T.CardPadding),
                    fontSize = T.HintSize, lineHeight = T.HintHeight, color = AudiophileOnSurfaceVariant,
                )
            }
            if (!model.audioPermissionGranted) {
                item {
                    SectionHeader(stringResource(R.string.onboarding_permission_section), Modifier.padding(top = T.FolderSectionGap))
                    OnboardingPermissionCard({ onEvent(OnboardingUiEvent.RequestPermissionTapped) }, Modifier.padding(top = T.BodyGap))
                }
            }
        }
        if (listState.canScrollForward) {
            HorizontalDivider(color = LibraryEditorialTokens.Hairline, thickness = LibraryEditorialTokens.StrokeWidth)
        }
        PillButton(stringResource(R.string.onboarding_continue_action),
            { onEvent(OnboardingUiEvent.ContinueWithSelectedFolders) },
            PillButtonStyle.PRIMARY, Modifier.fillMaxWidth().testTag("onboarding_continue"), large = true)
    }
}

@Preview(widthDp = 390, heightDp = 844, locale = "it")
@Composable
private fun FoldersContentPreview() = OnboardingFolders(
    OnboardingUiModel(OnboardingState.RequiresMusicFolder(), listOf(MusicFolder("1", "Music", "Memoria interna"))), {}
)
