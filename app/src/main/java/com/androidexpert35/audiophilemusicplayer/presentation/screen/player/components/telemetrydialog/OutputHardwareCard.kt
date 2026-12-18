package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.telemetrydialog

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BluetoothAudio
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioPathStatus
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputRouteKind
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputStreamInfo
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.liquidglass.LiquidGlassTokens
import com.androidexpert35.audiophilemusicplayer.presentation.theme.*
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.shapes.RoundedRectangle

/** Show the engine format alongside the route verdict, never a guessed Bluetooth format. */
@Composable
internal fun OutputHardwareCard(telemetry: AudioTelemetry, backdrop: Backdrop) {
    val bluetooth = telemetry.bitPerfectDiagnostics?.outputRouteKind == OutputRouteKind.BLUETOOTH
    val verdict = outputVerdict(telemetry)
    val accent = outputAccentColor(telemetry)
    val stream = telemetry.streamInfo
    Box(
        Modifier.padding(horizontal = paddingMedium).fillMaxWidth()
            .drawBackdrop(
                backdrop = backdrop,
                shape = { RoundedRectangle(24.dp) },
                effects = {
                    vibrancy()
                    blur(LiquidGlassTokens.PanelBlur.toPx())
                    lens(
                        refractionHeight = LiquidGlassTokens.PanelLensHeight.toPx(),
                        refractionAmount = LiquidGlassTokens.PanelLensAmount.toPx(),
                        depthEffect = true,
                    )
                },
                highlight = { Highlight.Default },
                onDrawSurface = { drawRect(AudiophileNight.copy(alpha = 0.49f)) },
            ),
    ) {
        Column(Modifier.fillMaxWidth().padding(top = paddingMedium)) {
            Column(
                Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(paddingSSmall),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(paddingSmall),
                ) {
                    if (verdict == AudioPathStatus.DIRECT_BIT_PERFECT) {
                        Icon(painterResource(R.drawable.ic_signal_verified), null, tint = accent)
                    } else {
                        Icon(if (bluetooth) Icons.Outlined.BluetoothAudio else Icons.Outlined.Info, null, tint = accent)
                    }
                    Text(
                        if (bluetooth) stringResource(R.string.telemetry_system_managed)
                        else standardOutputStateLabel(verdict),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                    )
                }
                Text(
                    outputPipelineShape(stream),
                    style = MaterialTheme.typography.displaySmall,
                    color = Color.White,
                )
                Text(
                    when {
                        stream is OutputStreamInfo.Dsd && !stream.isResampled ->
                            formatDsdOutputMode(stream.outputMode)
                        stream == OutputStreamInfo.Unknown -> stringResource(R.string.telemetry_unavailable)
                        else -> stringResource(R.string.telemetry_pipeline_engine_output) + " · PCM"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.78f),
                )
            }
            SignalRibbon()
        }
    }
}

/** Cache the decorative curves at layout size. No sample capture or per-frame animation. */
@Composable
private fun SignalRibbon() {
    Spacer(
        Modifier.padding(top = paddingSmall).fillMaxWidth().height(68.dp).drawWithCache {
            val w = size.width
            val h = size.height
            val ribbon = Path()
            repeat(23) { index ->
                val t = index / 22f
                val bend = t * (1f - t)
                ribbon.moveTo(0f, h * (0.36f + 0.49f * t))
                ribbon.cubicTo(
                    w * (0.15f + bend), h * (1.42f * t - 0.64f),
                    w * 0.36f, h * (1.79f - 1.65f * t),
                    w * (0.53f + 0.15f * t), h * (0.45f + 1.2f * bend),
                )
                ribbon.cubicTo(
                    w * 0.74f, h * (-0.42f + 1.32f * t),
                    w * 0.86f, h * (0.28f + 0.55f * t),
                    w, h * (0.77f - 0.56f * t),
                )
            }
            val ink = Brush.horizontalGradient(
                0f to Color.Transparent, 0.21f to AudiophilePrimary,
                0.48f to AudiophilePrimary.copy(alpha = 0.4f),
                0.73f to AudiophilePrimaryBright, 1f to Color.Transparent,
            )
            val stroke = Stroke(0.5.dp.toPx())
            onDrawBehind { drawPath(ribbon, ink, style = stroke) }
        },
    )
}

/** Keep wireless transport caveats visible and expose routing evidence only for local paths. */
@Composable
internal fun OutputDetails(telemetry: AudioTelemetry) {
    val diagnostics = telemetry.bitPerfectDiagnostics
    val pathStatus = outputVerdict(telemetry)
    val accentColor = outputAccentColor(telemetry)
    if (diagnostics?.outputRouteKind == OutputRouteKind.BLUETOOTH) {
        Text(
            stringResource(R.string.telemetry_bluetooth_summary, outputPipelineShape(telemetry.streamInfo)),
            modifier = Modifier.padding(horizontal = 24.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = AudiophileOnSurfaceVariant,
        )
        return
    }

    ExpandableTelemetryRow(
        modifier = Modifier.padding(horizontal = paddingMedium),
        title = stringResource(R.string.telemetry_output_details),
        accentColor = accentColor,
    ) {
        Text(
            standardOutputExplanation(pathStatus),
            style = MaterialTheme.typography.bodyMedium,
            color = AudiophileOnSurfaceVariant,
        )
        TelemetryValueRow(
            label = stringResource(R.string.telemetry_diagnostic_routing_tier),
            value = pathStatus.toDisplayLabel(),
        )
        diagnostics?.activeDeviceName?.let { device ->
            TelemetryValueRow(
                label = stringResource(R.string.telemetry_diagnostic_output_device),
                value = device,
            )
        }
        TelemetryStatusRow(
            label = stringResource(R.string.telemetry_direct_playback),
            activeStatus = telemetry.isDirectPlayback,
        )
        TelemetryStatusRow(
            label = stringResource(R.string.telemetry_bit_perfect),
            activeStatus = telemetry.isBitPerfect,
        )
    }
}

/** Returns the concise user-facing verdict for a non-Bluetooth output route. */
@Composable
private fun standardOutputStateLabel(pathStatus: AudioPathStatus): String = stringResource(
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
private fun standardOutputExplanation(pathStatus: AudioPathStatus): String = stringResource(
    when (pathStatus) {
        AudioPathStatus.DIRECT_BIT_PERFECT -> R.string.telemetry_output_bit_perfect_explanation
        AudioPathStatus.DIRECT_SUPPORTED -> R.string.telemetry_output_direct_explanation
        AudioPathStatus.OEM_WARNING -> R.string.telemetry_output_direct_review_explanation
        AudioPathStatus.RESAMPLED -> R.string.telemetry_output_android_managed_explanation
        AudioPathStatus.UNKNOWN -> R.string.telemetry_output_checking_explanation
    }
)
