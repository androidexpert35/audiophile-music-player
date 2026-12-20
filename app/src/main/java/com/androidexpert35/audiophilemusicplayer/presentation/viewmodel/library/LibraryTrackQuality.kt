package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library

/**
 * Audio quality class of a local track, used by the Library's quality filter and tags.
 *
 * Derived from the file-level [com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat]
 * by [toLibraryTrackQuality]; nothing is read from the network or from playback telemetry.
 */
enum class LibraryTrackQuality {

    /** Lossless PCM above CD resolution (more than 16 bit or more than 48 kHz). */
    HI_RES,

    /** Native one-bit DSD file (DSF, DFF, WavPack DSD). */
    DSD,

    /** Lossless PCM at CD resolution or below (for example 16 bit / 44.1 kHz FLAC). */
    LOSSLESS,

    /** Lossy codec (MP3, AAC, Opus, …) or a file whose format could not be read. */
    LOSSY,
}
