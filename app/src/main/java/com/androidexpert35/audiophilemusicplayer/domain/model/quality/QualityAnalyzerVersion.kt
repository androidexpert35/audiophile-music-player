package com.androidexpert35.audiophilemusicplayer.domain.model.quality

/**
 * Version of the analysis pipeline (native measurements + classifier rules).
 *
 * Stored with every report; a report made by another version is treated as missing and redone.
 * Bump [CURRENT] whenever the classifier rules, thresholds or native measurements change.
 */
object QualityAnalyzerVersion {
    /** Version written into new reports. */
    const val CURRENT: Int = 1
}
