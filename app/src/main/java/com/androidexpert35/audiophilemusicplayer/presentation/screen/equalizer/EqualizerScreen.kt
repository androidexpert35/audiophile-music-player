package com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqualizerUiEffect
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqualizerUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqualizerViewModel
import com.tony.coreui.presentation.components.basescreen.AppBaseScreen
import com.tony.coreui.presentation.components.basescreen.BaseLoadingType

// Some file providers report a ParametricEQ .txt as an unknown binary type.
private val TEXT_DOCUMENT_TYPES = arrayOf("text/*", "application/octet-stream")

/**
 * Parametric equalizer, full screen: the shell's mini player and tab bar are hidden on it.
 *
 * @param onBack Leaves the equalizer when it is shown above the player; `null` when it is a page,
 *   which leaves through navigation.
 * @param viewModel Hilt-provided ViewModel.
 */
@Composable
fun EqualizerScreen(
    onBack: (() -> Unit)? = null,
    viewModel: EqualizerViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val documentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        viewModel.onEvent(EqualizerUiEvent.DocumentPicked(uri?.toString()))
    }

    LaunchedEffect(viewModel) {
        viewModel.uiEffect.collect { effect ->
            when (effect) {
                is EqualizerUiEffect.Message -> snackbarHostState.showSnackbar(effect.text)
                EqualizerUiEffect.OpenDocumentPicker -> try {
                    documentPicker.launch(TEXT_DOCUMENT_TYPES)
                } catch (_: ActivityNotFoundException) {
                    viewModel.onEvent(EqualizerUiEvent.DocumentPicked(null))
                }
            }
        }
    }
    // A comparison must not keep playing the original once the screen is gone.
    DisposableEffect(viewModel) {
        onDispose { viewModel.onEvent(EqualizerUiEvent.ScreenClosed) }
    }

    AppBaseScreen(
        uiState = uiState,
        onErrorDialogDismiss = viewModel::dismissErrorPopup,
        loadingType = BaseLoadingType.NONE,
    ) { model ->
        EqualizerContent(
            model = model,
            onEvent = { event ->
                if (event == EqualizerUiEvent.NavigateBack && onBack != null) onBack() else viewModel.onEvent(event)
            },
            snackbarHostState = snackbarHostState,
        )
    }
}
