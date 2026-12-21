package com.androidexpert35.audiophilemusicplayer.domain.model.quality

/**
 * Measurements the native analyzer takes from one decoded file. The classifier also checks
 * [Spectrogram.average] for borderline CD bandwidths.
 *
 * Levels are dBFS where a full-scale sine reads 0 dB.
 *
 * @property sampleRateHz Decoded sample rate.
 * @property channels Decoded channel count.
 * @property declaredBits Bit depth the file declares (container / stream info).
 * @property effectiveBits Bits that actually carry signal: declared bits minus always-zero low bits.
 * @property durationSec Decoded duration in seconds.
 * @property bandwidthHz Highest frequency with content clearly above the noise floor.
 * @property cutoffSteepnessDb Level drop across [bandwidthHz] (higher = sharper low-pass).
 * @property holeRatio Fraction of frames (0..1) with a band dropout just below [bandwidthHz].
 * @property ultrasonicEnergyDb Energy above 22 050 Hz relative to the total; −200 when none or
 *   when the sample rate is 48 kHz or lower.
 * @property noiseFloorDb 10th percentile of the average spectrum above 1 kHz.
 * @property dynamicRange TT DR value, or `null` when it could not be measured.
 * @property clippedSamples Samples in runs of three or more at full scale.
 * @property analysedFrames FFT frames analysed.
 * @property meanLevelDb Mean RMS level over all frames.
 * @property isFloatSource Whether the decoder produced floating-point samples, which makes the
 *   bit-depth test uninformative.
 */
data class SpectralFeatures(
    val sampleRateHz: Int,
    val channels: Int,
    val declaredBits: Int,
    val effectiveBits: Int,
    val durationSec: Float,
    val bandwidthHz: Int,
    val cutoffSteepnessDb: Float,
    val holeRatio: Float,
    val ultrasonicEnergyDb: Float,
    val noiseFloorDb: Float,
    val dynamicRange: Int?,
    val clippedSamples: Long,
    val analysedFrames: Long,
    val meanLevelDb: Float,
    val isFloatSource: Boolean = false
)
