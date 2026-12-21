package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality

import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityFailure
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityReport
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.Spectrogram

/**
 * Where the quality check of the bound track stands, so the sheet can show the live analysis,
 * the stored verdict or the reason an analysis did not complete.
 */
sealed interface QualityTrackPhase {

    /**
     * The track is running or waiting for its turn.
     *
     * @property progress Fraction done, 0..1; 0 while it waits.
     * @property partial Spectrogram snapshot computed so far, or `null` before the first column.
     */
    data class Analysing(val progress: Float = 0f, val partial: Spectrogram? = null) : QualityTrackPhase

    /**
     * A valid verdict is stored for the track.
     *
     * @property report The stored report.
     */
    data class Result(val report: QualityReport) : QualityTrackPhase

    /**
     * The analysis did not complete; nothing was cached.
     *
     * @property reason Why it failed.
     */
    data class Failed(val reason: QualityFailure) : QualityTrackPhase
}
