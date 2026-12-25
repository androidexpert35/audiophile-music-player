package com.androidexpert35.audiophilemusicplayer.presentation.screen.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.AudiophileEngineToggleCard
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.DspInfoDialog
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.HiResRemasterCard
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsGroup
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsSubPage
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SueEnhancerCard
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.settings.AudioEngineSettingsUiEffect
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.settings.AudioEngineSettingsUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.settings.AudioEngineSettingsUiModel
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.settings.AudioEngineSettingsViewModel
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqLimits
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqStatus
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.EqualizerEntryCard
import androidx.compose.ui.res.pluralStringResource
import com.tony.coreui.presentation.components.basescreen.AppBaseScreen
import com.tony.coreui.presentation.components.basescreen.BaseLoadingType

/**
 * Audio Engine &amp; DSP settings sub-screen.
 *
 * "Editorial" layout: glass Back button and title, then a Riproduzione section with the
 * bit-perfect engine toggle and an Effetti audio section with the Sonic Upscaling Enhancer and
 * Hi-Res Dynamic Remaster DSP stages, each a [SettingsToggleCard][com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsToggleCard]
 * with its live status. The mockup's SoX VHQ toggle is not shown: no SoX preference or use case
 * exists, and this redesign adds no data plumbing. All actions are emitted back through [AudioEngineSettingsUiEvent].
 *
 * @param viewModel Hilt-provided ViewModel.
 */
@Composable
fun AudioEngineSettingsScreen(viewModel: AudioEngineSettingsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var isLossyRestorerDialogVisible by rememberSaveable { mutableStateOf(false) }
    var isHiResRemasterDialogVisible by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.uiEffect.collect { effect ->
            when (effect) {
                is AudioEngineSettingsUiEffect.ToggleError ->
                    snackbarHostState.showSnackbar(effect.message)
            }
        }
    }

    AppBaseScreen(
        uiState = uiState,
        onErrorDialogDismiss = viewModel::dismissErrorPopup,
        loadingType = BaseLoadingType.NONE
    ) { model ->
        AudioEngineSettingsContent(
            model = model,
            snackbarHostState = snackbarHostState,
            isLossyRestorerDialogVisible = isLossyRestorerDialogVisible,
            isHiResRemasterDialogVisible = isHiResRemasterDialogVisible,
            onShowLossyRestorerInfo = { isLossyRestorerDialogVisible = true },
            onDismissLossyRestorerInfo = { isLossyRestorerDialogVisible = false },
            onShowHiResRemasterInfo = { isHiResRemasterDialogVisible = true },
            onDismissHiResRemasterInfo = { isHiResRemasterDialogVisible = false },
            onEvent = viewModel::onEvent,
        )
    }
}

/** Stateless content composable for the Audio Engine &amp; DSP settings sub-screen. */
@Composable
private fun AudioEngineSettingsContent(
    model: AudioEngineSettingsUiModel,
    snackbarHostState: SnackbarHostState,
    isLossyRestorerDialogVisible: Boolean,
    isHiResRemasterDialogVisible: Boolean,
    onShowLossyRestorerInfo: () -> Unit,
    onDismissLossyRestorerInfo: () -> Unit,
    onShowHiResRemasterInfo: () -> Unit,
    onDismissHiResRemasterInfo: () -> Unit,
    onEvent: (AudioEngineSettingsUiEvent) -> Unit,
) {
    SettingsSubPage(
        title = stringResource(R.string.settings_category_audio_engine_title),
        caption = stringResource(R.string.settings_audio_engine_caption),
        onBack = { onEvent(AudioEngineSettingsUiEvent.NavigateBack) },
        snackbarHostState = snackbarHostState,
    ) {
        SettingsGroup(
            title = stringResource(R.string.settings_audio_engine_playback_title),
            caption = stringResource(R.string.settings_audio_engine_playback_caption),
            contained = false,
        ) {
            AudiophileEngineToggleCard(
                enabled = model.audiophileEngineEnabled,
                inProgress = model.isAudiophileEngineSwitchInProgress,
                onToggle = { onEvent(AudioEngineSettingsUiEvent.SetAudiophileEngineEnabled(it)) },
                modifier = Modifier.padding(top = SettingsEditorialTokens.ToggleCardTopGap),
            )
        }

        SettingsGroup(
            title = stringResource(R.string.settings_section_smart_effects),
            caption = stringResource(R.string.settings_audio_engine_effects_caption),
            contained = false,
        ) {
            EqualizerEntryCard(
                enabled = model.equalizerEnabled,
                status = equalizerCardStatus(model),
                isLocked = model.isEqualizerLocked,
                onToggle = { onEvent(AudioEngineSettingsUiEvent.SetEqualizerEnabled(it)) },
                onOpen = { onEvent(AudioEngineSettingsUiEvent.OpenEqualizer) },
                modifier = Modifier.padding(top = SettingsEditorialTokens.ToggleCardTopGap),
            )
            SueEnhancerCard(
                enabled = model.sueEnabled,
                sueStatus = model.sueStatus,
                onInfoClick = onShowLossyRestorerInfo,
                onToggle = { onEvent(AudioEngineSettingsUiEvent.SetSueEnabled(it)) },
                modifier = Modifier.padding(top = SettingsEditorialTokens.ToggleCardTopGap),
            )
            HiResRemasterCard(
                enabled = model.hiResRemasterEnabled,
                isActive = model.sueStatus?.isHiResRemasterActive == true,
                onInfoClick = onShowHiResRemasterInfo,
                onToggle = { onEvent(AudioEngineSettingsUiEvent.SetHiResRemasterEnabled(it)) },
                modifier = Modifier.padding(top = SettingsEditorialTokens.ToggleCardTopGap),
            )
        }
    }

    if (isLossyRestorerDialogVisible) {
        DspInfoDialog(
            titleRes = R.string.editorial_lossy_restorer,
            bodyRes = R.string.dialog_lossy_restorer_body,
            onDismiss = onDismissLossyRestorerInfo,
        )
    }

    if (isHiResRemasterDialogVisible) {
        DspInfoDialog(
            titleRes = R.string.editorial_hires_remaster,
            bodyRes = R.string.dialog_hires_remaster_body,
            onDismiss = onDismissHiResRemasterInfo,
        )
    }
}

@Composable
private fun equalizerCardStatus(model: AudioEngineSettingsUiModel): String = when {
    model.isEqualizerLocked -> stringResource(R.string.equalizer_status_dsd)
    !model.equalizerEnabled -> stringResource(R.string.equalizer_status_off)
    model.equalizerStatus == EqStatus.UnsupportedByDac -> stringResource(R.string.equalizer_status_unsupported)
    else -> pluralStringResource(
        R.plurals.equalizer_status_bands,
        model.equalizerBandCount,
        model.equalizerBandCount,
        EqLimits.MAX_BANDS,
    )
}
