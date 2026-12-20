package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat

/** Highest PCM bit depth still counted as CD-class lossless rather than Hi-Res. */
private const val CD_MAX_BIT_DEPTH = 16

/** Highest PCM sample rate still counted as CD-class lossless rather than Hi-Res. */
private const val CD_MAX_SAMPLE_RATE_HZ = 48_000

/**
 * Classifies a file format into the Library's quality class.
 *
 * DSD wins first: the library tags every DSD file with a DSD codec, whatever its rate.
 * Lossless PCM is Hi-Res when it exceeds CD resolution (more than 16 bit or more than
 * 48 kHz), so a 16/44.1 FLAC stays "Lossless" as in the approved design. Everything else,
 * including an unreadable format, is "Lossy".
 *
 * @receiver File-level format of a local track.
 * @return The quality class used by the filter pills and the row tag.
 */
fun AudioFormat.toLibraryTrackQuality(): LibraryTrackQuality = when {
    codec.isDsd -> LibraryTrackQuality.DSD
    isLossless || codec.isLossless -> if (
        bitDepth > CD_MAX_BIT_DEPTH || sampleRateHz > CD_MAX_SAMPLE_RATE_HZ
    ) {
        LibraryTrackQuality.HI_RES
    } else {
        LibraryTrackQuality.LOSSLESS
    }
    else -> LibraryTrackQuality.LOSSY
}

/** Whether this codec carries native one-bit DSD. */
internal val AudioCodec.isDsd: Boolean
    get() = this == AudioCodec.DSD_64 || this == AudioCodec.DSD_128 || this == AudioCodec.DSD_256
