package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.telemetrydialog

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioPathStatus
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.DsdOutputMode
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputRouteKind
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputStreamInfo
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.SueStatus
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.TelemetryStatus
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqStatus
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimary
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileSecondary
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileTertiary
import com.androidexpert35.audiophilemusicplayer.presentation.theme.HiResGold
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale


/** Returns whether any app-owned DSP stage is actively transforming samples. */
internal fun hasActiveProcessing(telemetry: AudioTelemetry): Boolean =
    telemetry.sueStatus?.isActive == true || telemetry.sueStatus?.isHiResRemasterActive == true

/** Resolves the display state for the lossy-restoration stage. */
internal fun resolveLossyRestorerState(sueStatus: SueStatus?): ProcessingStageState = when {
    sueStatus == null || !sueStatus.isEnabled -> ProcessingStageState.OFF
    sueStatus.isActive -> ProcessingStageState.PROCESSING
    !sueStatus.isProvisioned -> ProcessingStageState.UNAVAILABLE
    sueStatus.intensityProfile.equals("BYPASS", ignoreCase = true) -> ProcessingStageState.BYPASSED
    !sueStatus.isLossy -> ProcessingStageState.ARMED
    else -> ProcessingStageState.ARMED
}

/** Resolves the display state for the Hi-Res Dynamic Remaster stage. */
internal fun resolveHiResRemasterState(sueStatus: SueStatus?): ProcessingStageState = when {
    sueStatus == null || !sueStatus.isHiResRemasterEnabled -> ProcessingStageState.OFF
    sueStatus.isHiResRemasterActive -> ProcessingStageState.PROCESSING
    !sueStatus.isProvisioned -> ProcessingStageState.UNAVAILABLE
    sueStatus.isLossy -> ProcessingStageState.ARMED
    else -> ProcessingStageState.BYPASSED
}

/** Resolves the output verdict using the route and DSP-aware telemetry status. */
internal fun outputVerdict(telemetry: AudioTelemetry): AudioPathStatus {
    val diagnostics = telemetry.bitPerfectDiagnostics ?: return AudioPathStatus.UNKNOWN
    if (diagnostics.outputRouteKind == OutputRouteKind.BLUETOOTH) return AudioPathStatus.RESAMPLED
    return if (diagnostics.pathStatus == AudioPathStatus.DIRECT_BIT_PERFECT &&
        telemetry.isBitPerfect != TelemetryStatus.ACTIVE
    ) AudioPathStatus.DIRECT_SUPPORTED else diagnostics.pathStatus
}

/** Maps a processing state to the color used by stage cards and status chips. */
internal fun processingStateColor(state: ProcessingStageState, activeColor: Color): Color = when (state) {
    ProcessingStageState.OFF -> Color.White.copy(alpha = 0.34f)
    ProcessingStageState.ARMED -> AudiophileSecondary
    ProcessingStageState.BYPASSED -> Color.White.copy(alpha = 0.50f)
    ProcessingStageState.UNAVAILABLE -> AudiophileTertiary
    ProcessingStageState.PROCESSING -> activeColor
}

/** Returns a localized short label for a processing stage state. */
@Composable
internal fun processingStateLabel(state: ProcessingStageState): String = stringResource(
    when (state) {
        ProcessingStageState.OFF -> R.string.telemetry_processing_off
        ProcessingStageState.ARMED -> R.string.telemetry_processing_armed
        ProcessingStageState.BYPASSED -> R.string.telemetry_processing_bypassed
        ProcessingStageState.UNAVAILABLE -> R.string.telemetry_processing_unavailable
        ProcessingStageState.PROCESSING -> R.string.telemetry_processing_active
    }
)

/** Returns a localized summary for the currently active DSP stage. */
@Composable
internal fun activeProcessingLabel(telemetry: AudioTelemetry): String = when {
    telemetry.sueStatus?.isActive == true -> stringResource(R.string.telemetry_processing_lossy_restorer)
    telemetry.sueStatus?.isHiResRemasterActive == true -> stringResource(R.string.telemetry_processing_hires_remaster)
    telemetry.eqStatus is EqStatus.Active -> stringResource(R.string.telemetry_equalizer)
    else -> stringResource(R.string.telemetry_pipeline_passthrough)
}

/** Returns what the equalizer is doing with the current track, in a few words. */
@Composable
internal fun equalizerLabel(status: EqStatus): String = when (status) {
    EqStatus.Off -> stringResource(R.string.telemetry_processing_off)
    is EqStatus.Active -> pluralStringResource(R.plurals.telemetry_equalizer_bands, status.bandCount, status.bandCount)
    EqStatus.BypassedDsd -> stringResource(R.string.telemetry_processing_bypassed)
    EqStatus.UnsupportedByDac -> stringResource(R.string.telemetry_processing_unavailable)
}

