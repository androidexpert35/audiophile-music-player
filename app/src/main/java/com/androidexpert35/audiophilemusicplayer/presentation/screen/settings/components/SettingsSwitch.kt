package com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimary

/**
 * Editorial switch: teal track with a dark thumb when on, #303848 track with a grey thumb when
 * off, no outline. While [inProgress] it is disabled and a spinner turns behind it, exactly as
 * the former `AudiophileEngineToggleCard` did during an engine hot-swap.
 *
 * @param checked Current value.
 * @param onCheckedChange Invoked with the new value when the user flips the switch.
 * @param modifier Optional [Modifier] for the 52 × 32 dp visual track.
 * @param contentDescription Accessible name read with the switch state (usually the card title).
 * @param inProgress Whether a change is being applied; disables the switch.
 * @param enabled False when the setting cannot be changed right now.
 */
@Composable
internal fun SettingsSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    inProgress: Boolean = false,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier.size(SettingsEditorialTokens.SwitchWidth, SettingsEditorialTokens.SwitchHeight),
        contentAlignment = Alignment.Center,
    ) {
        if (inProgress) {
            CircularProgressIndicator(
                modifier = Modifier.size(SettingsEditorialTokens.SwitchProgressSize),
                strokeWidth = SettingsEditorialTokens.SwitchProgressStroke,
            )
        }
        // Reserve only the mockup's visual height. Compose extends the interactive
        // target outside the track, without pushing the description down.
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
            Switch(
                checked = checked,
                enabled = enabled && !inProgress,
                onCheckedChange = onCheckedChange,
                // Material uses a 24 dp thumb in both states when thumb content is present.
                thumbContent = { Spacer(Modifier.size(SwitchDefaults.IconSize)) },
                modifier = if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                },
                colors = SwitchDefaults.colors(
                    checkedTrackColor = AudiophilePrimary,
                    checkedThumbColor = LibraryEditorialTokens.OnTeal,
                    checkedBorderColor = Color.Transparent,
                    uncheckedTrackColor = SettingsEditorialTokens.SwitchTrackOff,
                    uncheckedThumbColor = SettingsEditorialTokens.SwitchThumbOff,
                    uncheckedBorderColor = Color.Transparent,
                ),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun SettingsSwitchPreview() {
    AudiophileMusicPlayerTheme {
        Column {
            SettingsSwitch(checked = true, onCheckedChange = {})
            SettingsSwitch(checked = false, onCheckedChange = {})
            SettingsSwitch(checked = true, onCheckedChange = {}, inProgress = true)
        }
    }
}
