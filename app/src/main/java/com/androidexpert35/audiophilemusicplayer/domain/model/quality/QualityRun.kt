package com.androidexpert35.audiophilemusicplayer.domain.model.quality

/**
 * What the single background quality analysis is doing right now. One analysis runs at a time;
 * further requested tracks wait in [Running.queue].
 */
sealed interface QualityRun {

    /** Nothing is running or waiting. */
    data object Idle : QualityRun

    /**
     * A track is being analysed.
     *
     * @property trackId Track under analysis.
     * @property progress Fraction done, 0..1.
     * @property partial Snapshot of the spectrogram so far (a copy, safe to keep), or `null`
     *   before the first column completes.
     * @property queue Ids of the tracks waiting after this one, in order.
     */
    data class Running(
        val trackId: Long,
        val progress: Float,
        val partial: Spectrogram?,
        val queue: List<Long>
    ) : QualityRun

    /**
     * The analysis of [trackId] failed; the queue, if any, continues with the next track.
     *
     * @property trackId Track whose analysis failed.
     * @property reason Why it failed.
     */
    data class Failed(
        val trackId: Long,
        val reason: QualityFailure
    ) : QualityRun
}