/** Returns the level change of the equalizer, or why the current track is not equalized. */
@Composable
internal fun equalizerSupportingText(status: EqStatus): String = when (status) {
    EqStatus.Off -> ""
    is EqStatus.Active -> stringResource(R.string.telemetry_equalizer_preamp, status.preampDb)
    EqStatus.BypassedDsd -> stringResource(R.string.telemetry_equalizer_dsd)
    EqStatus.UnsupportedByDac -> stringResource(R.string.telemetry_equalizer_dac)
}

/** Returns a localized supporting explanation for the Lossy Audio Restorer state. */
@Composable
internal fun lossyRestorerSupportingText(sueStatus: SueStatus?): String = when {
    sueStatus?.isActive == true -> stringResource(R.string.telemetry_lossy_restorer_processing)
    sueStatus?.isEnabled == true && !sueStatus.isLossy -> stringResource(R.string.telemetry_lossy_restorer_armed_lossless)
    sueStatus?.isEnabled == true && sueStatus.intensityProfile.equals("BYPASS", ignoreCase = true) ->
        stringResource(R.string.telemetry_lossy_restorer_bypassed_profile)
    sueStatus?.failureReason?.isNotBlank() == true -> sueStatus.failureReason
    else -> stringResource(R.string.telemetry_lossy_restorer_off)
}

/** Returns a localized supporting explanation for the Hi-Res Dynamic Remaster state. */
@Composable
internal fun hiResRemasterSupportingText(sueStatus: SueStatus?): String = when {
    sueStatus?.isHiResRemasterActive == true -> stringResource(R.string.telemetry_hires_remaster_processing)
    sueStatus?.isHiResRemasterEnabled == true && sueStatus.isLossy -> stringResource(R.string.telemetry_hires_remaster_armed_lossy)
    sueStatus?.isHiResRemasterEnabled == true -> stringResource(R.string.telemetry_hires_remaster_armed_hires)
    else -> stringResource(R.string.telemetry_hires_remaster_off)
}

/** Returns the localized output transport family for the pipeline summary. */
@Composable
internal fun outputPipelineLabel(streamInfo: OutputStreamInfo): String = when (streamInfo) {
    is OutputStreamInfo.Dsd -> stringResource(
        if (streamInfo.isResampled) R.string.telemetry_pipeline_pcm_output else R.string.telemetry_pipeline_dsd_transport
    )
    is OutputStreamInfo.Pcm -> stringResource(R.string.telemetry_pipeline_pcm_output)
    OutputStreamInfo.Unknown -> stringResource(R.string.telemetry_unavailable)
}

/** Returns the compact output format shape for the pipeline summary. */
internal fun outputPipelineShape(streamInfo: OutputStreamInfo): String = when (streamInfo) {
    is OutputStreamInfo.Dsd -> streamInfo.pcmOutput?.let { pcm ->
        formatPcmShape(pcm.bitDepth, pcm.sampleRateHz)
    } ?: formatDsdRate(streamInfo.sourceDsdRate)
    is OutputStreamInfo.Pcm -> formatPcmShape(streamInfo.bitDepth, streamInfo.sampleRateHz)
    OutputStreamInfo.Unknown -> "—"
}

/** Returns the accent color for the current output path. */
internal fun outputAccentColor(telemetry: AudioTelemetry): Color = when (outputVerdict(telemetry)) {
    AudioPathStatus.DIRECT_BIT_PERFECT -> HiResGold
    AudioPathStatus.DIRECT_SUPPORTED -> AudiophilePrimary
    else -> AudiophileSecondary
}

/** Maps an [AudioPathStatus] to the label used by output and diagnostics cards. */
@Composable
internal fun AudioPathStatus.toDisplayLabel(): String = when (this) {
    AudioPathStatus.DIRECT_BIT_PERFECT -> stringResource(R.string.telemetry_path_status_bit_perfect)
    AudioPathStatus.DIRECT_SUPPORTED -> stringResource(R.string.telemetry_path_status_direct)
    AudioPathStatus.OEM_WARNING -> stringResource(R.string.telemetry_path_status_oem_warning)
    AudioPathStatus.RESAMPLED -> stringResource(R.string.telemetry_path_status_resampled)
    AudioPathStatus.UNKNOWN -> stringResource(R.string.telemetry_path_status_unknown)
}

/** Returns whether the engine output currently leaves through a Bluetooth transport. */
internal fun isBluetoothRoute(telemetry: AudioTelemetry): Boolean =
    telemetry.bitPerfectDiagnostics?.outputRouteKind == OutputRouteKind.BLUETOOTH

