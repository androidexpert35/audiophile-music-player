package com.androidexpert35.audiophilemusicplayer.data.playback.usb

import com.androidexpert35.audiophilemusicplayer.di.ApplicationScope
import com.androidexpert35.audiophilemusicplayer.di.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Preserves a direct USB stutter timeline for the app's bug report.
 *
 * @property applicationScope Keeps a pending capture alive after playback stops.
 * @property ioDispatcher Runs diagnostic reads and report formatting off the main thread.
 */
@Singleton
class UsbTimingDiagnostics @Inject constructor(
    @param:ApplicationScope private val applicationScope: CoroutineScope,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    private val lock = Any()
    private var marker = 0L
    private var capture: String? = null
    private var pendingCapture: Job? = null

    /**
     * Marks a stutter and schedules the final capture after five seconds.
     * @return Whether a recent USB session accepted the marker.
     */
    internal suspend fun mark(): Boolean = withContext(ioDispatcher) {
        synchronized(lock) {
            val timestamp = if (libraryAvailable) {
                runCatching { nativeMark() }.getOrDefault(0L)
            } else {
                0L
            }
            if (timestamp == 0L) return@synchronized false
            pendingCapture?.cancel()
            marker = timestamp
            capture = null
            pendingCapture = applicationScope.launch(ioDispatcher) {
                delay(POST_MARK_CAPTURE_MS)
                synchronized(lock) {
                    if (marker == timestamp) capture = readReport(timestamp)
                }
            }
            true
        }
    }

    /**
     * Reads the current USB timeline on the report's background dispatcher.
     * @return The marked capture or latest USB session, if native history is available.
     */
    internal fun report(): String? = synchronized(lock) {
        capture ?: readReport(marker)
    }

    private fun readReport(timestamp: Long): String? =
        if (libraryAvailable) {
            runCatching { nativeSnapshot(timestamp) }.getOrNull()?.takeIf(String::isNotBlank)
        } else {
            null
        }

    private external fun nativeMark(): Long
    private external fun nativeSnapshot(markerUs: Long): String?

    private companion object {
        // A short margin lets the callback complete the final 100 ms bucket.
        const val POST_MARK_CAPTURE_MS = 5_100L
        val libraryAvailable by lazy {
            runCatching { System.loadLibrary("audiophile_native") }.isSuccess
        }
    }
}
