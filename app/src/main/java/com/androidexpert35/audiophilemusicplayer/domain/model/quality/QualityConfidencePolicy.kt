package com.androidexpert35.audiophilemusicplayer.domain.model.quality

import kotlin.math.roundToInt

/**
 * How a report's score may be shown. The score is a deterministic heuristic, not a calibrated
 * probability, so until a calibration replaces the formula the UI shows a level word
 * ("Alta" / "Media" / "Bassa") and never a percentage.
 */
object QualityConfidencePolicy {

    /** `false` until the score is calibrated; then the UI may show [percent]. */
    const val SHOW_PERCENT: Boolean = false

    /**
     * @param score A report or album score, 0..1.
     * @return The level word to show for [score].
     */
    fun level(score: Float): QualityConfidenceLevel = when {
        score >= QualityThresholds.HIGH_CONFIDENCE_SCORE -> QualityConfidenceLevel.HIGH
        score >= QualityThresholds.MIN_CONFIDENT_SCORE -> QualityConfidenceLevel.MEDIUM
        else -> QualityConfidenceLevel.LOW
    }

    /**
     * @param score A report or album score, 0..1.
     * @return `round(score × 100)`, never above 99 and never below 0.
     */
    fun percent(score: Float): Int = (score * 100f).roundToInt().coerceIn(0, 99)
}
