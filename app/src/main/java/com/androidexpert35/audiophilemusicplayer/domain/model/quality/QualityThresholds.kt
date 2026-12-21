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

    /** Minimum bandwidth of an authentic CD-rate file. */
    const val AUTHENTIC_MIN_BANDWIDTH_HZ: Int = 20_500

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
