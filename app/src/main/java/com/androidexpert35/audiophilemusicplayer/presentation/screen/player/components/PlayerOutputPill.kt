package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioPathStatus
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.BitPerfectDiagnostics
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputRouteKind
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.TelemetryStatus
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileGlassBorder
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/**
 * Flat glass pill naming the active audio output and its verified path, e.g.
 * `USB DAC · Bit-perfect`. Tapping it opens the audio telemetry sheet, whose output
 * hardware card has the details.
 *
 * ## Telemetry isolation
 * [telemetryState] is read **only here** (and in [PlayerSignalLine]), so route and
 * status changes recompose just this pill.
 *
 * The pill is 36 dp tall; Compose extends its touch area to the 48 dp minimum.
 *
 * @param telemetryState Live telemetry [State], read inside this composable.
 * @param onClick Callback opening the telemetry sheet.
 * @param modifier Optional [Modifier] for the pill.
 */
@Composable
internal fun PlayerOutputPill(
    telemetryState: State<AudioTelemetry>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val telemetry = telemetryState.value
    val route = PlayerOutputRoute.from(telemetry)
    val status = PlayerPathStatus.from(telemetry)

    val routeLabel = stringResource(
        when (route) {
            PlayerOutputRoute.USB_DAC -> R.string.player_output_usb_dac
            PlayerOutputRoute.BLUETOOTH -> R.string.player_output_bluetooth
            PlayerOutputRoute.WIRED -> R.string.player_output_wired
            PlayerOutputRoute.BUILT_IN -> R.string.player_output_speaker
            PlayerOutputRoute.GENERIC -> R.string.telemetry_output_device_fallback
        }
    )
    val statusLabel = when (status) {
        PlayerPathStatus.BIT_PERFECT -> stringResource(R.string.telemetry_bit_perfect)
        PlayerPathStatus.DIRECT -> stringResource(R.string.telemetry_path_status_direct)
        PlayerPathStatus.NONE -> null
    }
    val description = stringResource(
        R.string.cd_player_output,
        listOfNotNull(routeLabel, statusLabel).joinToString(", ")
    )
    val shape = RoundedCornerShape(PlayerLayoutTokens.PillHeight / 2)
    val textStyle = MaterialTheme.typography.labelLarge.copy(
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.sp,
    )

    Row(
        modifier = modifier
            .height(PlayerLayoutTokens.PillHeight)
            .clip(shape)
            .background(
                MaterialTheme.colorScheme.surfaceContainer.copy(alpha = PlayerLayoutTokens.PillBackgroundAlpha)
            )
            .border(PlayerLayoutTokens.PillBorder, AudiophileGlassBorder, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(horizontal = PlayerLayoutTokens.PillPaddingHorizontal),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PlayerLayoutTokens.PillGap),
    ) {
        Icon(
            imageVector = when (route) {
                PlayerOutputRoute.USB_DAC -> Icons.Rounded.Usb
                PlayerOutputRoute.BLUETOOTH -> Icons.Rounded.Bluetooth
                PlayerOutputRoute.WIRED -> Icons.Rounded.Headphones
                PlayerOutputRoute.BUILT_IN -> Icons.Rounded.Speaker
                PlayerOutputRoute.GENERIC -> Icons.Rounded.GraphicEq
            },
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(PlayerLayoutTokens.PillIcon),
        )
        Text(
            text = routeLabel,
            style = textStyle,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            // The row's description already reads route and status.
            modifier = Modifier
                .weight(1f, fill = false)
                .clearAndSetSemantics {},
        )
        statusLabel?.let {
            Text(
                text = "· $it",
                style = textStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    }
}

@Preview(name = "Output pill — USB DAC bit-perfect", showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun PlayerOutputPillPreview() {
    AudiophileMusicPlayerTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            PlayerOutputPill(
                telemetryState = remember {
                    mutableStateOf(
                        AudioTelemetry(
                            isDirectPlayback = TelemetryStatus.ACTIVE,
                            isBitPerfect = TelemetryStatus.ACTIVE,
                            bitPerfectDiagnostics = BitPerfectDiagnostics(
                                pathStatus = AudioPathStatus.DIRECT_BIT_PERFECT,
                                outputRouteKind = OutputRouteKind.USB,
                            ),
                        )
                    )
                },
                onClick = {},
            )
        }
    }
}
