package com.androidexpert35.audiophilemusicplayer.data.quality

import android.os.Process
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import java.util.concurrent.Executors

/**
 * Owns the dedicated low-priority thread the quality analysis runs on (SPEC §6.4).
 *
 * The native analyzer binds CPU affinity to the thread that opens a session and decodes heavily, so
 * it must never share `Dispatchers.Default` / `IO` threads, and it must never compete with the
 * playback threads: the thread runs at [Process.THREAD_PRIORITY_BACKGROUND].
 */
internal object QualityAnalysisThread {

    private const val THREAD_NAME = "quality-analysis"

    /**
     * Creates the single-thread dispatcher. Call once; the Hilt provider is a singleton.
     *
     * @return A dispatcher backed by one daemon thread at background priority.
     */
    fun createDispatcher(): CoroutineDispatcher =
        Executors.newSingleThreadExecutor { task ->
            Thread(
                {
                    Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
                    task.run()
                },
                THREAD_NAME
            ).apply { isDaemon = true }
        }.asCoroutineDispatcher()
}
