package com.androidexpert35.audiophilemusicplayer.data.scanner

/**
 * Conventional audio tracks of one scan plus the counters that explain how they were obtained.
 *
 * @property files Indexed tracks, every one carrying its document URI and identity.
 * @property mediaStoreMode How MediaStore was used.
 * @property mediaStoreFailureClass Exception class when MediaStore failed, else `null`.
 * @property mediaStoreMatched Documents whose tags came from a paired MediaStore row.
 * @property mediaStoreUnmatched MediaStore rows with no unique matching document, discarded
 *   (stale, ambiguous, hidden or outside the walked tree).
 * @property documentReads Documents whose tags were read from the file itself.
 * @property reusedFromIndex Unchanged documents whose stored tags were reused without opening them.
 * @property readFailures Documents that could not be opened or parsed.
 * @property excludedShort Documents at most 30 seconds long.
 * @property unknownDuration Documents whose duration could not be determined.
 */
data class HybridAudioScanResult(
    val files: List<ScannedAudioFile>,
    val mediaStoreMode: MediaStoreScanMode,
    val mediaStoreFailureClass: String? = null,
    val mediaStoreMatched: Int = 0,
    val mediaStoreUnmatched: Int = 0,
    val documentReads: Int = 0,
    val reusedFromIndex: Int = 0,
    val readFailures: Int = 0,
    val excludedShort: Int = 0,
    val unknownDuration: Int = 0,
)
