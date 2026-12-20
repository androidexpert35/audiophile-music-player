package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.telemetrydialog

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputStreamInfo
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileTertiary

/**
 * DSD-only section shown when the active stream comes from a DSD source: source format,
 * rate family, output mode, then either the effective rate or the PCM carrier.
 *
 * The DSD source rate is kept apart from the DoP carrier and from converted PCM output.
 *
 * @param stream Active DSD stream telemetry.
 * @param modifier Optional [Modifier] for the section column.
 */
@Composable
internal fun DsdPlaybackInfoSection(stream: OutputStreamInfo.Dsd, modifier: Modifier = Modifier) {
    Column(modifier) {
        TelemetrySectionHeader(stringResource(R.string.settings_dsd_section_title))
        Spacer(Modifier.height(TelemetryEditorialTokens.SectionContentGap))
        TelemetryValueRow(
            label = stringResource(R.string.telemetry_dsd_source_format),
            value = stream.sourceContainer ?: stringResource(R.string.telemetry_unavailable),
            style = TelemetryValueStyle.MONO,
        )
        TelemetryValueRow(
            label = stringResource(R.string.telemetry_dsd_rate),
            value = formatDsdRate(stream.sourceDsdRate),
            style = TelemetryValueStyle.BADGE,
        )
        TelemetryValueRow(
            label = stringResource(R.string.telemetry_dsd_output_mode),
            value = formatDsdOutputMode(mode = stream.outputMode, isResampled = stream.isResampled),
            style = TelemetryValueStyle.BADGE,
            badgeColor = if (stream.isResampled) AudiophileOnSurfaceVariant else AudiophileTertiary,
        )
        val pcm = stream.pcmOutput
        if (pcm == null) {
            TelemetryValueRow(
                label = stringResource(R.string.telemetry_dsd_effective_rate),
                value = formatDsdRate(stream.sourceDsdRate),
                style = TelemetryValueStyle.MONO,
            )
        } else {
            TelemetryValueRow(
                label = stringResource(
                    if (stream.isDoP) R.string.telemetry_dop_pcm_rate else R.string.telemetry_dop_carrier
                ),
                value = formatDopCarrier(bitDepth = pcm.bitDepth, sampleRateHz = pcm.sampleRateHz),
                style = TelemetryValueStyle.MONO,
            )
        }
        if (stream.isResampled) {
            Text(
                text = stringResource(R.string.telemetry_resampled_dsd_note),
                style = telemetryTextStyle(
                    TelemetryEditorialTokens.DsdNoteSize,
                    TelemetryEditorialTokens.DsdNoteLineHeight,
                ),
                color = AudiophileOnSurfaceVariant,
                modifier = Modifier.padding(top = TelemetryEditorialTokens.DsdNoteTopGap),
            )
        }
    }
}
