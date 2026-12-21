package com.androidexpert35.audiophilemusicplayer.domain.model.quality

/**
 * Why one track's analysis stopped without a result, so the sheet can pick its message.
 */
enum class QualityFailure {
    /** The file could not be opened or decoded (moved, deleted, unreadable). */
    UNREADABLE,

    /** Any other failure during the analysis. */
    ANALYSIS_FAILED
}
