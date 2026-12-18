package com.androidexpert35.audiophilemusicplayer.data.repository

import android.util.Log
import com.androidexpert35.audiophilemusicplayer.domain.model.common.LibraryResourceError

/** Writes support diagnostics without exception messages, content URIs or music metadata. */
internal object LibraryDiagnostics {
    const val TAG = "LibraryDiagnostics"

    fun record(error: LibraryResourceError, failure: Throwable? = null) {
        SessionDiagnostics.record(error)
        failure?.let(SessionDiagnostics::record)
        // Exception messages often contain the full document URI. Keep only the class
        // and code locations, which are sufficient to locate the failing operation.
        runCatching {
            Log.e(TAG, buildString {
                appendLine("Error: ${error.code}; reason=${error.name}")
                failure?.let {
                    appendLine(it.javaClass.name)
                    it.stackTrace.take(20).forEach { frame -> appendLine("at $frame") }
                }
            })
        }
    }

    /**
     * Records the one-line summary of a scan attempt in the session ring and logcat.
     *
     * One line per attempt, never per track, keeps the bounded session history useful.
     *
     * @param attempt Privacy-safe summary built by the index repository.
     */
    fun recordScanAttempt(attempt: LibraryScanAttempt) {
        SessionDiagnostics.record(attempt)
        runCatching { Log.i(TAG, attempt.toDiagnosticLine()) }
    }
}
