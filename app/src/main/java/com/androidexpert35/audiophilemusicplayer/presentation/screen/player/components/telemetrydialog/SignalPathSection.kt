package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.telemetrydialog

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputRouteKind
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputStreamInfo
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqStatus
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.QualityBadge
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerQualityTag
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerSignalLineFormatter
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimary

/** Test tag prefix of a signal stage; the stage index (0–5) follows. */
internal const val TelemetrySignalStageTag = "telemetry_signal_stage_"

/**
 * "Signal path" section: the source, engine, DSP, resampler and output stages joined by a
 * rail, each preserving the transformation the telemetry reports.
 *
 * The rail turns teal only on a confirmed bit-perfect path; the output stage takes teal
 * (bit-perfect) or lavender (Bluetooth). Pass-through values (no DSP, native resampler)
 * are teal. The equalizer gets a stage of its own, just before the output, as soon as the
 * listener switches it on, also when the track cannot be equalized.
 *
 * @param audioFormat File-level format of the current track.
 * @param telemetry Current telemetry snapshot.
 * @param modifier Optional [Modifier] for the section column.
 */
@Composable
internal fun SignalPathSection(
    audioFormat: AudioFormat,
    telemetry: AudioTelemetry,
    modifier: Modifier = Modifier,
) {
    val diagnostics = telemetry.bitPerfectDiagnostics
    val stream = telemetry.streamInfo
    val bluetooth = isBluetoothRoute(telemetry)
    val usb = diagnostics?.outputRouteKind == OutputRouteKind.USB || diagnostics?.isDirectUsbBypass == true
    val accents = pathAccents(telemetry)
    val quality = stringResource(
        if (audioFormat.isLossless) R.string.telemetry_source_lossless else R.string.telemetry_source_lossy
    )

    Column(modifier) {
        TelemetrySectionHeader(stringResource(R.string.telemetry_section_signal))
        Spacer(Modifier.height(TelemetryEditorialTokens.SectionContentGap))
        SignalStage(
            index = 0,
            icon = R.drawable.ic_signal_source,
            title = stringResource(R.string.telemetry_pipeline_source),
            badge = PlayerSignalLineFormatter.build(audioFormat, bitrateKbps = null).tag,
            subtitle = if (audioFormat.codec == AudioCodec.UNKNOWN) stringResource(R.string.telemetry_unavailable)
                else listOfNotNull(
                    audioFormat.codec.displayName, quality,
                    formatChannelCount(audioFormat.channelCount).takeIf { audioFormat.channelCount > 0 },
                ).joinToString(" · "),
            value = if (stream is OutputStreamInfo.Dsd) formatDsdRate(stream.sourceDsdRate)
                else formatPcmShape(audioFormat.bitDepth, audioFormat.sampleRateHz),
            rail = accents.rail,
            first = true,
        )
        SignalStage(
            index = 1,
            icon = R.drawable.ic_signal_engine,
            title = stringResource(R.string.telemetry_pipeline_engine),
            subtitle = playbackEngineLabel(telemetry),
            value = outputPipelineLabel(stream),
            rail = accents.rail,
        )
        SignalStage(
            index = 2,
            icon = R.drawable.ic_signal_dsp,
            title = stringResource(R.string.telemetry_pipeline_processing),
            value = activeProcessingLabel(telemetry),
            valueColor = if (isDspPassThrough(telemetry)) AudiophilePrimary else AudiophileOnSurface,
            rail = accents.rail,
        )
        SignalStage(
            index = 3,
            icon = R.drawable.ic_signal_resampler,
            title = stringResource(R.string.telemetry_resampler),
            value = resamplerPathLabel(telemetry),
            valueColor = if (isResamplerPassThrough(telemetry)) AudiophilePrimary else AudiophileOnSurface,
            rail = accents.rail,
        )
        if (telemetry.eqStatus != EqStatus.Off) {
            SignalStage(
                index = 5,
                icon = R.drawable.ic_signal_dsp,
                title = stringResource(R.string.telemetry_equalizer),
                subtitle = equalizerSupportingText(telemetry.eqStatus),
                value = equalizerLabel(telemetry.eqStatus),
                rail = accents.rail,
            )
        }
        SignalStage(
            index = 4,
            icon = when {
                bluetooth -> R.drawable.ic_signal_bluetooth
                usb -> R.drawable.ic_signal_usb
                else -> R.drawable.ic_signal_output
            },
            title = stringResource(
                if (bluetooth) R.string.telemetry_section_wireless_output
                else R.string.telemetry_pipeline_engine_output
            ),
            subtitle = listOfNotNull(
                diagnostics?.activeDeviceName?.takeIf { it.isNotBlank() },
                if (!bluetooth) engineOutputDestinationLabel(telemetry) else null,
            ).joinToString(" · "),
            // Never a guessed Bluetooth format: Android and the headset pick the codec.
            value = if (bluetooth) null else outputPipelineShape(stream),
            rail = accents.rail,
            ring = accents.outputRing,
            iconTint = accents.outputIcon,
            last = true,
        )
    }
}

