package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.DsdRate
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputStreamInfo
import java.util.Locale

/**
 * Builds the now-playing signal line ("HI-RES  FLAC · 24-bit / 96 kHz  • Bit-perfect")
 * from the file format and live telemetry.
 *
 * Pure and framework-free so every source shape (Hi-Res PCM, CD-quality, lossy, DSD
 * with or without telemetry) is unit-tested. The Hi-Res rule and the number formatting
 * are the ones the previous player telemetry chip used, so a track keeps the same
 * classification after the redesign.
 */
internal object PlayerSignalLineFormatter {

    /** Separator between codec and format segments. */
    private const val SEPARATOR = " · "

    /** Fixed one-bit label for DSD source material. */
    private const val DSD_BIT_DEPTH_LABEL = "1 bit"

    /**
     * Resolves the signal line for the current track.
     *
     * Runtime telemetry wins over file metadata when it reports a value; the file format
     * (and [fallbackBitrateKbps] for lossy files) covers the window before the engine
     * reports. A DSD file is described as DSD even before DSD telemetry arrives.
     *
     * @param audioFormat File-level audio format of the current track.
     * @param telemetry Latest playback telemetry snapshot.
     * @param fallbackBitrateKbps Bitrate estimated from file size, used for lossy files
     *   until telemetry reports the encoded bitrate.
     * @return The tag, format text and path status to render.
     */
    fun build(
        audioFormat: AudioFormat,
        telemetry: AudioTelemetry,
        fallbackBitrateKbps: Int,
    ): PlayerSignalLineSpec {
        val pathStatus = PlayerPathStatus.from(telemetry)
        val streamInfo = telemetry.streamInfo

        val dsdRate = (streamInfo as? OutputStreamInfo.Dsd)?.sourceDsdRate
            ?: dsdRateOf(audioFormat)
        if (dsdRate != null) {
            return PlayerSignalLineSpec(
                tag = PlayerQualityTag.Dsd(dsdRate.displayName),
                formatText = listOf(DSD_BIT_DEPTH_LABEL, formatDsdBitClock(dsdRate.sampleRateHz))
                    .joinToString(SEPARATOR),
                pathStatus = pathStatus,
            )
        }

        val pcmInfo = streamInfo as? OutputStreamInfo.Pcm
        val codec = pcmInfo?.codec?.takeIf { it != AudioCodec.UNKNOWN } ?: audioFormat.codec
        val sampleRateHz = pcmInfo?.sampleRateHz?.takeIf { it > 0 } ?: audioFormat.sampleRateHz
        val bitDepth = pcmInfo?.bitDepth?.takeIf { it > 0 } ?: audioFormat.bitDepth
        val codecLabel = codec.takeIf { it != AudioCodec.UNKNOWN }?.displayName

        val isLossy = !audioFormat.isLossless && !codec.isLossless
        if (isLossy) {
            val bitrateKbps = pcmInfo?.bitrateKbps?.takeIf { it > 0 } ?: fallbackBitrateKbps
            return PlayerSignalLineSpec(
                tag = null,
                formatText = listOfNotNull(
                    codecLabel,
                    formatBitrate(bitrateKbps).takeIf { bitrateKbps > 0 },
                ).joinToString(SEPARATOR),
                pathStatus = pathStatus,
            )
        }

        // Same rule as the previous telemetry chip: any lossless file, or a stream at
        // 24 bit / 48 kHz or more, is Hi-Res.
        val isHiRes = audioFormat.isLossless || bitDepth >= 24 || sampleRateHz >= 48_000
        return PlayerSignalLineSpec(
            tag = if (isHiRes) PlayerQualityTag.HiRes else null,
            formatText = listOfNotNull(codecLabel, formatPcmShape(bitDepth, sampleRateHz))
                .joinToString(SEPARATOR),
            pathStatus = pathStatus,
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
