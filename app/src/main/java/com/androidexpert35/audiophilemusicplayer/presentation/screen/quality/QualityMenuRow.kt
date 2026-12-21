package com.androidexpert35.audiophilemusicplayer.presentation.screen.quality

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEligibility
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityCheckViewModel
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityRowState

/**
 * What the "Verifica qualità" menu row shows under its label, and how it is drawn.
 *
 * @property subtitle Hint, "verdict · level" or "Analisi in corso · NN%".
 * @property color Colour of [subtitle]: the verdict colour once a result exists.
 * @property weight SemiBold for a stored verdict, regular otherwise.
 */
internal data class QualityMenuRowStyle(val subtitle: String, val color: Color, val weight: FontWeight)

/** Resolves the subtitle and style of the menu row for a [state]. */
@Composable
internal fun qualityMenuRowStyle(state: QualityRowState): QualityMenuRowStyle = when (state) {
    QualityRowState.Hint ->
        QualityMenuRowStyle(stringResource(R.string.quality_check_hint), QualityCheckTokens.Text2, FontWeight.Normal)
    is QualityRowState.Verdict -> QualityMenuRowStyle(
        stringResource(
            R.string.quality_menu_row_verdict,
            QualityTextResolver.verdictTitle(state.verdict),
            QualityTextResolver.levelWord(state.score)
        ),
        QualityTextResolver.verdictColor(state.verdict),
        FontWeight.SemiBold
    )
    is QualityRowState.AlbumHint -> QualityMenuRowStyle(
        pluralStringResource(R.plurals.quality_album_hint, state.verifiable, state.verifiable),
        QualityCheckTokens.Text2, FontWeight.Normal
    )
    is QualityRowState.AlbumVerdict -> QualityMenuRowStyle(
        stringResource(
            R.string.quality_album_row_verdict,
            QualityTextResolver.verdictTitle(state.verdict), state.count, state.verifiable
        ),
        QualityTextResolver.verdictColor(state.verdict), FontWeight.SemiBold
    )
    is QualityRowState.Analysing -> QualityMenuRowStyle(
        stringResource(R.string.quality_menu_row_analysing, stringResource(R.string.quality_analyzing), state.percent),
        QualityCheckTokens.Text,
        FontWeight.Normal
    )
}

/**
 * Follows the stored verdict and the live progress of [track] for its menu row. Only the
 * menus that are open call it, so closed rows cost nothing.
 */
@Composable
internal fun rememberQualityMenuRowStyle(track: Track): QualityMenuRowStyle {
    val viewModel: QualityCheckViewModel = hiltViewModel(key = QUALITY_CHECK_VIEW_MODEL_KEY)
    val flow = remember(track.id, viewModel) { viewModel.observeRowState(track) }
    val state by flow.collectAsStateWithLifecycle(QualityRowState.Hint)
    return qualityMenuRowStyle(state)
}

/** Follows the stored verdict and the overall progress of an album's [tracks] for its menu row. */
@Composable
internal fun rememberQualityAlbumMenuRowStyle(tracks: List<Track>): QualityMenuRowStyle {
    val viewModel: QualityCheckViewModel = hiltViewModel(key = QUALITY_CHECK_VIEW_MODEL_KEY)
    val ids = tracks.map { it.id }
    val flow = remember(ids, viewModel) { viewModel.observeAlbumRowState(tracks) }
    val state by flow.collectAsStateWithLifecycle(QualityRowState.AlbumHint(tracks.count { QualityEligibility.isVerifiable(it) }))
    return qualityMenuRowStyle(state)
}
