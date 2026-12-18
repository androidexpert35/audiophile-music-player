package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.telemetrydialog.AudioTelemetryDialog

/** Shares one signal-path sheet between the format label and waveform button. */
@Composable
internal fun PlayerTelemetrySection(
    audioFormat: AudioFormat,
    telemetryState: State<AudioTelemetry>,
    fallbackBitrateKbps: Int,
    albumId: Long = 0L,
    content: @Composable (openDetails: () -> Unit) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    content { showDialog = true }

    if (showDialog) {
        // Read telemetryState.value here: it is already subscribed in AudioInfoRow so
        // reading it in the sheet does not create an additional subscriber scope.
        AudioTelemetryDialog(
            audioFormat = audioFormat,
            telemetry = telemetryState.value,
            fallbackBitrateKbps = fallbackBitrateKbps,
            albumId = albumId,
            onDismiss = { showDialog = false }
        )
    }
}

