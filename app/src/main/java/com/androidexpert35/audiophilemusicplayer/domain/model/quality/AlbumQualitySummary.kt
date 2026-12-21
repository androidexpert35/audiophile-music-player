package com.androidexpert35.audiophilemusicplayer.domain.model.quality

/**
 * Album-level verdict built from the valid reports of the album's verifiable tracks.
 *
 * @property verdict Majority verdict ([QualityVerdict.INCONCLUSIVE] on a tie).
 * @property score Mean score of the majority tracks.
 * @property counts Analysed tracks per verdict (verdicts with no track are absent).
 * @property notVerifiable Album tracks the check cannot analyse (DSD, lossy).
 * @property analysed Verifiable tracks with a valid report.
 * @property verifiable Verifiable tracks in the album.
 */
data class AlbumQualitySummary(
    val verdict: QualityVerdict,
    val score: Float,
    val counts: Map<QualityVerdict, Int>,
    val notVerifiable: Int,
    val analysed: Int,
    val verifiable: Int
) {
    /** Tracks that share the album [verdict] ("N di M brani"). */
    val majorityCount: Int get() = counts[verdict] ?: 0

    /** Whether every verifiable track has a valid report. */
    val isComplete: Boolean get() = verifiable > 0 && analysed >= verifiable
}
