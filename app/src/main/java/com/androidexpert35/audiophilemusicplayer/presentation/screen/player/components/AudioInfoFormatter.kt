package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.DsdOutputMode
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputStreamInfo
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/** Quality tier of the signal currently delivered by the active output path. */
internal enum class OutputQuality { UNKNOWN, LOSSY, LOSSLESS, HI_RES }

/** Formats the active output signal for the player's compact quality indicator. */
internal object AudioInfoFormatter {
    private const val UNKNOWN_LABEL = "—"

    fun label(stream: OutputStreamInfo): String = when (stream) {
        is OutputStreamInfo.Pcm -> formatPcm(stream.bitDepth, stream.sampleRateHz)
        is OutputStreamInfo.Dsd -> when {
            stream.isResampled || stream.isDoP -> stream.pcmOutput?.let {
                formatPcm(it.bitDepth, it.sampleRateHz)
            } ?: UNKNOWN_LABEL
            stream.outputMode is DsdOutputMode.NativeDsd ->
                "${stream.sourceDsdRate.displayName} · ${formatDsdRate(stream.sourceDsdRate.sampleRateHz)}"
            else -> UNKNOWN_LABEL
        }
        OutputStreamInfo.Unknown -> UNKNOWN_LABEL
    }

    fun quality(stream: OutputStreamInfo): OutputQuality = when (stream) {
        is OutputStreamInfo.Pcm -> pcmQuality(
            isLossless = stream.codec.isLossless,
            isUnknownCodec = stream.codec == AudioCodec.UNKNOWN,
            bitDepth = stream.bitDepth,
            sampleRateHz = stream.sampleRateHz
        )
        is OutputStreamInfo.Dsd -> when {
            stream.isResampled || stream.isDoP -> stream.pcmOutput?.let {
                pcmQuality(isLossless = true, bitDepth = it.bitDepth, sampleRateHz = it.sampleRateHz)
            } ?: OutputQuality.UNKNOWN
            stream.outputMode is DsdOutputMode.NativeDsd -> OutputQuality.HI_RES
            else -> OutputQuality.UNKNOWN
        }
        OutputStreamInfo.Unknown -> OutputQuality.UNKNOWN
    }

    private fun pcmQuality(
        isLossless: Boolean,
        bitDepth: Int,
        sampleRateHz: Int,
        isUnknownCodec: Boolean = false
    ): OutputQuality = when {
        bitDepth <= 0 && sampleRateHz <= 0 -> OutputQuality.UNKNOWN
        bitDepth >= HI_RES_BIT_DEPTH || sampleRateHz >= HI_RES_SAMPLE_RATE_HZ -> OutputQuality.HI_RES
        isUnknownCodec -> OutputQuality.UNKNOWN
        isLossless -> OutputQuality.LOSSLESS
        else -> OutputQuality.LOSSY
    }

    private fun formatPcm(bitDepth: Int, sampleRateHz: Int): String {
        val depthLabel = bitDepth.takeIf { it > 0 }?.let { "$it bit" }
        val rateLabel = formatRate(sampleRateHz).takeIf { it.isNotEmpty() }
        return listOfNotNull(depthLabel, rateLabel).joinToString(" · ").ifEmpty { UNKNOWN_LABEL }
    }

    private fun formatRate(sampleRateHz: Int): String {
        if (sampleRateHz <= 0) return ""
        val khz = sampleRateHz / 1000.0
        val pattern = "#0.###"
        val formatter = DecimalFormat(pattern, DecimalFormatSymbols.getInstance(Locale.getDefault()))
        return "${formatter.format(khz)} kHz"
    }

    private fun formatDsdRate(sampleRateHz: Int): String {
        if (sampleRateHz <= 0) return UNKNOWN_LABEL
        val mhz = sampleRateHz / 1_000_000.0
        val formatter = DecimalFormat("#0.0", DecimalFormatSymbols.getInstance(Locale.getDefault()))
        return "${formatter.format(mhz)} MHz"
    }

    private const val HI_RES_BIT_DEPTH = 24
    private const val HI_RES_SAMPLE_RATE_HZ = 88_200
}
