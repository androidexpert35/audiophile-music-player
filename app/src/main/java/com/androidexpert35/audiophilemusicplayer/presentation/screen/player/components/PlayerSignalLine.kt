package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputStreamInfo
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.TelemetryStatus
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.HiResGold

/**
 * One quiet line summarising the signal: quality tag, format and verified path, e.g.
 * `[HI-RES] FLAC · 24-bit / 96 kHz • Bit-perfect`. Tapping it opens the audio
 * telemetry sheet.
 *
 * ## Telemetry isolation
 * [telemetryState] is read **only here** (and in [PlayerOutputPill]), so telemetry ticks
 * recompose this line and nothing else in the player.
 *
 * The visual row is 28 dp tall; Compose extends the touch area of a smaller clickable to
 * the 48 dp minimum touch target without changing the layout.
 *
 * @param audioFormat File-level format of the current track.
 * @param telemetryState Live telemetry [State], read inside this composable.
 * @param fallbackBitrateKbps Estimated bitrate shown for lossy files before telemetry.
 * @param onClick Callback opening the telemetry sheet.
 * @param modifier Optional [Modifier] for the row.
 */
@Composable
internal fun PlayerSignalLine(
    audioFormat: AudioFormat,
    telemetryState: State<AudioTelemetry>,
    fallbackBitrateKbps: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val telemetry = telemetryState.value
    val spec = remember(audioFormat, telemetry, fallbackBitrateKbps) {
        PlayerSignalLineFormatter.build(audioFormat, telemetry, fallbackBitrateKbps)
    }
    val tagLabel = when (val tag = spec.tag) {
        PlayerQualityTag.HiRes -> stringResource(R.string.player_hires_tag)
        is PlayerQualityTag.Dsd -> tag.rateLabel
        null -> null
    }
    val statusLabel = when (spec.pathStatus) {
        PlayerPathStatus.BIT_PERFECT -> stringResource(R.string.telemetry_bit_perfect)
        PlayerPathStatus.DIRECT -> stringResource(R.string.telemetry_path_status_direct)
        PlayerPathStatus.NONE -> null
    }
    // Nothing known about the source yet: no empty, invisible button.
    if (tagLabel == null && spec.formatText.isEmpty() && statusLabel == null) return

    // The description carries the visible summary, so TalkBack reads the format and
    // path status, not only "Audio quality details".
    val detailsDescription = listOfNotNull(
        stringResource(R.string.cd_audio_info),
        listOfNotNull(tagLabel, spec.formatText.ifEmpty { null }, statusLabel)
            .joinToString(", ")
            .ifEmpty { null },
    ).joinToString(": ")

    Row(
        modifier = modifier
            .heightIn(min = PlayerLayoutTokens.SignalMinHeight)
            .clip(MaterialTheme.shapes.extraSmall)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = detailsDescription },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PlayerLayoutTokens.SignalGap),
    ) {
        tagLabel?.let { label ->
            Text(
                text = label,
                style = TextStyle(
                    fontSize = PlayerLayoutTokens.TagTextSize,
                    lineHeight = PlayerLayoutTokens.TagLineHeight,
                    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
                    fontWeight = FontWeight.Bold,
                    letterSpacing = PlayerLayoutTokens.TagLetterSpacing,
                ),
                color = HiResGold,
                maxLines = 1,
                modifier = Modifier
                    .border(
                        width = PlayerLayoutTokens.TagBorder,
                        color = HiResGold.copy(alpha = PlayerLayoutTokens.TagBorderAlpha),
                        shape = RoundedCornerShape(PlayerLayoutTokens.TagCorner),
                    )
                    .padding(
                        horizontal = PlayerLayoutTokens.TagPaddingHorizontal,
                        vertical = PlayerLayoutTokens.TagPaddingVertical,
                    ),
            )
        }

        if (spec.formatText.isNotEmpty()) {
            Text(
                text = spec.formatText,
                style = signalTextStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }

        statusLabel?.let { label ->
            PathStatusLabel(
                text = label,
                color = if (spec.pathStatus == PlayerPathStatus.BIT_PERFECT) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

/** 12 sp medium text shared by the signal line segments. */
@Composable
private fun signalTextStyle(): TextStyle = MaterialTheme.typography.labelLarge.copy(
    fontSize = PlayerLayoutTokens.SignalTextSize,
    fontWeight = FontWeight.Medium,
    letterSpacing = 0.sp,
)

/** A 5 dp dot followed by the path status label, both in [color]. */
@Composable
private fun PathStatusLabel(text: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PlayerLayoutTokens.StatusDotGap),
    ) {
        Box(
            modifier = Modifier
                .size(PlayerLayoutTokens.StatusDot)
                .background(color, CircleShape),
        )
        Text(
            text = text,
            style = signalTextStyle(),
            color = color,
            maxLines = 1,
        )
    }
}

@Preview(name = "Signal — Hi-Res bit-perfect", showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun PlayerSignalLineHiResPreview() {
    AudiophileMusicPlayerTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            PlayerSignalLine(
                audioFormat = AudioFormat(96_000, 24, 2, AudioCodec.FLAC, true),
                telemetryState = remember {
                    mutableStateOf(
                        AudioTelemetry(
                            streamInfo = OutputStreamInfo.Pcm(AudioCodec.FLAC, 96_000, 24, 4_608),
                            isDirectPlayback = TelemetryStatus.ACTIVE,
                            isBitPerfect = TelemetryStatus.ACTIVE,
                        )
                    )
                },
                fallbackBitrateKbps = 4_608,
                onClick = {},
            )
        }
    }
}

@Preview(name = "Signal — lossy MP3", showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun PlayerSignalLineLossyPreview() {
    AudiophileMusicPlayerTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            PlayerSignalLine(
                audioFormat = AudioFormat(44_100, 16, 2, AudioCodec.MP3, false),
                telemetryState = remember { mutableStateOf(AudioTelemetry.IDLE) },
                fallbackBitrateKbps = 320,
                onClick = {},
            )
        }
    }
}
