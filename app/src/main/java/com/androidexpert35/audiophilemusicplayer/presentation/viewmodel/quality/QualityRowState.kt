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

    /**
     * An album with nothing fully analysed yet.
     *
     * @property verifiable Lossless tracks of the album that can be analysed.
     */
    data class AlbumHint(val verifiable: Int) : QualityRowState

    /**
     * Every verifiable track of the album has a valid report.
     *
     * @property verdict Album verdict.
     * @property score Album confidence, 0..1.
     * @property count Tracks that carry the verdict.
     * @property verifiable Verifiable tracks of the album.
     */
    data class AlbumVerdict(val verdict: QualityVerdict, val score: Float, val count: Int, val verifiable: Int) : QualityRowState
}
