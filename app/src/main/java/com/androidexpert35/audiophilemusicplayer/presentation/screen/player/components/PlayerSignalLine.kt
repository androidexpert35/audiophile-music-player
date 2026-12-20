package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.QualityBadge
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/**
 * Shows the current file's encoded format below its title, with access to audio details.
 *
 * The visual row is 28 dp tall; Compose extends its touch area to the 48 dp minimum.
 *
 * @param audioFormat File-level format of the current track.
 * @param bitrateKbps Indexed encoded bitrate in kbps, when available.
 * @param onClick Callback opening the live audio details sheet.
 * @param modifier Optional [Modifier] for the row.
 */
@Composable
internal fun PlayerSignalLine(
    audioFormat: AudioFormat,
    bitrateKbps: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spec = remember(audioFormat, bitrateKbps) {
        PlayerSignalLineFormatter.build(audioFormat, bitrateKbps)
    }
    if (spec.tag == null && spec.formatText.isEmpty()) return

    val tagLabel = when (val tag = spec.tag) {
        PlayerQualityTag.HiRes -> stringResource(R.string.player_hires_tag)
        is PlayerQualityTag.Dsd -> tag.rateLabel
        null -> null
    }
    val summary = listOfNotNull(tagLabel, spec.formatText.ifEmpty { null }).joinToString(", ")
    val detailsDescription = stringResource(R.string.cd_audio_info) + ": " + summary
    Row(
        modifier = modifier
            .heightIn(min = PlayerLayoutTokens.SignalMinHeight)
            .clip(MaterialTheme.shapes.extraSmall)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = detailsDescription },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PlayerLayoutTokens.SignalGap),
    ) {
        spec.tag?.let { QualityBadge(tag = it) }
        Text(
            text = spec.formatText,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = PlayerLayoutTokens.SignalTextSize,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.sp,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

@Preview(name = "Source — Hi-Res FLAC", showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun PlayerSignalLineLosslessPreview() {
    AudiophileMusicPlayerTheme {
        PlayerSignalLine(
            audioFormat = AudioFormat(96_000, 24, 2, AudioCodec.FLAC, true),
            bitrateKbps = null,
            onClick = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(name = "Source — DSD128", showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun PlayerSignalLineDsdPreview() {
    AudiophileMusicPlayerTheme {
        PlayerSignalLine(
            audioFormat = AudioFormat(5_644_800, 1, 2, AudioCodec.DSD_128, true),
            bitrateKbps = null,
            onClick = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(name = "Source — lossy MP3", showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun PlayerSignalLineLossyPreview() {
    AudiophileMusicPlayerTheme {
        PlayerSignalLine(
            audioFormat = AudioFormat(44_100, 16, 2, AudioCodec.MP3, false),
            bitrateKbps = 320,
            onClick = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}
