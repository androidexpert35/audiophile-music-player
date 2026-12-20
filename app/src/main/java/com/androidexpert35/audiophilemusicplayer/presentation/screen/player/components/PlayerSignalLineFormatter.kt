package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.DsdRate
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryTrackQuality
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.toLibraryTrackQuality
import java.util.Locale

/**
 * Formats the indexed source file for the now-playing screen.
 *
 * The summary contains the codec and encoded bitrate for lossy files, or the
 * codec, bit depth and sample rate for lossless files. DSD uses its source bit clock
 * and rate badge. The quality badge follows the same classification as the library.
 */
internal object PlayerSignalLineFormatter {

    /** Separator between codec and format segments. */
    private const val SEPARATOR = " · "

    /** Fixed one-bit label for DSD source material. */
    private const val DSD_BIT_DEPTH_LABEL = "1 bit"

    /**
     * Resolves the source file summary, omitting unavailable metadata.
     *
     * @param audioFormat File-level audio format of the current track.
     * @param bitrateKbps Indexed encoded bitrate in kbps, when available.
     * @return The source quality badge and formatted file metadata.
     */
    fun build(
        audioFormat: AudioFormat,
        bitrateKbps: Int?,
    ): PlayerSignalLineSpec {
        val dsdRate = dsdRateOf(audioFormat)
        if (dsdRate != null) {
            return PlayerSignalLineSpec(
                tag = PlayerQualityTag.Dsd(dsdRate.displayName),
                formatText = listOf(DSD_BIT_DEPTH_LABEL, formatDsdBitClock(dsdRate.sampleRateHz))
                    .joinToString(SEPARATOR),
            )
        }

        val codec = audioFormat.codec
        val codecLabel = codec.takeIf { it != AudioCodec.UNKNOWN }?.displayName
        val details = if (audioFormat.isLossless || codec.isLossless) {
            formatPcmShape(audioFormat.bitDepth, audioFormat.sampleRateHz)
        } else {
            bitrateKbps?.takeIf { it > 0 }?.let(::formatBitrate)
        }
        return PlayerSignalLineSpec(
            tag = PlayerQualityTag.HiRes.takeIf {
                audioFormat.toLibraryTrackQuality() == LibraryTrackQuality.HI_RES
            },
            formatText = listOfNotNull(codecLabel, details).joinToString(SEPARATOR),
        )
    }

    /**
     * Rate family of a DSD file, or `null` for PCM. The library tags every DSD file as
     * [AudioCodec.DSD_64], so the stored sample rate decides the family; the codec is
     * only the fallback when the rate is unknown.
     */
    private fun dsdRateOf(audioFormat: AudioFormat): DsdRate? = when (audioFormat.codec) {
        AudioCodec.DSD_64, AudioCodec.DSD_128, AudioCodec.DSD_256 ->
            DsdRate.fromSampleRate(audioFormat.sampleRateHz) ?: dsdRateOfCodec(audioFormat.codec)
        else -> null
    }

    private fun dsdRateOfCodec(codec: AudioCodec): DsdRate? = when (codec) {
        AudioCodec.DSD_64 -> DsdRate.DSD64
        AudioCodec.DSD_128 -> DsdRate.DSD128
        AudioCodec.DSD_256 -> DsdRate.DSD256
        else -> null
    }

    /** Formats `"24-bit / 96 kHz"`, or whichever half is known, or `null`. */
    private fun formatPcmShape(bitDepth: Int, sampleRateHz: Int): String? {
        val depth = bitDepth.takeIf { it > 0 }?.let { "$it-bit" }
        val rate = sampleRateHz.takeIf { it > 0 }?.let(::formatSampleRate)
        return listOfNotNull(depth, rate).joinToString(" / ").ifEmpty { null }
    }

    /** Formats 96000 → `"96 kHz"` and 44100 → `"44,1 kHz"`, like the previous chip. */
    private fun formatSampleRate(sampleRateHz: Int): String {
        val khz = sampleRateHz / 1000f
        return if (khz == khz.toLong().toFloat()) {
            "${khz.toLong()} kHz"
        } else {
            "${String.format(Locale.US, "%.1f", khz).replace('.', ',')} kHz"
        }
    }

    private fun formatBitrate(bitrateKbps: Int): String = "$bitrateKbps kbps"

    /** Formats the DSD bit clock: DSD64 → `"2,8 MHz"`, DSD128 → `"5,6 MHz"`. */
    private fun formatDsdBitClock(sampleRateHz: Int): String {
        val mhz = sampleRateHz / 1_000_000f
        return "${String.format(Locale.US, "%.1f", mhz).replace('.', ',')} MHz"
    }
}
