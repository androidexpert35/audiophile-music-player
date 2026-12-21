package com.androidexpert35.audiophilemusicplayer.domain.model.quality

/**
 * Stable identifier of one observation behind a verdict.
 *
 * Stored by name in Room, so constants must never be renamed; the user-visible text is resolved
 * in Presentation from the code plus the optional [QualityEvidence.hz] / [QualityEvidence.bits].
 */
enum class QualityEvidenceCode {
    /** Real content above 22 kHz in a hi-res file. */
    CONTENT_ABOVE_22K,

    /** The spectrum rolls off gently or reaches Nyquist: no encoder low-pass. */
    NO_SHARP_CUTOFF,

    /** Every declared bit carries signal. */
    FULL_BIT_DEPTH,

    /** Little ultrasonic energy in a hi-res file (common for genuine masters, so only context). */
    LOW_ULTRASONIC_ENERGY,

    /** A brick-wall low-pass at [QualityEvidence.hz], typical of lossy encoders. */
    SHARP_CUTOFF,

    /** Frames with missing bands just below the cutoff, typical of lossy encoders. */
    SPECTRAL_HOLES,

    /** Persistent phase agreement across mirrored frequencies around the final active subband. */
    MIRRORED_BANDS,

    /** The bit-depth test cannot say anything (16-bit or floating-point source). */
    BIT_DEPTH_UNINFORMATIVE,

    /** A hi-res sample rate with nothing above 22 kHz. */
    NO_CONTENT_ABOVE_22K,

    /** A steep anti-alias filter at [QualityEvidence.hz], typical of a CD-rate master. */
    STEEP_ANTI_ALIAS,

    /** The lowest [QualityEvidence.bits] bits are always zero (a 16-bit source in a 24-bit file). */
    PADDED_LOW_BITS,

    /** The spectrum fades out gradually around [QualityEvidence.hz]: not decisive either way. */
    GENTLE_ROLLOFF,

    /** No band dropouts of the kind lossy encoders leave. */
    NO_ENCODER_HOLES,

    /** The track is too quiet for the spectral tests to be reliable. */
    QUIET_TRACK,

    /** The track is too short for the spectral tests to be reliable. */
    SHORT_TRACK
}
