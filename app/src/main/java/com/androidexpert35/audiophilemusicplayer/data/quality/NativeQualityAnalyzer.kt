package com.androidexpert35.audiophilemusicplayer.data.quality

import android.util.Log
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.SpectralFeatures
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.Spectrogram
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Gives the Data layer access to the native quality analysis — the spectral,
 * bit-depth and dynamic-range measurements that decide whether a track's
 * declared quality is genuine — through the JNI contract of SPEC §6.2.
 *
 * Native side: `quality_bridge.cpp` (full build) / `ffmpeg_bridge_stub.cpp`
 * (stub build, where [nativeOpen] always returns `0` and
 * [nativeConsumeLastError] reports "FFmpeg not bundled"). Every analysis opens
 * its **own** FFmpeg decoder session and never shares a handle with playback;
 * DSD sources are rejected by [nativeOpen].
 *
 * ### Threading
 * A handle is single-owner and not thread-safe. `nativeOpen` binds the calling
 * thread's CPU affinity for decode load, so [nativeOpen] and [nativeStep] must
 * run on the dedicated low-priority quality-analysis thread (SPEC §6.4), never
 * on `Dispatchers.Default` / `IO` threads. Every entry point validates the
 * handle and never throws through JNI.
 *
 * ### Feature vector ([FEATURE_COUNT] floats, filled by [nativeResult])
 * 0 sampleRateHz · 1 channels · 2 declaredBits · 3 effectiveBits ·
 * 4 durationSec · 5 bandwidthHz · 6 cutoffSteepnessDb · 7 holeRatio ·
 * 8 ultrasonicEnergyDb (energy above 22 050 Hz relative to total, −200 when
 * none or sample rate ≤ 48 kHz) · 9 noiseFloorDb · 10 dynamicRange (−1 when
 * unknown) · 11 clippedSamples · 12 analysedFrames (PCM frames per channel) ·
 * 13 meanLevelDb · 14 isFloatSource (1 when the decoder delivered 32-bit float
 * samples, `android_pcm_encoding` 4, else 0) · 15 mirror coherence (0..1, only at 44.1 kHz).
 *
 * The vector is mapped to the Domain model here, by [toSpectralFeatures], so
 * the slot layout has a single Kotlin owner.
 */
internal object NativeQualityAnalyzer {

    private const val TAG = "QualityAnalyzer"

    /** Size of the feature vector passed to [nativeResult]. */
    const val FEATURE_COUNT = 16

    /** Size of the column-major spectrogram cell array ([Spectrogram.COLUMNS] × [Spectrogram.ROWS]). */
    const val CELL_COUNT = Spectrogram.COLUMNS * Spectrogram.ROWS

    /** [nativeStep] value meaning the whole file has been analysed. */
    const val PROGRESS_DONE = 1000

    private const val SLOT_SAMPLE_RATE = 0
    private const val SLOT_CHANNELS = 1
    private const val SLOT_DECLARED_BITS = 2
    private const val SLOT_EFFECTIVE_BITS = 3
    private const val SLOT_DURATION_SEC = 4
    private const val SLOT_BANDWIDTH_HZ = 5
    private const val SLOT_CUTOFF_STEEPNESS_DB = 6
    private const val SLOT_HOLE_RATIO = 7
    private const val SLOT_ULTRASONIC_ENERGY_DB = 8
    private const val SLOT_NOISE_FLOOR_DB = 9
    private const val SLOT_DYNAMIC_RANGE = 10
    private const val SLOT_CLIPPED_SAMPLES = 11
    private const val SLOT_ANALYSED_FRAMES = 12
    private const val SLOT_MEAN_LEVEL_DB = 13
    private const val SLOT_IS_FLOAT_SOURCE = 14

    /** Transient classifier input. Reports retain the finding rather than the raw phase data. */
    const val SLOT_MIRROR_COHERENCE = 15

