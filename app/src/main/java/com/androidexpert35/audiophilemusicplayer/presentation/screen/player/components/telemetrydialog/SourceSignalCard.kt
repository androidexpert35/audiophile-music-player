package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.telemetrydialog

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.*
import com.androidexpert35.audiophilemusicplayer.presentation.theme.*

/** Connect the source to the engine output while preserving each reported transformation. */
@Composable
internal fun SourceSignalCard(audioFormat: AudioFormat, telemetry: AudioTelemetry) {
    val diagnostics = telemetry.bitPerfectDiagnostics
    val stream = telemetry.streamInfo
    val bluetooth = diagnostics?.outputRouteKind == OutputRouteKind.BLUETOOTH
    val usb = diagnostics?.outputRouteKind == OutputRouteKind.USB || diagnostics?.isDirectUsbBypass == true
    val quality = stringResource(
        if (audioFormat.isLossless) R.string.telemetry_source_lossless else R.string.telemetry_source_lossy
    )
    val line = if (outputVerdict(telemetry) == AudioPathStatus.DIRECT_BIT_PERFECT) {
        AudiophilePrimary
    } else Color.White.copy(alpha = 0.26f)

    Column(Modifier.padding(horizontal = 22.dp)) {
        Text(
            stringResource(R.string.telemetry_section_signal),
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = paddingSmall),
        )
        SignalStage(
            icon = R.drawable.ic_signal_source,
            title = stringResource(R.string.telemetry_pipeline_source),
            subtitle = if (audioFormat.codec == AudioCodec.UNKNOWN) stringResource(R.string.telemetry_unavailable)
                else listOfNotNull(
                    audioFormat.codec.displayName, quality,
                    formatChannelCount(audioFormat.channelCount).takeIf { audioFormat.channelCount > 0 },
                ).joinToString(" · "),
            value = if (stream is OutputStreamInfo.Dsd) formatDsdRate(stream.sourceDsdRate)
                else formatPcmShape(audioFormat.bitDepth, audioFormat.sampleRateHz),
            line = line,
            first = true,
        )
        SignalStage(
            icon = R.drawable.ic_signal_engine,
            title = stringResource(R.string.telemetry_pipeline_engine),
            subtitle = playbackEngineLabel(telemetry),
            value = outputPipelineLabel(stream),
            line = line,
        )
        SignalStage(
            icon = R.drawable.ic_signal_dsp,
            title = stringResource(R.string.telemetry_pipeline_processing),
            value = activeProcessingLabel(telemetry),
            line = line,
        )
        SignalStage(
            icon = R.drawable.ic_signal_resampler,
            title = stringResource(R.string.telemetry_resampler),
            value = resamplerPathLabel(telemetry),
            line = line,
        )
        SignalStage(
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
            value = if (bluetooth) null else outputPipelineShape(stream),
            line = line,
            last = true,
        )
    }
}

private val StageDiameter = 40.dp

/** The connector spans the measured row, so wrapped device names never break the line. */
@Composable
private fun SignalStage(
    @DrawableRes icon: Int,
    title: String,
    value: String?,
    line: Color,
    subtitle: String = "",
    first: Boolean = false,
    last: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .drawBehind {
                val radius = StageDiameter.toPx() / 2
                val x = if (layoutDirection == LayoutDirection.Ltr) radius else size.width - radius
                if (!first) drawLine(line, Offset(x, 0f), Offset(x, center.y - radius), 2.dp.toPx())
                if (!last) drawLine(line, Offset(x, center.y + radius), Offset(x, size.height), 2.dp.toPx())
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(paddingSMedium),
    ) {
        Box(
            Modifier.size(StageDiameter),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(icon), null, tint = Color.White,
                modifier = Modifier.size(StageDiameter)
                    .background(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.2f), AudiophileGlassHighlight)), CircleShape)
                    .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.5f), AudiophileGlassHighlight)), CircleShape)
                    .padding(9.dp),
            )
        }
        BoxWithConstraints(Modifier.weight(1f)) {
            val valueWidth = maxWidth * 0.55f
            val stacked = maxWidth < 232.dp * LocalDensity.current.fontScale
            Column(
                Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(vertical = 10.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(title, Modifier.weight(1f), color = Color.White,
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (!stacked && value != null) {
                        Text(value, Modifier.widthIn(max = valueWidth),
                            color = AudiophileOnSurface, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (subtitle.isNotBlank()) {
                    Text(subtitle, color = AudiophileOnSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                }
                if (stacked && value != null) {
                    Text(value, color = AudiophileOnSurface, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (!last) HorizontalDivider(Modifier.align(Alignment.BottomCenter), color = AudiophileGlassHighlight)
        }
    }
}

@Composable
private fun playbackEngineLabel(telemetry: AudioTelemetry): String = if (
    telemetry.isAudiophileEngineActive
) {
    stringResource(R.string.telemetry_pipeline_audiophile_engine)
} else {
    stringResource(R.string.telemetry_pipeline_android_engine)
}

@Composable
private fun resamplerPathLabel(telemetry: AudioTelemetry): String = when {
    telemetry.isSoxrActive -> stringResource(R.string.telemetry_resampler_sox)
    telemetry.bitPerfectDiagnostics?.isDirectUsbBypass == true -> stringResource(R.string.telemetry_resampler_native)
    else -> stringResource(R.string.telemetry_resampler_android_system)
}

@Composable
private fun engineOutputDestinationLabel(telemetry: AudioTelemetry): String = stringResource(
    if (telemetry.bitPerfectDiagnostics?.isDirectUsbBypass == true) {
        R.string.telemetry_pipeline_sent_to_dac
    } else {
        R.string.telemetry_pipeline_sent_to_android
    }
)
