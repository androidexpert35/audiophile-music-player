package com.androidexpert35.audiophilemusicplayer.domain.model.quality

/**
 * How one piece of evidence weighs on the verdict, so the UI can colour **and** label it.
 *
 * Colour never speaks alone: each tone also maps to a word ("Sì:", "Sospetto:", "Neutro:").
 */
enum class QualityTone {
    /** Evidence that supports an authentic lossless source. */
    OK,

    /** Evidence that the hi-res content was upsampled or padded from a CD source. */
    WARN,

    /** Evidence of a lossy encoder in the file's history. */
    BAD,

    /** Context that neither supports nor contradicts the verdict. */
    NEUTRAL
}
