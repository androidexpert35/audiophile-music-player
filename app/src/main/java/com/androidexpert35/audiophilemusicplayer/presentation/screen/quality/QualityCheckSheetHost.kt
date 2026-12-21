package com.androidexpert35.audiophilemusicplayer.presentation.screen.quality

import androidx.activity.compose.BackHandler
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
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityTarget

/** Key under which every menu shares the one quality ViewModel of the screen. */
internal const val QUALITY_CHECK_VIEW_MODEL_KEY = "quality-check"

/**
 * Opens the quality sheet of [target] in its own window. Showing the host binds the target,
 * which starts the analysis of whatever has no valid report; leaving it only stops following,
 * so closing the sheet never cancels a running analysis. For an album, tapping a row shows the
 * track sheet with a back arrow, and system Back returns to the album list before it closes the
 * sheet. The sheet applies `AppViewport` once inside its window, like the other Editorial sheets.
 *
 * @param target Track or album to check.
 * @param onDismiss Called when the sheet has closed.
 */
@Composable
internal fun QualityCheckSheetHost(target: QualityTarget, onDismiss: () -> Unit) {
    val viewModel: QualityCheckViewModel = hiltViewModel(key = QUALITY_CHECK_VIEW_MODEL_KEY)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(target) {
        viewModel.onEvent(
            when (target) {
                is QualityTarget.OfTrack -> QualityCheckUiEvent.BindTrack(target.track)
                is QualityTarget.OfAlbum -> QualityCheckUiEvent.BindAlbum(target)
            }
        )
    }
    DisposableEffect(target) { onDispose { viewModel.onEvent(QualityCheckUiEvent.Release) } }
    // Until the ViewModel has bound this target the sheet shows the neutral "analysing" frame,
    // never the state of the target opened before.
    val shown = state.data ?: QualityCheckUiModel()
    val bound = when (target) {
        is QualityTarget.OfTrack -> shown.album == null && shown.track?.id == target.track.id
        is QualityTarget.OfAlbum -> shown.album == target
    }
    val model = if (bound) shown else QualityCheckUiModel(tab = shown.tab, album = (target as? QualityTarget.OfAlbum))
    val drilled = model.album != null && model.track != null
    val artworkTrack: Track? = when (target) {
        is QualityTarget.OfTrack -> target.track
        is QualityTarget.OfAlbum -> target.tracks.firstOrNull()
    }
    EditorialContentSheet(onDismiss, "quality-check", artwork = artworkTrack?.let { rememberTrackArtworkData(it) }) { close ->
        BackHandler(enabled = drilled) { viewModel.onEvent(QualityCheckUiEvent.BackToAlbum) }
        val shownTrack = model.track
        if (model.album != null && shownTrack == null) {
            QualityAlbumSheetContent(model, viewModel::onEvent) { close {} }
        } else if (shownTrack != null) {
            QualityTrackSheetContent(
                shownTrack, model, viewModel::onEvent,
                onClose = { if (drilled) viewModel.onEvent(QualityCheckUiEvent.BackToAlbum) else close {} },
                showBack = drilled,
                onCancelled = { close {} }
            )
        } else if (target is QualityTarget.OfTrack) {
            QualityTrackSheetContent(target.track, model, viewModel::onEvent, { close {} })
        }
    }
}
