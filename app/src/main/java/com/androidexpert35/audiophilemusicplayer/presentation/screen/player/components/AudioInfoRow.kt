package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.presentation.theme.HiResGold

/** Shows the engine output before any system mixer or Bluetooth encoding. */
@Composable
internal fun AudioInfoRow(
    telemetryState: State<AudioTelemetry>,
    onClick: () -> Unit
) {
    // Keep this value read inside the row so telemetry updates stay locally scoped.
    val stream = telemetryState.value.streamInfo
    val label = remember(stream) { AudioInfoFormatter.label(stream) }
    val quality = AudioInfoFormatter.quality(stream)
    val audioInfoDescription = stringResource(R.string.cd_audio_info)
    val color = when (quality) {
        OutputQuality.UNKNOWN, OutputQuality.LOSSY -> Color.White.copy(alpha = 0.73f)
        OutputQuality.LOSSLESS -> Color.White
        OutputQuality.HI_RES -> HiResGold
    }
    Row(
        modifier = Modifier
            .semantics { contentDescription = audioInfoDescription }
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
            color = color,
            maxLines = 1
        )
    }
}
