package com.androidexpert35.audiophilemusicplayer.domain.model.quality

/**
 * The stored outcome of a quality check for one track.
 *
 * Whether a report still applies to the file on disk (same uri, size, duration and
 * [QualityAnalyzerVersion.CURRENT]) is decided in Data; Domain only ever sees valid reports.
 *
 * @property trackId Library id of the analysed track.
 * @property verdict The conclusion.
 * @property score Uncalibrated confidence in [verdict], 0..0.99 (see [QualityConfidencePolicy]).
 * @property sourceGuess Estimated lossy encoding, only for [QualityVerdict.LIKELY_LOSSY].
 * @property features The measurements the verdict was derived from.
 * @property evidence The observations shown under "Perché", in display order.
 * @property analyzedAtMs Wall-clock time of the analysis, epoch milliseconds.
 * @property analyzerVersion [QualityAnalyzerVersion.CURRENT] at analysis time.
 */
data class QualityReport(
    val trackId: Long,
    val verdict: QualityVerdict,
    val score: Float,
    val sourceGuess: LossySourceGuess?,
    val features: SpectralFeatures,
    val evidence: List<QualityEvidence>,
    val analyzedAtMs: Long,
    val analyzerVersion: Int
)
