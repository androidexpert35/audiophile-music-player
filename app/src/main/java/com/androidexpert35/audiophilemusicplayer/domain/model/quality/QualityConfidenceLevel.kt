package com.androidexpert35.audiophilemusicplayer.domain.model.quality

/**
 * The word shown instead of a percentage while the score is uncalibrated
 * (see [QualityConfidencePolicy]).
 */
enum class QualityConfidenceLevel {
    /** Score at or above [QualityThresholds.HIGH_CONFIDENCE_SCORE]: "Alta". */
    HIGH,

    /** Score at or above [QualityThresholds.MIN_CONFIDENT_SCORE]: "Media". */
    MEDIUM,

    /** Anything lower: "Bassa". */
    LOW
}
