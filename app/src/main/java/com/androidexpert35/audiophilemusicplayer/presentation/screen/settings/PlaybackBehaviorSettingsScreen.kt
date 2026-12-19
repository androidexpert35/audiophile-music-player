package com.androidexpert35.audiophilemusicplayer.presentation.screen.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsSubPage
import com.tony.coreui.presentation.components.basescreen.AppBaseScreen
import com.tony.coreui.presentation.components.basescreen.BaseLoadingType
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.QueueRetentionCard
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.settings.PlaybackBehaviorSettingsUiEffect
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.settings.PlaybackBehaviorSettingsUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.settings.PlaybackBehaviorSettingsUiModel
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.settings.PlaybackBehaviorSettingsViewModel

/**
 * Playback Behavior settings sub-screen.
 *
 * @param viewModel Hilt-provided ViewModel.
 */
@Composable
fun PlaybackBehaviorSettingsScreen(viewModel: PlaybackBehaviorSettingsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.uiEffect.collect { effect ->
            when (effect) {
                is PlaybackBehaviorSettingsUiEffect.ToggleError ->
                    snackbarHostState.showSnackbar(effect.message)
            }
        }
    }

    AppBaseScreen(
        uiState = uiState,
        onErrorDialogDismiss = viewModel::dismissErrorPopup,
        loadingType = BaseLoadingType.NONE
    ) { model ->
        PlaybackBehaviorSettingsContent(
            model = model,
            snackbarHostState = snackbarHostState,
            onEvent = viewModel::onEvent,
        )
    }
}

/** Stateless content composable for the Playback Behavior settings sub-screen. */
@Composable
private fun PlaybackBehaviorSettingsContent(
    model: PlaybackBehaviorSettingsUiModel,
    snackbarHostState: SnackbarHostState,
    onEvent: (PlaybackBehaviorSettingsUiEvent) -> Unit,
) {
    SettingsSubPage(
        title = stringResource(R.string.settings_category_playback_behavior_title),
        onBack = { onEvent(PlaybackBehaviorSettingsUiEvent.NavigateBack) },
        snackbarHostState = snackbarHostState,
    ) {
        QueueRetentionCard(
            enabled = model.clearQueueOnExit,
            onToggle = { onEvent(PlaybackBehaviorSettingsUiEvent.SetClearQueueOnExit(it)) },
            modifier = Modifier.padding(top = SettingsEditorialTokens.SectionTopGap),
        )
    }
}
