package com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/**
 * Settings card for the Hi-Res Dynamic Remaster engine, drawn as a [SettingsToggleCard].
 *
 * Activates a 96 kHz oversampling + upward dynamic expansion pipeline for lossless sources
 * (FLAC, WAV, ALAC). Lossy sources are completely unaffected regardless of this toggle.
 *
 * @param enabled Current persisted toggle value.
 * @param isActive Whether the remaster stage is processing the current track, from telemetry
 *   (`SueStatus.isHiResRemasterActive`); shows the live status pill.
 * @param onInfoClick Invoked when the user requests the technical explanation dialog.
 * @param onToggle Invoked with the new preference value when the user flips the switch.
 * @param modifier Optional [Modifier] for the card.
 */
@Composable
fun HiResRemasterCard(
    enabled: Boolean,
    isActive: Boolean,
    onInfoClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val descriptionText = if (enabled) {
        stringResource(R.string.settings_hires_remaster_enabled_description)
    } else {
        stringResource(R.string.settings_hires_remaster_disabled_description)
    }

    SettingsToggleCard(
        title = stringResource(R.string.settings_hires_remaster_title),
        description = descriptionText,
        checked = enabled,
        onCheckedChange = onToggle,
        infoLabel = stringResource(R.string.settings_dsp_how_it_works),
        onInfoClick = onInfoClick,
        infoContentDescription = stringResource(R.string.cd_open_hires_remaster_info),
        statusContent = if (isActive) {
            { SettingsStatusPill(text = stringResource(R.string.settings_hires_remaster_status_active)) }
        } else {
            null
        },
        modifier = modifier,
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10, name = "Hi-Res Remaster – active")
@Composable
private fun HiResRemasterCardEnabledPreview() {
    AudiophileMusicPlayerTheme {
        HiResRemasterCard(enabled = true, isActive = true, onInfoClick = {}, onToggle = {})
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10, name = "Hi-Res Remaster – disabled")
@Composable
private fun HiResRemasterCardDisabledPreview() {
    AudiophileMusicPlayerTheme {
        HiResRemasterCard(enabled = false, isActive = false, onInfoClick = {}, onToggle = {})
    }
}
