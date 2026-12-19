package com.androidexpert35.audiophilemusicplayer.presentation.screen.settings

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.LocalShellBottomPadding
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryEmptyState
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.PillButton
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.PillButtonStyle
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.MusicFolderRow
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsGroup
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsSubPage
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.settings.LibraryFoldersSettingsUiEffect
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.settings.LibraryFoldersSettingsUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.settings.LibraryFoldersSettingsUiModel
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.settings.LibraryFoldersSettingsViewModel
import com.tony.coreui.presentation.components.basescreen.AppBaseScreen
import com.tony.coreui.presentation.components.basescreen.BaseLoadingType

/**
 * Library Folders settings sub-screen.
 *
 * @param viewModel Hilt-provided ViewModel.
 */
@Composable
fun LibraryFoldersSettingsScreen(viewModel: LibraryFoldersSettingsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        viewModel.onEvent(LibraryFoldersSettingsUiEvent.MusicFolderPicked(treeUri?.toString()))
    }

    LaunchedEffect(Unit) {
        viewModel.uiEffect.collect { effect ->
            when (effect) {
                is LibraryFoldersSettingsUiEffect.ToggleError ->
                    snackbarHostState.showSnackbar(effect.message)

                is LibraryFoldersSettingsUiEffect.ShowMessage ->
                    snackbarHostState.showSnackbar(effect.message)

                // No initial URI: the chooser opens where the user last browsed, which
                // beats a hardcoded Music/ root for anyone keeping albums elsewhere.
                LibraryFoldersSettingsUiEffect.PickMusicFolder -> try {
                    folderPickerLauncher.launch(null)
                } catch (_: ActivityNotFoundException) {
                    // Some builds disable or strip the system documents UI.
                    viewModel.onEvent(LibraryFoldersSettingsUiEvent.MusicFolderPickerUnavailable)
                } catch (_: SecurityException) {
                    viewModel.onEvent(LibraryFoldersSettingsUiEvent.MusicFolderPickerUnavailable)
                }
            }
        }
    }

    AppBaseScreen(
        uiState = uiState,
        onErrorDialogDismiss = viewModel::dismissErrorPopup,
        loadingType = BaseLoadingType.NONE
    ) { model ->
        LibraryFoldersSettingsContent(
            model = model,
            snackbarHostState = snackbarHostState,
            onEvent = viewModel::onEvent,
        )
    }
}

/** Stateless content composable for the Library Folders settings sub-screen. */
@Composable
private fun LibraryFoldersSettingsContent(
    model: LibraryFoldersSettingsUiModel,
    snackbarHostState: SnackbarHostState,
    onEvent: (LibraryFoldersSettingsUiEvent) -> Unit,
) {
    SettingsSubPage(
        title = stringResource(R.string.settings_category_library_folders_title),
        caption = stringResource(R.string.settings_music_folders_description),
        onBack = { onEvent(LibraryFoldersSettingsUiEvent.NavigateBack) },
        snackbarHostState = snackbarHostState,
    ) {
        PillButton(
            text = stringResource(R.string.settings_music_folders_add_action),
            onClick = { onEvent(LibraryFoldersSettingsUiEvent.AddMusicFolderTapped) },
            style = PillButtonStyle.PRIMARY,
            leadingIcon = Icons.Outlined.CreateNewFolder,
            modifier = Modifier.padding(top = SettingsEditorialTokens.PathCardTopGap),
        )
        SettingsGroup(
            title = stringResource(R.string.settings_music_folders_title),
            contained = false,
        ) {
            if (model.musicFolders.isEmpty()) {
                LibraryEmptyState(
                    icon = Icons.Outlined.Folder,
                    title = stringResource(R.string.settings_music_folders_title),
                    message = stringResource(R.string.settings_music_folders_empty),
                    modifier = Modifier.padding(top = SettingsEditorialTokens.GroupTitleGap),
                )
            } else {
                // A handful of user-granted folders: a plain Column inside the page scroll.
                model.musicFolders.forEach { folder ->
                    key(folder.id) {
                        MusicFolderRow(
                            folder = folder,
                            onRemove = { onEvent(LibraryFoldersSettingsUiEvent.RemoveMusicFolder(folder.id)) },
                            onRetry = { onEvent(LibraryFoldersSettingsUiEvent.RetryMusicFolder(folder.id)) },
                            onSelectAgain = {
                                onEvent(LibraryFoldersSettingsUiEvent.SelectMusicFolderAgain(folder.id))
                            },
                            modifier = Modifier.padding(top = SettingsEditorialTokens.GroupTitleGap),
                        )
                    }
                }
            }
        }
    }
}
