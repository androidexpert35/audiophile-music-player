package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library

import com.androidexpert35.audiophilemusicplayer.domain.model.common.LibraryResourceError

/**
 * Bounded retry for background library scans.
 *
 * A removable volume that has just been inserted can report itself mounted a moment before
 * its files are listable, so a scan that found the storage unavailable is repeated after
 * 1, 2 and 4 seconds and then given up until the next trigger. Failures that repeating
 * cannot fix — a revoked folder grant, a denied permission, an unreadable folder — are never
 * retried automatically: the user resolves them from Settings.
 */
internal object LibraryScanRetryPolicy {

    /** Delays before each extra attempt, in milliseconds. */
    val delaysMs: List<Long> = listOf(1_000L, 2_000L, 4_000L)

    /** Whether [failure] may clear up by itself shortly after a volume change. */
    fun shouldRetry(failure: LibraryResourceError): Boolean =
        failure == LibraryResourceError.STORAGE_UNAVAILABLE
}
