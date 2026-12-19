package com.androidexpert35.audiophilemusicplayer.presentation.screen.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.LocalShellBottomPadding
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsAudioPathCard
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsCategory
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsGroup
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsLineIcons
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsLinks
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsRow
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsTileTint
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.settings.SettingsUiEffect
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.settings.SettingsUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.settings.SettingsUiModel
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.settings.SettingsViewModel
import com.tony.coreui.presentation.components.basescreen.AppBaseScreen
import com.tony.coreui.presentation.components.basescreen.BaseLoadingType

/**
 * Settings root ("Editorial" design).
 *
 * An "Impostazioni" masthead, the "Percorso audio" card with the working Modalità audiofilo
 * switch, then the categories as grouped rows (Audio, Libreria, Riproduzione, App). Each category
 * row opens its own sub-screen (see
 * [AppRoutes.SettingsFlow][com.androidexpert35.audiophilemusicplayer.presentation.navigation.AppRoutes.SettingsFlow]);
 * the source-code and donation rows open their external links.
 *
 * @param viewModel Hilt-provided Settings hub ViewModel.
 */
@Composable
fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.uiEffect.collect { effect ->
            when (effect) {
                is SettingsUiEffect.ToggleError -> snackbarHostState.showSnackbar(effect.message)
            }
        }
    }

    AppBaseScreen(
        uiState = uiState,
        onErrorDialogDismiss = viewModel::dismissErrorPopup,
        loadingType = BaseLoadingType.NONE
    ) { model ->
        SettingsContent(
            model = model,
            snackbarHostState = snackbarHostState,
            onEvent = viewModel::onEvent,
        )
    }
}

/**
 * Stateless content composable for the Settings root.
 *
 * @param model Current immutable Settings hub UI snapshot.
 * @param snackbarHostState Host for the engine toggle error.
 * @param onEvent Callback emitting user intents to the ViewModel.
 */
@Composable
private fun SettingsContent(
    model: SettingsUiModel,
    snackbarHostState: SnackbarHostState,
    onEvent: (SettingsUiEvent) -> Unit,
) {
    val shellBottomPadding = LocalShellBottomPadding.current
    val uriHandler = LocalUriHandler.current
    val groups = listOf(
        R.string.settings_group_audio to listOf(SettingsCategory.AUDIO_ENGINE, SettingsCategory.USB),
        R.string.settings_group_library to
            listOf(SettingsCategory.LIBRARY_FOLDERS, SettingsCategory.LIBRARY_SECTIONS),
        R.string.settings_group_playback to listOf(SettingsCategory.PLAYBACK_BEHAVIOR),
        R.string.settings_group_app to listOf(SettingsCategory.ABOUT),
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(
                    start = LibraryEditorialTokens.PagePadding,
                    end = LibraryEditorialTokens.PagePadding,
                    top = SettingsEditorialTokens.PageTopPadding,
                    bottom = shellBottomPadding + LibraryEditorialTokens.PagePadding,
                ),
        ) {
            Text(
                text = stringResource(R.string.nav_settings),
                style = TextStyle(
                    fontSize = LibraryEditorialTokens.TitleSize,
                    lineHeight = LibraryEditorialTokens.TitleLineHeight,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = LibraryEditorialTokens.TitleLetterSpacing,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            SettingsAudioPathCard(
                audiophileEngineEnabled = model.audiophileEngineEnabled,
                isUsbDacConnected = model.isUsbDacConnected,
                isUsbDirectOutputReady = model.isUsbDirectOutputReady,
                inProgress = model.isAudiophileEngineSwitchInProgress,
                onToggle = { onEvent(SettingsUiEvent.SetAudiophileEngineEnabled(it)) },
                modifier = Modifier.padding(top = SettingsEditorialTokens.PathCardTopGap),
            )
            groups.forEach { (titleRes, categories) ->
                SettingsGroup(title = stringResource(titleRes)) {
                    categories.forEachIndexed { index, category ->
                        SettingsRow(
                            icon = category.icon,
                            tint = category.tint,
                            title = stringResource(category.titleRes),
                            subtitle = category.subtitle(model),
                            onClick = { onEvent(SettingsUiEvent.OpenCategory(category)) },
                            showDivider = index > 0,
                        )
                    }
                    // The App group also links out to the source code and the donation page.
                    if (SettingsCategory.ABOUT in categories) {
                        SettingsRow(
                            icon = SettingsLineIcons.Code,
                            tint = SettingsTileTint.GREY,
                            title = stringResource(R.string.settings_open_source_title),
                            subtitle = stringResource(R.string.settings_row_source_subtitle),
                            onClick = { uriHandler.openUri(SettingsLinks.REPOSITORY) },
                            showDivider = true,
                        )
                        SettingsRow(
                            icon = SettingsLineIcons.Coffee,
                            tint = SettingsTileTint.GOLD,
                            title = stringResource(R.string.settings_donation_title),
                            subtitle = stringResource(R.string.settings_row_donation_subtitle),
                            onClick = { uriHandler.openUri(SettingsLinks.DONATION) },
                            showDivider = true,
                        )
                    }
                }
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = shellBottomPadding),
        )
    }
}

/** Computes the live one-line status subtitle shown on this category's row. */
@Composable
private fun SettingsCategory.subtitle(model: SettingsUiModel): String = when (this) {
    SettingsCategory.AUDIO_ENGINE -> stringResource(
        if (model.audiophileEngineEnabled) {
            R.string.settings_category_audio_engine_subtitle_on
        } else {
            R.string.settings_category_audio_engine_subtitle_off
        }
    )

    SettingsCategory.USB -> stringResource(
        if (model.isUsbDacConnected) {
            R.string.settings_category_usb_subtitle_connected
        } else {
            R.string.settings_category_usb_subtitle_disconnected
        }
    )

    SettingsCategory.LIBRARY_FOLDERS -> if (model.musicFolderCount > 0) {
        pluralStringResource(
            R.plurals.settings_category_library_folders_subtitle,
            model.musicFolderCount,
            model.musicFolderCount,
        )
    } else {
        stringResource(R.string.settings_category_library_folders_subtitle_empty)
    }

    SettingsCategory.LIBRARY_SECTIONS -> stringResource(
        R.string.settings_category_library_sections_subtitle,
        model.visibleLibrarySectionCount,
        model.totalLibrarySectionCount,
    )

    SettingsCategory.PLAYBACK_BEHAVIOR -> stringResource(
        if (model.clearQueueOnExit) {
            R.string.settings_category_playback_behavior_subtitle_on
        } else {
            R.string.settings_category_playback_behavior_subtitle_off
        }
    )

    SettingsCategory.ABOUT -> stringResource(R.string.settings_category_about_subtitle)
}
