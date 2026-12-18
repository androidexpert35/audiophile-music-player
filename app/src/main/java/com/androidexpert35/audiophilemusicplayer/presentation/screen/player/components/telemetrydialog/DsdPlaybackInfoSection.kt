package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.telemetrydialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputStreamInfo
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileGlassHighlight
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant
import com.androidexpert35.audiophilemusicplayer.presentation.theme.HiResGold
import com.androidexpert35.audiophilemusicplayer.presentation.theme.paddingMedium
import com.androidexpert35.audiophilemusicplayer.presentation.theme.paddingSmall
import com.kyant.backdrop.Backdrop

/**
 * DSD-only playback details shown when the active stream uses a DSD transport tier.
 *
 * This restores the specialized DSD visibility without reintroducing a generic,
 * redundant signal-path card for PCM playback.
 *
 * @param backdrop Shared artwork behind the telemetry sheet.
 * @param stream Active DSD stream telemetry to render.
 */
@Composable
internal fun DsdPlaybackInfoSection(stream: OutputStreamInfo.Dsd, backdrop: Backdrop) {
    TelemetrySection(backdrop) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = paddingMedium),
            verticalArrangement = Arrangement.spacedBy(paddingSmall),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(paddingSmall),
            ) {
                Icon(Icons.Outlined.GraphicEq, contentDescription = null, tint = HiResGold)
                Text(
                    text = stringResource(R.string.settings_dsd_section_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
            HorizontalDivider(color = AudiophileGlassHighlight)
            TelemetryValueRow(
                label = stringResource(R.string.telemetry_dsd_source_format),
                value = stream.sourceContainer ?: stringResource(R.string.telemetry_unavailable),
            )
            TelemetryValueRow(
                label = stringResource(R.string.telemetry_dsd_rate),
                value = formatDsdRate(stream.sourceDsdRate),
                badge = true,
                badgeColor = HiResGold,
            )
            TelemetryValueRow(
                label = stringResource(R.string.telemetry_dsd_output_mode),
                value = formatDsdOutputMode(
                    mode = stream.outputMode,
                    isResampled = stream.isResampled,
                ),
                badge = true,
                badgeColor = if (stream.isResampled) AudiophileOnSurfaceVariant else HiResGold,
            )
            if (stream.pcmOutput == null) {
                TelemetryValueRow(
                    label = stringResource(R.string.telemetry_dsd_effective_rate),
                    value = formatDsdRate(stream.sourceDsdRate),
                )
            }
            stream.pcmOutput?.let { pcm ->
                TelemetryValueRow(
                    label = stringResource(
                        if (stream.isDoP) R.string.telemetry_dop_pcm_rate else R.string.telemetry_dop_carrier
                    ),
                    value = formatDopCarrier(
                        bitDepth = pcm.bitDepth,
                        sampleRateHz = pcm.sampleRateHz,
                    ),
                )
            }
            if (stream.isResampled) {
                Text(
                    text = stringResource(R.string.telemetry_resampled_dsd_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = AudiophileOnSurfaceVariant,
                )
            }
        }
    }
}