/** Unit of a sample rate in the hero. */
private const val UNIT_KHZ = "kHz"

/** Unit of a bit depth in the hero. */
private const val UNIT_BIT = "bit"

/** Unit of a DSD bit clock in the hero. */
private const val UNIT_MHZ = "MHz"

/**
 * Splits the engine output format into the hero's large numbers.
 *
 * PCM (and DSD the engine converted to PCM) reads sample rate | bit depth; DSD sent as
 * DSD reads the rate family | the bit clock in MHz; an unknown stream reads "—".
 *
 * @param stream Engine output stream.
 * @param locale Locale whose decimal separator is used ("44,1" in Italian).
 * @return One or two parts, never empty.
 */
internal fun heroFormatParts(
    stream: OutputStreamInfo,
    locale: Locale = Locale.getDefault(),
): List<HeroFormatPart> {
    val parts = when (stream) {
        is OutputStreamInfo.Dsd -> stream.pcmOutput?.takeIf { stream.isResampled }
            ?.let { pcm -> pcmParts(pcm.sampleRateHz, pcm.bitDepth, locale) }
            ?: listOf(
                HeroFormatPart(stream.sourceDsdRate.displayName, null),
                HeroFormatPart(decimal(stream.sourceDsdRate.sampleRateHz / 1_000_000.0, locale), UNIT_MHZ),
            )
        is OutputStreamInfo.Pcm -> pcmParts(stream.sampleRateHz, stream.bitDepth, locale)
        OutputStreamInfo.Unknown -> emptyList()
    }
    return parts.ifEmpty { listOf(HeroFormatPart("—", null)) }
}

private fun pcmParts(sampleRateHz: Int, bitDepth: Int, locale: Locale): List<HeroFormatPart> = listOfNotNull(
    sampleRateHz.takeIf { it > 0 }?.let { HeroFormatPart(decimal(it / 1000.0, locale), UNIT_KHZ) },
    bitDepth.takeIf { it > 0 }?.let { HeroFormatPart(it.toString(), UNIT_BIT) },
)

/** Formats with at most one decimal and no grouping: 96.0 → "96", 44.1 → "44,1". */
private fun decimal(value: Double, locale: Locale): String =
    DecimalFormat("0.#", DecimalFormatSymbols.getInstance(locale)).format(value)

/** Fixed one-bit label of native DSD streams in the hero spec line. */
private const val SPEC_ONE_BIT = "1 BIT"

/** Stream family label of DSD carried over PCM (DoP) in the hero spec line. */
private const val SPEC_DSD = "DSD"

/** Stream family label of PCM output in the hero spec line. */
private const val SPEC_PCM = "PCM"

/**
 * Builds the mono spec line under the hero's format row.
 *
 * Stream family (PCM, "1 BIT" for native DSD, "DSD" for DoP), channel layout, the DSD transport
 * label and the active device name. Only the fixed technical tokens are uppercase:
 * localized labels and device names keep their case. On Bluetooth the line names the
 * engine output instead of a device, because the final codec format is not reported.
 *
 * @param stream Engine output stream.
 * @param channelCount Channel count of the source file, `0` when unknown.
 * @param deviceName Active output device name, or `null`.
 * @param bluetooth Whether the route is Bluetooth.
 * @param engineOutputLabel Localized "Engine output" label used on Bluetooth.
 * @param dsdModeLabel Localized DSD transport label ("Native", "DoP"), or `null`.
 * @return The segments joined with " · ".
 */
internal fun heroSpecLine(
    stream: OutputStreamInfo,
    channelCount: Int,
    deviceName: String?,
    bluetooth: Boolean,
    engineOutputLabel: String,
    dsdModeLabel: String?,
): String {
    val family = when {
        stream is OutputStreamInfo.Dsd && stream.outputMode is DsdOutputMode.NativeDsd -> SPEC_ONE_BIT
        stream is OutputStreamInfo.Dsd && stream.isDoP -> SPEC_DSD
        stream == OutputStreamInfo.Unknown -> null
        else -> SPEC_PCM
    }
    if (bluetooth) return listOfNotNull(engineOutputLabel, family).joinToString(" · ")
    val channels = formatChannelCount(channelCount).takeIf { channelCount > 0 }?.uppercase(Locale.ROOT)
    val mode = dsdModeLabel?.takeIf { stream is OutputStreamInfo.Dsd && !stream.isResampled && it != "—" }
    val device = deviceName?.takeIf { it.isNotBlank() }
    return listOfNotNull(family, channels, mode, device).joinToString(" · ").ifEmpty { "—" }
}