/**
 * One stage of the path. The rail is drawn across the measured row height, so a wrapped
 * device name never breaks it; when the text column is too narrow for the larger font
 * scales, the value moves under the title.
 */
@Composable
private fun SignalStage(
    index: Int,
    @DrawableRes icon: Int,
    title: String,
    value: String?,
    rail: Color,
    subtitle: String = "",
    badge: PlayerQualityTag? = null,
    valueColor: Color = AudiophileOnSurface,
    ring: Color = TelemetryEditorialTokens.StageRingColor,
    iconTint: Color = AudiophileOnSurface,
    first: Boolean = false,
    last: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(TelemetrySignalStageTag + index)
            .semantics(mergeDescendants = true) {}
            .drawBehind {
                val circle = TelemetryEditorialTokens.StageCircleSize.toPx()
                val width = TelemetryEditorialTokens.RailWidth.toPx()
                val centre = circle / 2
                val x = if (layoutDirection == LayoutDirection.Ltr) centre else size.width - centre
                val top = if (first) center.y else 0f
                val bottom = if (last) center.y else size.height
                // The opaque circle covers the rail where they meet, as in the mockup.
                drawLine(rail, Offset(x, top), Offset(x, bottom), width)
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TelemetryEditorialTokens.StageGap),
    ) {
        Box(
            Modifier
                .size(TelemetryEditorialTokens.StageCircleSize)
                .background(AudiophileBlack, CircleShape)
                .border(TelemetryEditorialTokens.StrokeWidth, ring, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(icon),
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(TelemetryEditorialTokens.StageIconSize),
            )
        }
        BoxWithConstraints(Modifier.weight(1f)) {
            val columnWidth = maxWidth
            val stacked = columnWidth < TelemetryEditorialTokens.StageStackThreshold * LocalDensity.current.fontScale
            val valueStyle = telemetryTextStyle(
                TelemetryEditorialTokens.StageValueSize,
                TelemetryEditorialTokens.StageValueLineHeight,
                mono = true,
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = TelemetryEditorialTokens.StageMinHeight)
                    .padding(vertical = TelemetryEditorialTokens.StageTextVerticalPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(TelemetryEditorialTokens.StageValueGap),
            ) {
                Column(Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(TelemetryEditorialTokens.StageBadgeGap),
                    ) {
                        Text(
                            text = title,
                            style = telemetryTextStyle(
                                TelemetryEditorialTokens.StageTitleSize,
                                TelemetryEditorialTokens.StageTitleLineHeight,
                                FontWeight.SemiBold,
                            ),
                            color = AudiophileOnSurface,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        badge?.let { QualityBadge(it) }
                    }
                    if (subtitle.isNotBlank()) {
                        Spacer(Modifier.height(TelemetryEditorialTokens.StageSubtitleTopGap))
                        Text(
                            text = subtitle,
                            style = telemetryTextStyle(
                                TelemetryEditorialTokens.StageSubtitleSize,
                                TelemetryEditorialTokens.StageSubtitleLineHeight,
                            ),
                            color = AudiophileOnSurfaceVariant,
                        )
                    }
                    if (stacked && value != null) {
                        Spacer(Modifier.height(TelemetryEditorialTokens.StageSubtitleTopGap))
                        Text(value, style = valueStyle, color = valueColor)
                    }
                }
                if (!stacked && value != null) {
                    Text(
                        text = value,
                        style = valueStyle,
                        color = valueColor,
                        textAlign = TextAlign.End,
                        modifier = Modifier.widthIn(max = columnWidth * TelemetryEditorialTokens.StageValueMaxFraction),
                    )
                }
            }
            if (!last) {
                Spacer(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(TelemetryEditorialTokens.StrokeWidth)
                        .background(TelemetryEditorialTokens.RowDivider),
                )
            }
        }
    }
}

@Composable
private fun playbackEngineLabel(telemetry: AudioTelemetry): String = stringResource(
    if (telemetry.isAudiophileEngineActive) R.string.telemetry_pipeline_audiophile_engine
    else R.string.telemetry_pipeline_android_engine
)

@Composable
private fun resamplerPathLabel(telemetry: AudioTelemetry): String = when {
    telemetry.isSoxrActive -> stringResource(R.string.telemetry_resampler_sox)
    telemetry.bitPerfectDiagnostics?.isDirectUsbBypass == true -> stringResource(R.string.telemetry_resampler_native)
    else -> stringResource(R.string.telemetry_resampler_android_system)
}

@Composable
private fun engineOutputDestinationLabel(telemetry: AudioTelemetry): String = stringResource(
    if (telemetry.bitPerfectDiagnostics?.isDirectUsbBypass == true) R.string.telemetry_pipeline_sent_to_dac
    else R.string.telemetry_pipeline_sent_to_android
)
