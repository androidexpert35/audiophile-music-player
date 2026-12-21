package com.androidexpert35.audiophilemusicplayer.domain.model.quality

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track

/**
 * Decides which tracks the quality check can analyse: PCM lossless files only.
 *
 * DSD has no comparable spectral signature and lossy files are lossy by definition, so for those
 * the menu entry is hidden (never shown disabled).
 */
object QualityEligibility {

    private val VERIFIABLE_CODECS = setOf(
        AudioCodec.FLAC,
        AudioCodec.ALAC,
        AudioCodec.WAV,
        AudioCodec.AIFF,
        AudioCodec.WMA_LOSSLESS
    )

    /**
     * @param format The file-level format of a track.
     * @return `true` when the codec is a PCM lossless codec the analyzer can decode.
     */
    fun isVerifiable(format: AudioFormat): Boolean = format.codec in VERIFIABLE_CODECS

    /**
     * @param track A library track.
     * @return `true` when [track]'s format is verifiable.
     */
    fun isVerifiable(track: Track): Boolean = isVerifiable(track.audioFormat)
}
