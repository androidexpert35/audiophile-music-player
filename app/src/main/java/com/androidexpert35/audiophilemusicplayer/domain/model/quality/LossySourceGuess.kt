package com.androidexpert35.audiophilemusicplayer.domain.model.quality

/**
 * Rough guess of the lossy encoding a [QualityVerdict.LIKELY_LOSSY] file was made from,
 * derived only from the encoder's low-pass frequency. Shown as "MP3 a ~128 kbps" and similar.
 */
enum class LossySourceGuess {
    /** Cutoff at or below 16.5 kHz. */
    MP3_128,

    /** Cutoff at or below 17.5 kHz. */
    MP3_160,

    /** Cutoff at or below 19.2 kHz. */
    MP3_192_256,

    /** Cutoff above 19.2 kHz: a high-bitrate MP3 or an AAC encode. */
    MP3_320_OR_AAC
}
