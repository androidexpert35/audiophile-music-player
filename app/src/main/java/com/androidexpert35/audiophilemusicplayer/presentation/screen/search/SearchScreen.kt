package com.androidexpert35.audiophilemusicplayer.presentation.screen.search

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.LocalShellBottomPadding
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryViewport
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.search.SearchUiEffect
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.search.SearchUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.search.SearchUiModel
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.search.SearchViewModel
import com.tony.coreui.presentation.components.basescreen.AppBaseScreen
import com.tony.coreui.presentation.components.basescreen.BaseLoadingType

/**
 * Search tab: finds artists, albums and tracks of the local library, and offers the items opened
 * recently and the genres while the field is empty.
 *
 * @param viewModel Search state holder provided by Hilt.
 */
@Composable
fun SearchScreen(viewModel: SearchViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.uiEffect.collect { effect ->
            when (effect) {
                is SearchUiEffect.PlaybackError -> snackbarHostState.showSnackbar(effect.message)
            }
        }
    }

    AppBaseScreen(
        uiState = uiState,
        onErrorDialogDismiss = viewModel::dismissErrorPopup,
        // The search screen loads silently in the background — avoid a fullscreen spinner
        // for data that arrives within milliseconds from the Room cache.
        loadingType = BaseLoadingType.NONE,
        containerColor = AudiophileBlack
    ) { model ->
        SearchContent(
            model = model,
            snackbarHostState = snackbarHostState,
            onEvent = viewModel::onEvent
        )
    }
}

/**
 * Places the page in the 390 dp frame; the snackbar and the status bar inset stay in system dp.
 *
 * @param model Current immutable search UI state.
 * @param snackbarHostState Host for transient playback error messages.
 * @param onEvent Callback routing user intents back to the ViewModel.
 */
@Composable
internal fun SearchContent(
    model: SearchUiModel,
    snackbarHostState: SnackbarHostState,
    onEvent: (SearchUiEvent) -> Unit
) {
    val shellBottomPadding = LocalShellBottomPadding.current
    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = shellBottomPadding)
            )
        }
    ) { innerPadding ->
        LibraryViewport(
            shellBottomPadding = shellBottomPadding,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
        ) { scaledShellBottomPadding ->
            SearchPage(
                model = model,
                shellBottomPadding = scaledShellBottomPadding,
                onEvent = onEvent
            )
        }
    }
}
