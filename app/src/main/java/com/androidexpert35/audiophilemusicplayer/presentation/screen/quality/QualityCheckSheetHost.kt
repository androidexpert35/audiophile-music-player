package com.androidexpert35.audiophilemusicplayer.presentation.screen.quality

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.EditorialContentSheet
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.rememberTrackArtworkData
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityCheckUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityCheckUiModel
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityCheckViewModel

/** Key under which every menu shares the one quality ViewModel of the screen. */
internal const val QUALITY_CHECK_VIEW_MODEL_KEY = "quality-check"

/**
 * Opens the quality sheet of [track] in its own window. Showing the host binds the track, which
 * starts the analysis when no valid report is stored; leaving it only stops following the track,
 * so closing the sheet never cancels a running analysis. The sheet applies `AppViewport` once
 * inside its window, like the other Editorial sheets.
 *
 * @param track Track to check.
 * @param onDismiss Called when the sheet has closed.
 */
@Composable
internal fun QualityCheckSheetHost(track: Track, onDismiss: () -> Unit) {
    val viewModel: QualityCheckViewModel = hiltViewModel(key = QUALITY_CHECK_VIEW_MODEL_KEY)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(track.id) { viewModel.onEvent(QualityCheckUiEvent.BindTrack(track)) }
    DisposableEffect(track.id) { onDispose { viewModel.onEvent(QualityCheckUiEvent.Release) } }
    // Until the ViewModel has bound this track the sheet shows the neutral "analysing" frame,
    // never the state of the track opened before.
    val shown = state.data
    val model = if (shown?.track?.id == track.id) shown else QualityCheckUiModel(tab = shown?.tab ?: QualityCheckUiModel().tab)
    EditorialContentSheet(onDismiss, "quality-check", artwork = rememberTrackArtworkData(track)) { close ->
        QualityTrackSheetContent(track, model, viewModel::onEvent) { close {} }
    }
}
