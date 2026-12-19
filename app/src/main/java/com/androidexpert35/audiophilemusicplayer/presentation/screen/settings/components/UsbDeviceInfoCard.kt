package com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.UsbAudioStatus
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.PillButton
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.PillButtonStyle
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimary

/**
 * Card showing the currently connected USB DAC and permission state.
 *
 * @param status Current direct USB audio readiness snapshot.
 * @param isUsbPlaybackActive Whether playback telemetry confirms that the
 *   audiophile pipeline is actively sending audio to USB, whether processed or
 *   unprocessed.
 * @param activePlaybackDeviceName Runtime USB device name reported by
 *   telemetry, used when discovery state is stale.
 * @param isRefreshInProgress Whether a manual USB rescan is currently running.
 * @param onRefresh Invoked when the user wants to retry USB DAC discovery.
 * @param onRequestPermission Invoked when the user wants to show the USB host
 *   permission prompt for the active DAC.
 * @param modifier Optional [Modifier] for the card.
 */
@Composable
fun UsbDeviceInfoCard(
    status: UsbAudioStatus,
    isUsbPlaybackActive: Boolean,
    activePlaybackDeviceName: String?,
    isRefreshInProgress: Boolean,
    onRefresh: () -> Unit,
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = activePlaybackDeviceName
        ?.takeIf { isUsbPlaybackActive }
        ?: status.activeDeviceName
        ?: stringResource(
            if (isUsbPlaybackActive) {
                R.string.settings_usb_device_active
            } else {
                R.string.settings_usb_device_none
            }
        )
    val supportingText = when {
        isUsbPlaybackActive -> stringResource(R.string.settings_usb_device_playback_active)
        status.isDirectOutputReady -> stringResource(R.string.settings_usb_device_ready)
        status.isDeviceConnected && status.isPermissionGranted && !status.isDirectUsbTransportSupported ->
            stringResource(R.string.settings_usb_device_not_supported)
        status.isDeviceConnected && !status.isPermissionGranted ->
            stringResource(R.string.settings_usb_device_permission_required)
        status.isDeviceConnected -> stringResource(R.string.settings_usb_device_connected)
        else -> stringResource(R.string.settings_usb_device_disconnected)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .settingsCardSurface()
            .padding(SettingsEditorialTokens.ToggleCardPadding),
    ) {
        Text(
            text = stringResource(R.string.settings_usb_device_title).uppercase(),
            fontSize = SettingsEditorialTokens.OverlineSize,
            fontWeight = FontWeight.Bold,
            letterSpacing = SettingsEditorialTokens.OverlineLetterSpacing,
            color = SettingsEditorialTokens.SubtitleColor,
        )
        Row(
            modifier = Modifier.padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(SettingsEditorialTokens.StatusPillDotSize)
                    .background(
                        if (status.isDeviceConnected || isUsbPlaybackActive) {
                            AudiophilePrimary
                        } else {
                            SettingsEditorialTokens.CaptionColor
                        },
                        CircleShape,
                    ),
            )
            Text(
                text = title,
                style = TextStyle(
                    fontSize = SettingsEditorialTokens.ToggleTitleSize,
                    lineHeight = SettingsEditorialTokens.ToggleTitleLineHeight,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = supportingText,
            style = TextStyle(
                fontSize = SettingsEditorialTokens.ToggleDescriptionSize,
                lineHeight = SettingsEditorialTokens.ToggleDescriptionLineHeight,
            ),
            color = SettingsEditorialTokens.SubtitleColor,
            modifier = Modifier.padding(top = SettingsEditorialTokens.ToggleDescriptionGap),
        )
        val showRefresh = !status.isDeviceConnected && !isUsbPlaybackActive
        val showPermission = status.isDeviceConnected && !status.isPermissionGranted
        if (showRefresh || showPermission) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = SettingsEditorialTokens.StatusPillTopGap),
                horizontalArrangement = Arrangement.spacedBy(LibraryEditorialTokens.PillGap, Alignment.End),
            ) {
                if (showRefresh) {
                    PillButton(
                        text = stringResource(
                            if (isRefreshInProgress) R.string.settings_usb_refreshing else R.string.settings_usb_refresh
                        ),
                        onClick = onRefresh,
                        style = PillButtonStyle.OUTLINED,
                        compact = true,
                        enabled = !isRefreshInProgress,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    )
                }
                if (showPermission) {
                    PillButton(
                        text = stringResource(R.string.settings_usb_request_permission),
                        onClick = onRequestPermission,
                        style = PillButtonStyle.PRIMARY,
                        compact = true,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10, name = "USB DAC – permission required")
@Composable
private fun UsbDeviceInfoCardPreview() {
    AudiophileMusicPlayerTheme {
        UsbDeviceInfoCard(
            status = UsbAudioStatus(isDeviceConnected = true, activeDeviceName = "FiiO KA17"),
            isUsbPlaybackActive = false,
            activePlaybackDeviceName = null,
            isRefreshInProgress = false,
            onRefresh = {},
            onRequestPermission = {},
        )
    }
}
