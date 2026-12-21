package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality

import com.androidexpert35.audiophilemusicplayer.domain.model.quality.AlbumQualitySummary

/**
 * Where the check of the whole album stands.
 */
sealed interface QualityAlbumPhase {

    /**
     * Some verifiable tracks are running or waiting.
     *
     * @property current Track being analysed, 1-based.
     * @property total Verifiable tracks of the album.
     * @property progress Overall fraction done, 0..1.
     */
    data class Analysing(val current: Int = 1, val total: Int = 0, val progress: Float = 0f) : QualityAlbumPhase

    /**
     * Nothing is running or waiting.
     *
     * @property summary Album verdict, or `null` when no track produced a report.
     * @property analyzedAtMs Time of the latest report, 0 when there is none.
     */
    data class Result(val summary: AlbumQualitySummary?, val analyzedAtMs: Long) : QualityAlbumPhase
}
