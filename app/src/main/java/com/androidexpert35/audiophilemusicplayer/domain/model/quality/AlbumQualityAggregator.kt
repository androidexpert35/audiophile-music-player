package com.androidexpert35.audiophilemusicplayer.domain.model.quality

/**
 * Builds the album verdict from its tracks' reports. Pure and deterministic.
 *
 * Only reports of the album's verifiable tracks count. The album verdict is the most frequent
 * track verdict; a tie for first place, or a majority of [QualityVerdict.INCONCLUSIVE], gives
 * [QualityVerdict.INCONCLUSIVE]. The score is the mean score of the tracks that share the album
 * verdict; when no track has it (a tie between other verdicts) it is [QualityThresholds.INCONCLUSIVE_SCORE].
 */
object AlbumQualityAggregator {

    /**
     * @param reports Valid reports of the album's tracks (reports of other tracks are ignored).
     * @param verifiableTrackIds Ids of the album's verifiable tracks.
     * @param notVerifiable Number of album tracks that cannot be verified.
     * @return The summary, or `null` when no verifiable track has a report yet.
     */
    fun aggregate(
        reports: Collection<QualityReport>,
        verifiableTrackIds: Set<Long>,
        notVerifiable: Int
    ): AlbumQualitySummary? {
        val counted = reports
            .filter { it.trackId in verifiableTrackIds }
            .distinctBy { it.trackId }
        if (counted.isEmpty()) return null
        val counts = counted.groupingBy { it.verdict }.eachCount()
        val top = counts.values.max()
        val leaders = counts.filterValues { it == top }.keys
        val verdict = leaders.singleOrNull() ?: QualityVerdict.INCONCLUSIVE
        val majority = counted.filter { it.verdict == verdict }
        val score = if (majority.isEmpty()) {
            QualityThresholds.INCONCLUSIVE_SCORE
        } else {
            majority.map { it.score }.average().toFloat()
        }
        return AlbumQualitySummary(
            verdict = verdict,
            score = score,
            counts = counts,
            notVerifiable = notVerifiable,
            analysed = counted.size,
            verifiable = verifiableTrackIds.size
        )
    }
}
