package com.androidexpert35.audiophilemusicplayer.domain.model.quality

/**
 * The heuristic conclusion the quality check reaches about where a lossless file's audio came from.
 *
 * Wording rule: a verdict is always a *probability*, never an accusation. The UI says
 * "Probabile origine lossy", never "falso" (see the quality-check spec §0.4).
 */
enum class QualityVerdict {
    /** The spectrum and bit depth match a genuine lossless master at the declared resolution. */
    AUTHENTIC,

    /** A hi-res container whose content (bandwidth or bit depth) looks like it came from a CD master. */
    CD_SOURCE,

    /** A lossless container whose spectrum shows the cutoff and holes of a lossy encoder. */
    LIKELY_LOSSY,

    /** Too little evidence, or a score below the confidence floor, to say anything useful. */
    INCONCLUSIVE
}
