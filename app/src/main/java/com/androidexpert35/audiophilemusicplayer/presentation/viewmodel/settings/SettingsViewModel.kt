package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.settings

import androidx.lifecycle.viewModelScope
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.common.toUserMessage
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObserveAudiophileEngineEnabledUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObserveClearQueueOnExitUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObserveLibraryDisplayPreferencesUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObserveMusicFoldersUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObserveUsbAudioStatusUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.SetAudiophileEngineEnabledUseCase
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryContentType
import com.tony.coreui.data.strings.StringResolver
import com.tony.coreui.domain.resource.Resource
import com.tony.coreui.presentation.error.UiErrorMapper
import com.tony.coreui.presentation.navigation.NavigationManager
import com.tony.coreui.presentation.viewmodel.BaseViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel powering the Settings hub screen.
 *
 * Combines the live state behind each category row's status subtitle and the "Percorso audio"
 * card. Its only control is the audiophile engine switch, which calls
 * [SetAudiophileEngineEnabledUseCase] with the same guard, in-progress state and error fallback as
 * [AudioEngineSettingsViewModel]; every other control lives in the per-category sub-screens.
 *
 * @property observeAudiophileEngineEnabledUseCase Source of truth for the Audio Engine card.
 * @property observeUsbAudioStatusUseCase Source of truth for the USB card.
 * @property observeMusicFoldersUseCase Source of truth for the Library Folders card.
 * @property observeLibraryDisplayPreferencesUseCase Source of truth for the Library
 *   Sections card's visible-section count.
 * @property observeClearQueueOnExitUseCase Source of truth for the Playback Behavior card.
 * @property setAudiophileEngineEnabledUseCase Writes the audiophile engine preference.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    observeAudiophileEngineEnabledUseCase: ObserveAudiophileEngineEnabledUseCase,
    observeUsbAudioStatusUseCase: ObserveUsbAudioStatusUseCase,
    observeMusicFoldersUseCase: ObserveMusicFoldersUseCase,
    observeLibraryDisplayPreferencesUseCase: ObserveLibraryDisplayPreferencesUseCase,
    observeClearQueueOnExitUseCase: ObserveClearQueueOnExitUseCase,
    private val setAudiophileEngineEnabledUseCase: SetAudiophileEngineEnabledUseCase,
    navigationManager: NavigationManager,
    stringResolver: StringResolver,
    uiErrorMapper: UiErrorMapper
) : BaseViewModel<SettingsUiModel, SettingsUiEvent, SettingsUiEffect>(
    navigationManager = navigationManager,
    stringResolver = stringResolver,
    uiErrorMapper = uiErrorMapper
) {

    init {
        setSuccessState(SettingsUiModel())
        combine(
            observeAudiophileEngineEnabledUseCase(),
            observeUsbAudioStatusUseCase(),
            observeMusicFoldersUseCase(),
            observeLibraryDisplayPreferencesUseCase(),
            observeClearQueueOnExitUseCase(),
        ) { engineEnabled, usbStatus, musicFolders, libraryDisplayPreferences, clearQueueOnExit ->
            // Copy so a concurrent engine switch keeps its in-progress flag.
            (uiState.value.data ?: SettingsUiModel()).copy(
                audiophileEngineEnabled = engineEnabled,
                isUsbDacConnected = usbStatus.isDeviceConnected,
                isUsbDirectOutputReady = usbStatus.isDirectOutputReady,
                musicFolderCount = musicFolders.size,
                visibleLibrarySectionCount = LibraryContentType.orderableEntries.count { contentType ->
                    libraryDisplayPreferences.preferenceFor(contentType.name).isVisible
                },
                totalLibrarySectionCount = LibraryContentType.orderableEntries.size,
                clearQueueOnExit = clearQueueOnExit,
            )
        }
            .onEach { model -> setSuccessState(model) }
            .launchIn(viewModelScope)
    }

    override fun handleEvent(event: SettingsUiEvent) {
        when (event) {
            is SettingsUiEvent.OpenCategory -> navigateToRoute(event.category.route)
            is SettingsUiEvent.SetAudiophileEngineEnabled ->
                handleSetAudiophileEngineEnabled(event.enabled)
        }
    }

    /** Mirrors `AudioEngineSettingsViewModel.handleSetAudiophileEngineEnabled`. */
    private fun handleSetAudiophileEngineEnabled(enabled: Boolean) {
        val currentModel = uiState.value.data ?: SettingsUiModel()
        if (currentModel.isAudiophileEngineSwitchInProgress ||
            currentModel.audiophileEngineEnabled == enabled
        ) {
            return
        }

        viewModelScope.launch {
            setSuccessState(currentModel.copy(isAudiophileEngineSwitchInProgress = true))

            when (val result = setAudiophileEngineEnabledUseCase(enabled)) {
                is Resource.Success -> {
                    setSuccessState(
                        (uiState.value.data ?: currentModel).copy(
                            audiophileEngineEnabled = enabled,
                            isAudiophileEngineSwitchInProgress = false,
                        )
                    )
                }

                is Resource.Error -> {
                    setSuccessState(
                        (uiState.value.data ?: currentModel).copy(
                            isAudiophileEngineSwitchInProgress = false,
                        )
                    )
                    emitEffect(
                        SettingsUiEffect.ToggleError(
                            result.data?.toUserMessage()
                                ?: resolveString(R.string.settings_audiophile_toggle_error_fallback)
                        )
                    )
                }
            }
        }
    }
}
