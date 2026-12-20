package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.DsdRate
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerQualityTag
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryTrackQuality
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.toLibraryTrackQuality
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Builds the tag and monospace spec shown on the right of a Library track row.
 *
 * Pure and framework-free so every file shape is unit-tested. It reads only the
 * file-level format indexed from local storage, never live telemetry, and reuses the
 * player's [PlayerQualityTag] type. The Library's Hi-Res rule is stricter than the
 * player's signal line on purpose: the approved design keeps 16/44.1 FLAC as plain
 * "Lossless" (no tag), while the player tags every lossless source HI-RES.
 *
 * Decimals use a comma ("44,1", "2,8 MHz") in every locale, matching the design and the
 * player's signal line.
 */
internal object LibraryTrackSpecFormatter {

    /** Common encoder bitrates an estimate is snapped to when it is close enough. */
    private val STANDARD_BITRATES_KBPS = intArrayOf(64, 96, 128, 160, 192, 224, 256, 320)

    /** Largest relative gap between an estimate and a standard bitrate that still snaps. */
    private const val BITRATE_SNAP_TOLERANCE = 0.06f

    /**
     * Resolves the row tag and spec for [track].
     *
     * @param track Indexed local track.
     * @param codecFirst Whether to put the codec first in a PCM signal line.
     * @return The tag (Hi-Res and DSD only) and the monospace spec text.
     */
    fun build(track: Track, codecFirst: Boolean = false): LibraryTrackSpec {
        val format = track.audioFormat
        return when (format.toLibraryTrackQuality()) {
            LibraryTrackQuality.DSD -> {
                val rate = DsdRate.fromSampleRate(format.sampleRateHz) ?: dsdRateOfCodec(format.codec)
                LibraryTrackSpec(
                    tag = PlayerQualityTag.Dsd(rate.displayName),
                    specText = formatMegahertz(rate.sampleRateHz),
                )
            }
            LibraryTrackQuality.HI_RES -> LibraryTrackSpec(
                tag = PlayerQualityTag.HiRes,
                specText = formatPcm(format.bitDepth, format.sampleRateHz, format.codec, codecFirst),
            )
            LibraryTrackQuality.LOSSLESS -> LibraryTrackSpec(
                tag = null,
                specText = formatPcm(format.bitDepth, format.sampleRateHz, format.codec, codecFirst),
            )
            LibraryTrackQuality.LOSSY -> LibraryTrackSpec(
                tag = null,
                specText = formatLossy(format.codec, estimateBitrateKbps(track)),
            )
        }
    }

    /**
     * Return a spec only when every file in the group has the same displayed format.
     *
     * @param tracks Local files in one album format group.
     * @return Common codec-first spec, or null when their displayed specs differ.
     */
    fun uniformAlbumSpec(tracks: List<Track>): String? =
        tracks.map { build(it, codecFirst = true).specText }.distinct().singleOrNull()

    private fun dsdRateOfCodec(codec: AudioCodec): DsdRate = when (codec) {
        AudioCodec.DSD_128 -> DsdRate.DSD128
        AudioCodec.DSD_256 -> DsdRate.DSD256
        else -> DsdRate.DSD64
    }

    /** Formats `"24/96 FLAC"`, `"16/44,1 FLAC"`, or whichever parts are known. */
    private fun formatPcm(bitDepth: Int, sampleRateHz: Int, codec: AudioCodec, codecFirst: Boolean): String {
        val depth = bitDepth.takeIf { it > 0 }?.toString()
        val rate = sampleRateHz.takeIf { it > 0 }?.let(::formatKilohertz)
        val shape = when {
            depth != null && rate != null -> "$depth/$rate"
            rate != null -> "$rate kHz"
            depth != null -> "$depth bit"
            else -> null
        }
        return if (codecFirst) {
            listOfNotNull(codecLabel(codec), shape).joinToString(" ")
        } else {
            listOfNotNull(shape, codecLabel(codec)).joinToString(" ")
        }
    }

    /** Formats `"MP3 320k"`, or only the codec when the bitrate is unknown. */
    private fun formatLossy(codec: AudioCodec, bitrateKbps: Int): String = listOfNotNull(
        codecLabel(codec),
        bitrateKbps.takeIf { it > 0 }?.let { "${it}k" },
    ).joinToString(" ")

    /** Short codec label: the player's display name, with WAV/PCM shortened to WAV. */
    private fun codecLabel(codec: AudioCodec): String? = when (codec) {
        AudioCodec.UNKNOWN -> null
        AudioCodec.WAV -> "WAV"
        else -> codec.displayName
    }

    /**
     * Estimates the encoded bitrate from size and duration, then snaps it to a common
     * encoder rate when within [BITRATE_SNAP_TOLERANCE]: tags and embedded artwork add a
     * few percent to the file size, so a 320 kbps MP3 would otherwise read "331k".
     */
    private fun estimateBitrateKbps(track: Track): Int {
        if (track.durationMs <= 0L || track.fileSizeBytes <= 0L) return 0
        // bits / ms == kbit / s
        val estimate = (track.fileSizeBytes * 8f / track.durationMs)
        val nearest = STANDARD_BITRATES_KBPS.minBy { abs(it - estimate) }
        return if (abs(nearest - estimate) / nearest <= BITRATE_SNAP_TOLERANCE) {
            nearest
        } else {
            estimate.roundToInt()
        }
    }

    /** Formats 96000 → `"96"` and 44100 → `"44,1"`, the design's comma decimal. */
    private fun formatKilohertz(sampleRateHz: Int): String {
        val khz = sampleRateHz / 1000f
        return if (khz == khz.toLong().toFloat()) {
            khz.toLong().toString()
        } else {
            String.format(Locale.US, "%.1f", khz).replace('.', ',')
        }
    }

    /** Formats the DSD bit clock: DSD64 → `"2,8 MHz"`, DSD128 → `"5,6 MHz"`. */
    private fun formatMegahertz(sampleRateHz: Int): String {
        val mhz = sampleRateHz / 1_000_000f
        return "${String.format(Locale.US, "%.1f", mhz).replace('.', ',')} MHz"
    }
}
