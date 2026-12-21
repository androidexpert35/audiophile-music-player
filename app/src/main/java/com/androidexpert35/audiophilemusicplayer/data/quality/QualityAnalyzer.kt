package com.androidexpert35.audiophilemusicplayer.data.quality

/**
 * Opens quality-analysis sessions on audio files.
 *
 * The seam between the [QualityAnalysisCoordinator] and the native analyzer, so the queue logic can
 * be tested with a fake. Implementations are blocking and bound to the dedicated quality-analysis
 * thread: [open] and every call on the returned session must run there.
 */
interface QualityAnalyzer {

    /**
     * Opens a private decoder session on the file behind [uri].
     *
     * @param uri The track URI as indexed.
     * @return An open session the caller must close, or `null` when the file cannot be opened.
     */
    fun open(uri: String): QualityAnalysisSession?
}
