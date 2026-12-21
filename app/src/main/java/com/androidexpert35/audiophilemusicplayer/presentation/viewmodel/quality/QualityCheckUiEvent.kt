package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality

import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track

/**
 * User intents sent from the quality sheet to [QualityCheckViewModel].
 */
sealed interface QualityCheckUiEvent {

    /**
     * Opens the check of [track]: shows its stored result, or starts the analysis. Binding the
     * track that is already bound does nothing, so a double tap starts one analysis.
     */
    data class BindTrack(val track: Track) : QualityCheckUiEvent

    /** Stops following the bound track when the sheet closes. The analysis keeps running. */
    data object Release : QualityCheckUiEvent

    /** Switches the chart. */
    data class SelectTab(val tab: QualityTab) : QualityCheckUiEvent

    /** Opens or closes the evidence list. */
    data object ToggleWhy : QualityCheckUiEvent

    /** Cancels the running analysis; nothing is stored. */
    data object Cancel : QualityCheckUiEvent

    /** Tries again after a failure. */
    data object Retry : QualityCheckUiEvent

    /** Analyses again even though a valid report is stored ("Rianalizza"). */
    data object Reanalyze : QualityCheckUiEvent

    /**
     * Opens the check of an album: its verifiable tracks are queued unless they already have a
     * valid report. Binding the album that is already bound does nothing.
     */
    data class BindAlbum(val album: QualityTarget.OfAlbum) : QualityCheckUiEvent

    /** Opens the track sheet of one album row. */
    data class OpenTrack(val track: Track) : QualityCheckUiEvent

    /** Returns from a track opened out of the album to the album list. */
    data object BackToAlbum : QualityCheckUiEvent

    /** Analyses the whole album again even though valid reports are stored ("Rianalizza album"). */
    data object ReanalyzeAlbum : QualityCheckUiEvent
}