/** Resolves [TelemetryPathAccents] from the route verdict, following the sheet's colour rule. */
internal fun pathAccents(telemetry: AudioTelemetry): TelemetryPathAccents {
    val bitPerfect = outputVerdict(telemetry) == AudioPathStatus.DIRECT_BIT_PERFECT
    val bluetooth = isBluetoothRoute(telemetry)
    return TelemetryPathAccents(
        isGoldBadge = bitPerfect,
        accent = if (bluetooth) AudiophileSecondary else outputAccentColor(telemetry),
        rail = if (bitPerfect) AudiophilePrimary else TelemetryEditorialTokens.RailNeutral,
        outputRing = when {
            bitPerfect -> AudiophilePrimary
            bluetooth -> AudiophileSecondary
            else -> TelemetryEditorialTokens.StageRingColor
        },
        outputIcon = when {
            bitPerfect -> AudiophilePrimary
            bluetooth -> AudiophileSecondary
            else -> AudiophileOnSurface
        },
    )
}

/** Returns whether no app-owned DSP stage changes the samples, drawn as a teal pass-through value. */
internal fun isDspPassThrough(telemetry: AudioTelemetry): Boolean =
    !hasActiveProcessing(telemetry) && telemetry.eqStatus !is EqStatus.Active

/** Returns whether the native USB driver carries the rate unchanged, drawn as a teal pass-through value. */
internal fun isResamplerPassThrough(telemetry: AudioTelemetry): Boolean =
    !telemetry.isSoxrActive && telemetry.bitPerfectDiagnostics?.isDirectUsbBypass == true

/**
 * Picks the hero sentence written for the sheet's main states, or `null` to reuse
 * [standardOutputExplanation] (the technical details then hide their own copy of it).
 *
 * Bluetooth always gets its own sentence. The bit-perfect sentences need the confirmed
 * [AudioPathStatus.DIRECT_BIT_PERFECT] verdict *and* the app's own USB driver at unity
 * software volume: that verdict also covers the Android 14 mixer path, whose HAL may still
 * resample, and attenuated playback, which no longer keeps source-bit identity (see
 * `docs/BIT_PERFECT_LIMITATIONS.md` §3–4a). Native DSD gets the DSD sentence and PCM the PCM
 * one; DoP and converted DSD fall back to the generic explanation, because their samples
 * travel inside a PCM carrier. So does equalized audio: the sentences promise untouched samples.
 */
@StringRes
internal fun heroSentenceRes(telemetry: AudioTelemetry): Int? {
    if (isBluetoothRoute(telemetry)) return R.string.telemetry_hero_bluetooth
    if (outputVerdict(telemetry) != AudioPathStatus.DIRECT_BIT_PERFECT) return null
    val diagnostics = telemetry.bitPerfectDiagnostics ?: return null
    if (!diagnostics.isDirectUsbBypass || !diagnostics.isSoftwareVolumeAtUnity) return null
    if (telemetry.eqStatus is EqStatus.Active) return null
    return when (val stream = telemetry.streamInfo) {
        is OutputStreamInfo.Dsd -> R.string.telemetry_hero_native_dsd.takeIf {
            stream.outputMode is DsdOutputMode.NativeDsd && !stream.isResampled
        }
        is OutputStreamInfo.Pcm -> R.string.telemetry_hero_bit_perfect_pcm
        OutputStreamInfo.Unknown -> null
    }
}

/** Returns the concise user-facing verdict for a non-Bluetooth output route. */
@Composable
internal fun standardOutputStateLabel(pathStatus: AudioPathStatus): String = stringResource(
    when (pathStatus) {
        AudioPathStatus.DIRECT_BIT_PERFECT -> R.string.telemetry_output_bit_perfect_confirmed
        AudioPathStatus.DIRECT_SUPPORTED -> R.string.telemetry_output_direct
        AudioPathStatus.OEM_WARNING -> R.string.telemetry_output_direct_review
        AudioPathStatus.RESAMPLED -> R.string.telemetry_output_android_managed
        AudioPathStatus.UNKNOWN -> R.string.telemetry_output_checking
    }
)

/** Explains the practical consequence of the current non-Bluetooth route. */
@Composable
internal fun standardOutputExplanation(pathStatus: AudioPathStatus): String = stringResource(
    when (pathStatus) {
        AudioPathStatus.DIRECT_BIT_PERFECT -> R.string.telemetry_output_bit_perfect_explanation
        AudioPathStatus.DIRECT_SUPPORTED -> R.string.telemetry_output_direct_explanation
        AudioPathStatus.OEM_WARNING -> R.string.telemetry_output_direct_review_explanation
        AudioPathStatus.RESAMPLED -> R.string.telemetry_output_android_managed_explanation
        AudioPathStatus.UNKNOWN -> R.string.telemetry_output_checking_explanation
    }
)
