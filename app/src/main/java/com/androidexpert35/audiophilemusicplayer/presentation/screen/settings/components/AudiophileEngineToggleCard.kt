package com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/**
 * Modalità audiofilo toggle of the "Motore audio e DSP" page, drawn as a [SettingsToggleCard].
 *
 * @param enabled Current switch value.
 * @param inProgress Whether the runtime engine is currently hot-swapping.
 * @param onToggle Invoked with the new value when the user flips the switch.
 * @param modifier Optional [Modifier] for the card.
 */
@Composable
fun AudiophileEngineToggleCard(
    enabled: Boolean,
    inProgress: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val supportingText = when {
        inProgress && enabled -> stringResource(R.string.settings_audiophile_mode_switching_disabled)
        inProgress && !enabled -> stringResource(R.string.settings_audiophile_mode_switching_enabled)
        enabled -> stringResource(R.string.settings_audiophile_mode_enabled_description)
        else -> stringResource(R.string.settings_audiophile_mode_disabled_description)
    }

    SettingsToggleCard(
        title = stringResource(R.string.settings_audiophile_mode_title),
        description = supportingText,
        checked = enabled,
        onCheckedChange = onToggle,
        inProgress = inProgress,
        modifier = modifier,
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10, name = "Audiophile – on")
@Composable
private fun AudiophileEngineToggleCardOnPreview() {
    AudiophileMusicPlayerTheme {
        AudiophileEngineToggleCard(enabled = true, inProgress = false, onToggle = {})
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10, name = "Audiophile – switching")
@Composable
private fun AudiophileEngineToggleCardSwitchingPreview() {
    AudiophileMusicPlayerTheme {
        AudiophileEngineToggleCard(enabled = false, inProgress = true, onToggle = {})
    }
}
