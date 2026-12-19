package com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.SueStatus
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/**
 * Settings card for the Sonic Upscaling Enhancer (SUE), drawn as a [SettingsToggleCard].
 *
 * The subtitle reflects the real runtime state: disabled, actively enhancing a
 * lossy source, or intentionally inactive because the current track is lossless. While a
 * track is loaded, its codec, profile and any failure show as live status pills.
 *
 * @param enabled Current persisted toggle value.
 * @param sueStatus Real-time SUE status emitted by telemetry, or `null` when no
 *   track is loaded or the standard engine is active.
 * @param onInfoClick Invoked when the user requests the technical explanation dialog.
 * @param onToggle Invoked with the new preference value when the user flips the switch.
 * @param modifier Optional [Modifier] for the card.
 */
@Composable
fun SueEnhancerCard(
    enabled: Boolean,
    sueStatus: SueStatus?,
    onInfoClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val descriptionText = when {
        !enabled -> stringResource(R.string.settings_sue_disabled_description)
        sueStatus == null -> stringResource(R.string.settings_sue_enabled_idle_description)
        !sueStatus.isLossy -> stringResource(R.string.settings_sue_enabled_lossless_description)
        sueStatus.isActive -> stringResource(R.string.settings_sue_enabled_lossy_description)
        !sueStatus.isProvisioned -> stringResource(R.string.settings_sue_unavailable_description)
        sueStatus.intensityProfile.equals("BYPASS", ignoreCase = true) ->
            stringResource(R.string.settings_sue_enabled_bypass_description)
        else -> stringResource(R.string.settings_sue_enabled_idle_description)
    }

    SettingsToggleCard(
        title = stringResource(R.string.settings_sue_title),
        description = descriptionText,
        checked = enabled,
        onCheckedChange = onToggle,
        infoLabel = stringResource(R.string.settings_dsp_how_it_works),
        onInfoClick = onInfoClick,
        infoContentDescription = stringResource(R.string.cd_open_lossy_restorer_info),
        statusContent = sueStatus?.let { status ->
            {
                SettingsStatusPill(
                    text = stringResource(
                        R.string.settings_sue_status_codec,
                        status.codecDisplayName.ifBlank { stringResource(R.string.common_unknown) },
                    ),
                )
                SettingsStatusPill(
                    text = stringResource(
                        R.string.settings_sue_status_profile,
                        status.intensityProfile.ifBlank { stringResource(R.string.common_unknown) },
                    ),
                )
                status.failureReason?.takeIf { it.isNotBlank() }?.let { failureReason ->
                    SettingsStatusPill(
                        text = failureReason,
                        dotColor = MaterialTheme.colorScheme.error,
                        textColor = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        modifier = modifier,
    )
}

private class SueCardPreviewProvider : PreviewParameterProvider<Pair<Boolean, SueStatus?>> {
    override val values = sequenceOf(
        true to SueStatus(
            isEnabled = true,
            isActive = true,
            isLossy = true,
            isProvisioned = true,
            intensityProfile = "MODERATE",
            codecDisplayName = "AAC",
        ),
        true to SueStatus(
            isEnabled = true,
            isActive = false,
            isLossy = false,
            isProvisioned = true,
            intensityProfile = "BYPASS",
            codecDisplayName = "FLAC",
        ),
        true to SueStatus(
            isEnabled = true,
            isActive = false,
            isLossy = true,
            isProvisioned = false,
            intensityProfile = "MODERATE",
            codecDisplayName = "MP3",
        ),
        false to null,
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun SueEnhancerCardPreview(
    @PreviewParameter(SueCardPreviewProvider::class) state: Pair<Boolean, SueStatus?>,
) {
    AudiophileMusicPlayerTheme {
        SueEnhancerCard(
            enabled = state.first,
            sueStatus = state.second,
            onInfoClick = {},
            onToggle = {},
        )
    }
}

