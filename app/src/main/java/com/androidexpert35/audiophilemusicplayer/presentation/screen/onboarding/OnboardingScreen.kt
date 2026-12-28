package com.androidexpert35.audiophilemusicplayer.presentation.screen.onboarding

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.withResumed
import com.androidexpert35.audiophilemusicplayer.presentation.screen.onboarding.components.OnboardingEditorialContent
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsViewport
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingUiEffect
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingViewModel
import com.tony.coreui.presentation.components.basescreen.AppBaseScreen

/**
 * Entry point for the initial onboarding and media-indexing flow.
 *
 * @param onNavigateToHome Callback invoked once indexing completes and the app should enter the home flow.
 * @param viewModel Hilt-provided onboarding ViewModel instance.
 */
@Composable
fun OnboardingScreen(
    onNavigateToHome: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val requiredPermission = rememberRequiredMediaPermission()
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onEvent(OnboardingUiEvent.PermissionResult(granted))
    }
    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        viewModel.onEvent(OnboardingUiEvent.MusicFolderPicked(treeUri?.toString()))
    }

    // The scan often ends while the listener is in another app. CoreUI drops a navigation request
    // that waits more than 30 s for the host to resume, which would strand them on this page, so
    // the request is kept here, across activity recreation too, and sent only once resumed.
    var homeRequested by rememberSaveable { mutableStateOf(false) }
    val currentOnNavigateToHome by rememberUpdatedState(onNavigateToHome)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(homeRequested, lifecycle) {
        if (homeRequested) lifecycle.withResumed { currentOnNavigateToHome() }
    }

    LaunchedEffect(requiredPermission) {
        val isGranted = ContextCompat.checkSelfPermission(
            context,
            requiredPermission
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.onEvent(OnboardingUiEvent.Initialize(hasMediaPermission = isGranted))
    }

    LaunchedEffect(Unit) {
        viewModel.uiEffect.collect { effect ->
            when (effect) {
                OnboardingUiEffect.RequestPermission -> permissionLauncher.launch(requiredPermission)
                // No initial URI is supplied: the chooser then opens at the device's own
                // last-used location, which is where an audiophile's music folder is far
                // more likely to be than at a hardcoded Music/ root.
                OnboardingUiEffect.PickMusicFolder -> try {
                    folderPickerLauncher.launch(null)
                } catch (_: ActivityNotFoundException) {
                    // Some builds disable or strip the system documents UI.
                    viewModel.onEvent(OnboardingUiEvent.MusicFolderPickerUnavailable)
                } catch (_: SecurityException) {
                    viewModel.onEvent(OnboardingUiEvent.MusicFolderPickerUnavailable)
                }
                OnboardingUiEffect.NavigateToHome -> homeRequested = true
            }
        }
    }

    SettingsViewport(Modifier.fillMaxSize()) {
        AppBaseScreen(uiState = uiState, onErrorDialogDismiss = viewModel::dismissErrorPopup) { model ->
            OnboardingEditorialContent(model, viewModel::onEvent)
        }
    }
}

/**
 * Resolves the optional runtime permission that lets scans reuse MediaStore tags. The library
 * itself is built and played through the granted folders, so a denial never blocks onboarding.
 *
 * Android 13+ uses `READ_MEDIA_AUDIO`, while older platform versions fall back to
 * `READ_EXTERNAL_STORAGE` for backward compatibility.
 *
 * @return Manifest permission string to request.
 */
@Composable
private fun rememberRequiredMediaPermission(): String = remember {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
}

