package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality

import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityFailure
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityReport

/**
 * State of one track in the album quality list.
 */
sealed interface QualityAlbumRowState {

    /**
     * A valid report exists; the row opens the track sheet.
     *
     * @property report Stored report.
     */
    data class Result(val report: QualityReport) : QualityAlbumRowState

    /**
     * The track is being analysed now.
     *
     * @property progress Fraction done, 0..1.
     */
    data class Running(val progress: Float) : QualityAlbumRowState

    /** The track waits for its turn. */
    data object Waiting : QualityAlbumRowState

    /**
     * The file cannot be checked (DSD, lossy).
     *
     * @property codecName Display name of its codec.
     */
    data class NotVerifiable(val codecName: String) : QualityAlbumRowState

    /**
     * The analysis did not complete; the row opens the track sheet in its error state.
     *
     * @property reason Why it failed.
     */
    data class Failed(val reason: QualityFailure) : QualityAlbumRowState
}
