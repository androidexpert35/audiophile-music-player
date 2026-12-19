package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.telemetrydialog.AudioTelemetryDialog

/**
 * Shows the audio telemetry sheet opened from the signal line or the output pill.
 *
 * Both triggers share one visibility [State]. It is created by `PlayerContent` but read
 * only here, so opening or closing the sheet — and the telemetry ticks it shows while
 * open — recompose this host alone.
 *
 * @param visible Visibility [State], read inside this composable.
 * @param audioFormat File-level format of the current track.
 * @param telemetryState Live telemetry [State], read only while the sheet is visible.
 * @param fallbackBitrateKbps Estimated bitrate shown before runtime telemetry.
 * @param albumId MediaStore album id used for the sheet's blurred artwork backdrop.
 * @param onDismiss Callback hiding the sheet.
 */
@Composable
internal fun PlayerTelemetrySheetHost(
    visible: State<Boolean>,
    audioFormat: AudioFormat,
    telemetryState: State<AudioTelemetry>,
    fallbackBitrateKbps: Int,
    albumId: Long,
    onDismiss: () -> Unit,
) {
    if (visible.value) {
        AudioTelemetryDialog(
            audioFormat = audioFormat,
            telemetry = telemetryState.value,
            fallbackBitrateKbps = fallbackBitrateKbps,
            albumId = albumId,
            onDismiss = onDismiss
        )
    }
}