    init {
        // Same order as FFmpegDecoder: libusb1.0 first (DT_NEEDED of
        // audiophile_native, not always resolved for APK-bundled names with a
        // dot), then the bridge itself. Both calls are no-ops when already loaded.
        runCatching { System.loadLibrary("usb1.0") }
            .onFailure { Log.w(TAG, "Could not pre-load libusb1.0.so: ${it.message}") }
        runCatching { System.loadLibrary("audiophile_native") }
            .onFailure { throwable ->
                Log.e(TAG, "Failed to load native library: audiophile_native", throwable)
                throw throwable
            }
    }

    /**
     * Maps the native feature vector to the Domain model.
     *
     * @param features The [FEATURE_COUNT]-slot vector filled by [nativeResult].
     * @return The features, or `null` when [features] is shorter than [FEATURE_COUNT].
     *   A negative dynamic range (unknown) becomes `null`.
     */
    fun toSpectralFeatures(features: FloatArray): SpectralFeatures? {
        if (features.size < FEATURE_COUNT) return null
        val dynamicRange = features[SLOT_DYNAMIC_RANGE]
        return SpectralFeatures(
            sampleRateHz = features[SLOT_SAMPLE_RATE].roundToInt(),
            channels = features[SLOT_CHANNELS].roundToInt(),
            declaredBits = features[SLOT_DECLARED_BITS].roundToInt(),
            effectiveBits = features[SLOT_EFFECTIVE_BITS].roundToInt(),
            durationSec = features[SLOT_DURATION_SEC],
            bandwidthHz = features[SLOT_BANDWIDTH_HZ].roundToInt(),
            cutoffSteepnessDb = features[SLOT_CUTOFF_STEEPNESS_DB],
            holeRatio = features[SLOT_HOLE_RATIO],
            ultrasonicEnergyDb = features[SLOT_ULTRASONIC_ENERGY_DB],
            noiseFloorDb = features[SLOT_NOISE_FLOOR_DB],
            dynamicRange = if (dynamicRange < 0f) null else dynamicRange.roundToInt(),
            clippedSamples = features[SLOT_CLIPPED_SAMPLES].roundToLong(),
            analysedFrames = features[SLOT_ANALYSED_FRAMES].roundToLong(),
            meanLevelDb = features[SLOT_MEAN_LEVEL_DB],
            isFloatSource = features[SLOT_IS_FLOAT_SOURCE] >= 0.5f,
        )
    }

    /**
     * Opens a private decoder session on [path] and prepares the analysis.
     *
     * @param path Absolute file path or `/proc/self/fd/<n>` trampoline path.
     * @return A handle, or `0` on failure (reason in [nativeConsumeLastError]).
     */
    @JvmStatic external fun nativeOpen(path: String): Long

    /** Returns and clears the last failure message of this thread ("" when none). */
    @JvmStatic external fun nativeConsumeLastError(): String

    /**
     * Decodes and analyses for about [budgetMs] milliseconds.
     *
     * @return Progress in permille (`0..1000`, [PROGRESS_DONE] = finished) or a
     *   negative value on error / invalid handle.
     */
    @JvmStatic external fun nativeStep(handle: Long, budgetMs: Int): Int

    /**
     * Copies the spectrogram columns completed so far into [cells]
     * ([CELL_COUNT] bytes, column-major, rows from 0 Hz up).
     *
     * @return Number of completed columns, or a negative value on error.
     */
    @JvmStatic external fun nativeSnapshot(handle: Long, cells: ByteArray): Int

    /**
     * Copies the final result once [nativeStep] returned [PROGRESS_DONE].
     *
     * @param features [FEATURE_COUNT] floats (layout in the class KDoc).
     * @param cells [CELL_COUNT] bytes, column-major.
     * @param average [Spectrogram.AVERAGE_POINTS] bytes.
     * @return `false` when the analysis is not finished, failed, or a buffer is too short.
     */
    @JvmStatic external fun nativeResult(
        handle: Long,
        features: FloatArray,
        cells: ByteArray,
        average: ByteArray,
    ): Boolean

    /** Releases the handle and its decoder session; unknown or `0` handles are ignored. */
    @JvmStatic external fun nativeClose(handle: Long)
}
