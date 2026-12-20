package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.telemetrydialog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioPathStatus
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileSecondary

/** Test tag of the Bluetooth note box. */
internal const val TelemetryBluetoothNoteTag = "telemetry_bluetooth_note"

/**
 * "Technical details" disclosure for local routes: routing tier, output device, direct
 * path and bit-perfect flags. Collapsed by default. Its explanation sentence is shown only
 * when the hero used one of its own sentences, so the same text never appears twice.
 *
 * @param telemetry Current telemetry snapshot; not called for Bluetooth routes.
 * @param modifier Optional [Modifier] for the section.
 * @param initiallyExpanded Whether the section starts open (previews and screenshot tests).
 */
@Composable
internal fun OutputDetailsSection(
    telemetry: AudioTelemetry,
    modifier: Modifier = Modifier,
    initiallyExpanded: Boolean = false,
) {
    val diagnostics = telemetry.bitPerfectDiagnostics
    val pathStatus = outputVerdict(telemetry)
    val bitPerfectRoute = pathStatus == AudioPathStatus.DIRECT_BIT_PERFECT
    TelemetryDisclosure(
        title = stringResource(R.string.telemetry_output_details),
        modifier = modifier,
        initiallyExpanded = initiallyExpanded,
    ) {
        if (heroSentenceRes(telemetry) != null) {
            Text(
                text = standardOutputExplanation(pathStatus),
                style = telemetryTextStyle(
                    TelemetryEditorialTokens.DetailsSentenceSize,
                    TelemetryEditorialTokens.DetailsSentenceLineHeight,
                ),
                color = AudiophileOnSurfaceVariant,
                modifier = Modifier.padding(bottom = TelemetryEditorialTokens.DetailsSentenceBottomGap),
            )
        }
        TelemetryValueRow(
            label = stringResource(R.string.telemetry_diagnostic_routing_tier),
            value = pathStatus.toDisplayLabel(),
        )
        diagnostics?.activeDeviceName?.takeIf { it.isNotBlank() }?.let { device ->
            TelemetryValueRow(
                label = stringResource(R.string.telemetry_diagnostic_output_device),
                value = device,
            )
        }
        TelemetryStatusRow(
            label = stringResource(R.string.telemetry_direct_playback),
            kind = TelemetryStatusKind.DIRECT_PLAYBACK,
            activeStatus = telemetry.isDirectPlayback,
            isBitPerfectRoute = bitPerfectRoute,
        )
        TelemetryStatusRow(
            label = stringResource(R.string.telemetry_bit_perfect),
            kind = TelemetryStatusKind.BIT_PERFECT,
            activeStatus = telemetry.isBitPerfect,
            isBitPerfectRoute = bitPerfectRoute,
        )
    }
}

/**
 * Lavender note shown on Bluetooth instead of routing diagnostics: a bit-perfect path
 * needs a USB DAC, because Bluetooth always re-encodes the signal.
 *
 * @param modifier Optional [Modifier] for the note box.
 */
@Composable
internal fun BluetoothNote(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(TelemetryEditorialTokens.NoteCorner)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag(TelemetryBluetoothNoteTag)
            .semantics(mergeDescendants = true) {}
            .background(AudiophileSecondary.copy(alpha = TelemetryEditorialTokens.NoteFillAlpha), shape)
            .border(
                TelemetryEditorialTokens.StrokeWidth,
                AudiophileSecondary.copy(alpha = TelemetryEditorialTokens.NoteBorderAlpha),
                shape,
            )
            .padding(
                horizontal = TelemetryEditorialTokens.NoteHorizontalPadding,
                vertical = TelemetryEditorialTokens.NoteVerticalPadding,
            ),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(TelemetryEditorialTokens.NoteGap),
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = AudiophileSecondary,
            modifier = Modifier
                .padding(top = TelemetryEditorialTokens.NoteIconTopOffset)
                .size(TelemetryEditorialTokens.NoteIconSize),
        )
        Text(
            text = stringResource(R.string.telemetry_bluetooth_note),
            style = telemetryTextStyle(
                TelemetryEditorialTokens.NoteTextSize,
                TelemetryEditorialTokens.NoteTextLineHeight,
            ),
            color = AudiophileOnSurfaceVariant,
        )
    }
}
