package com.androidexpert35.audiophilemusicplayer.domain.model.quality

/**
 * Every constant the quality classifier and confidence policy decide with, in one place so a
 * future calibration changes numbers here only (and bumps [QualityAnalyzerVersion.CURRENT]).
 */
object QualityThresholds {
    /** Shorter tracks are [QualityVerdict.INCONCLUSIVE] ([QualityEvidenceCode.SHORT_TRACK]). */
    const val MIN_DURATION_SEC: Float = 10f

    /** Quieter tracks are [QualityVerdict.INCONCLUSIVE] ([QualityEvidenceCode.QUIET_TRACK]). */
    const val MIN_MEAN_LEVEL_DB: Float = -50f

    /** Steepness from which a cutoff counts as an encoder's brick wall. */
    const val SHARP_STEEPNESS_DB: Float = 25f

    /** Highest bandwidth a lossy verdict accepts. */
    const val LOSSY_MAX_BANDWIDTH_HZ: Int = 20_500

    /** Below this bandwidth a sharp cutoff alone is enough for a lossy verdict. */
    const val LOSSY_LOW_BANDWIDTH_HZ: Int = 19_500

    /** Hole ratio from which band dropouts count as encoder holes. */
    const val HOLE_RATIO_LOSSY: Float = 0.15f

    /** Hole ratio under which the inconclusive verdict still reports "no encoder holes". */
    const val HOLE_RATIO_CLEAN: Float = 0.05f

    /** Hole ratio under which the authentic score takes the full holes bonus. */
    const val HOLE_RATIO_AUTHENTIC_BEST: Float = 0.02f

    /** Hole ratio at which the lossy score takes the full holes bonus. */
    const val HOLE_RATIO_LOSSY_FULL: Float = 0.40f

    /** Steepness at which the lossy score takes the full steepness bonus. */
    const val LOSSY_STEEPNESS_FULL_DB: Float = 45f

    /** Sample rates above this count as hi-res. */
    const val CD_MAX_SAMPLE_RATE_HZ: Int = 48_000

    /** Exact sample rate for the CD master exception. */
    const val CD_SAMPLE_RATE_HZ: Int = 44_100

    /** Bit depths above this count as hi-res. */
    const val CD_BITS: Int = 16

    /** A hi-res file whose bandwidth stays at or below this has no content above the CD band. */
    const val CD_BANDWIDTH_HZ: Int = 22_500

    /** Steepness from which a hi-res file's top edge counts as a CD anti-alias filter. */
    const val ANTI_ALIAS_STEEPNESS_DB: Float = 20f

    /** Steepness at which the CD-source score takes the full steepness bonus. */
    const val ANTI_ALIAS_STEEPNESS_FULL_DB: Float = 40f

    /** Distance below [CD_BANDWIDTH_HZ] at which the CD-source score takes the full bandwidth bonus. */
    const val CD_BANDWIDTH_MARGIN_HZ: Int = 1_500

    /** Bandwidth required without a separate check of the local roll-off. */
    const val AUTHENTIC_MIN_BANDWIDTH_HZ: Int = 20_500

    /** Lower limit for a gradual CD roll-off near Nyquist. */
    const val CD_ROLLOFF_MIN_HZ: Int = 20_000

    /** A drop of 6 dB across about 130 Hz is too abrupt to treat as a gentle CD roll-off. */
    const val CD_LOCAL_DROP_LIMIT_DB: Float = 6f

    /** Minimum phase agreement between mirrored FFT bins near 20 kHz. */
    const val MIN_MIRROR_COHERENCE: Float = 0.35f

    /** Require a local step in addition to the phase signature and the broad drop. */
    const val ENCODER_LOCAL_DROP_DB: Float = 8f

    /** Minimum broad attenuation for a mirrored high-rate encoder edge. */
    const val ENCODER_BROAD_DROP_DB: Float = 20f

    /** Fraction of Nyquist from which a cutoff is "at the top" rather than a low-pass. */
    const val NEAR_NYQUIST_FRACTION: Float = 0.9f

    /** Hi-res files with bandwidth under this fraction of Nyquist get the low-ultrasonic note. */
    const val LOW_ULTRASONIC_FRACTION: Float = 0.85f

    /** Bandwidth (inclusive) of the lossy source guesses, ascending. */
    const val GUESS_MP3_128_MAX_HZ: Int = 16_500

    /** Upper bandwidth of [LossySourceGuess.MP3_160]. */
    const val GUESS_MP3_160_MAX_HZ: Int = 17_500

    /** Upper bandwidth of [LossySourceGuess.MP3_192_256]. */
    const val GUESS_MP3_192_256_MAX_HZ: Int = 19_200

    /** Score of a padded-bits CD-source verdict (an exact, bit-level proof). */
    const val PADDED_BITS_SCORE: Float = 0.97f

    /** Score of a verdict reached for lack of evidence (rules 1 and 5). */
    const val INCONCLUSIVE_SCORE: Float = 0.40f

    /** Scores below this turn any verdict into [QualityVerdict.INCONCLUSIVE]; also the "Media" floor. */
    const val MIN_CONFIDENT_SCORE: Float = 0.60f

    /** Scores at or above this read "Alta". */
    const val HIGH_CONFIDENCE_SCORE: Float = 0.85f

    /** Highest score ever reported: the UI never claims certainty. */
    const val MAX_SCORE: Float = 0.99f
}
