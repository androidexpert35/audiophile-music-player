package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality

import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityVerdict

/**
 * What the "Verifica qualità" menu row says about a track before its sheet is opened.
 */
sealed interface QualityRowState {

    /** No valid report yet: the row shows the generic hint. */
    data object Hint : QualityRowState

    /**
     * A valid report exists.
     *
     * @property verdict Verdict of the stored report.
     * @property score Confidence of the stored report, 0..1.
     */
    data class Verdict(val verdict: QualityVerdict, val score: Float) : QualityRowState

    /**
     * The track is being analysed or waits in the queue.
     *
     * @property percent Progress, 0..100.
     */
    data class Analysing(val percent: Int) : QualityRowState
}
