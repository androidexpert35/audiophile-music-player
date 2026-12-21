package com.androidexpert35.audiophilemusicplayer.data.quality

import android.content.Context
import com.androidexpert35.audiophilemusicplayer.data.playback.engine.audiophile.BitPerfectSourceHandle
import com.androidexpert35.audiophilemusicplayer.data.playback.engine.audiophile.resolveUriToSource
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.Spectrogram
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [QualityAnalyzer] over the native FFmpeg analyzer.
 *
 * Resolves the track URI to a readable source (a `/proc/self/fd` trampoline for `content://`
 * tracks), keeps that source open for the whole session and opens its own native decoder on it —
 * playback is never touched and no handle is shared with it. Must be called on the quality-analysis
 * thread only.
 */
@Singleton
class DefaultQualityAnalyzer @Inject constructor(
    @ApplicationContext private val context: Context
) : QualityAnalyzer {

    override fun open(uri: String): QualityAnalysisSession? {
        val source = try {
            resolveUriToSource(context, uri)
        } catch (_: Exception) {
            return null
        }
        val handle = try {
            NativeQualityAnalyzer.nativeOpen(source.path).also { opened ->
                // Drain the thread-local failure text; it can name the file, so it is never logged.
                if (opened == 0L) NativeQualityAnalyzer.nativeConsumeLastError()
            }
        } catch (_: Throwable) {
            // Library missing or failed to initialise: report it as unreadable, never leak the source.
            0L
        }
        if (handle == 0L) {
            source.close()
            return null
        }
        return NativeSession(handle, source)
    }

    private class NativeSession(
        private val handle: Long,
        private val source: BitPerfectSourceHandle
    ) : QualityAnalysisSession {

        private var closed = false

        override fun step(budgetMs: Int): Int = NativeQualityAnalyzer.nativeStep(handle, budgetMs)

        override fun snapshot(cells: ByteArray): Int = NativeQualityAnalyzer.nativeSnapshot(handle, cells)

        override fun result(): QualityAnalysisResult? {
            val vector = FloatArray(NativeQualityAnalyzer.FEATURE_COUNT)
            val cells = ByteArray(NativeQualityAnalyzer.CELL_COUNT)
            val average = ByteArray(Spectrogram.AVERAGE_POINTS)
            if (!NativeQualityAnalyzer.nativeResult(handle, vector, cells, average)) return null
            val features = NativeQualityAnalyzer.toSpectralFeatures(vector) ?: return null
            val spectrogram = Spectrogram(
                cells = cells,
                average = average,
                nyquistHz = features.sampleRateHz / 2,
                durationMs = (features.durationSec * 1000f).toLong()
            )
            return QualityAnalysisResult(features, spectrogram, vector[NativeQualityAnalyzer.SLOT_MIRROR_COHERENCE])
        }

        override fun close() {
            if (closed) return
            closed = true
            NativeQualityAnalyzer.nativeClose(handle)
            source.close()
        }
    }
}
