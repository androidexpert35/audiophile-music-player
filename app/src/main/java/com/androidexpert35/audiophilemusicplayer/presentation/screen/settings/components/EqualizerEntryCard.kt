package com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimary
import com.androidexpert35.audiophilemusicplayer.presentation.theme.LossyGrey

/**
 * Entry to the parametric equalizer: what it is, what it is doing now and its switch. Tapping the
 * card opens the full screen.
 *
 * @param status Live state, shown in a pill.
 * @param isLocked DSD is playing: the switch cannot be changed.
 */
@Composable
internal fun EqualizerEntryCard(
    enabled: Boolean,
    status: String,
    isLocked: Boolean,
    onToggle: (Boolean) -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = stringResource(R.string.equalizer_title)
    val isOn = enabled && !isLocked
    val borderColor = if (isOn) {
        AudiophilePrimary.copy(alpha = SettingsEditorialTokens.ActiveBorderAlpha)
    } else {
        LibraryEditorialTokens.Hairline
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .settingsCardSurface(borderColor = borderColor)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(SettingsEditorialTokens.ToggleCardPadding),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = LocalTextStyle.current.copy(
                    fontSize = SettingsEditorialTokens.ToggleTitleSize,
                    lineHeight = SettingsEditorialTokens.ToggleTitleLineHeight,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            SettingsSwitch(
                checked = isOn,
                onCheckedChange = onToggle,
                contentDescription = title,
                enabled = !isLocked,
                modifier = Modifier.alpha(if (isLocked) 0.4f else 1f),
            )
        }
        Text(
            text = stringResource(R.string.equalizer_card_description),
            style = LocalTextStyle.current.copy(
                fontSize = SettingsEditorialTokens.ToggleDescriptionSize,
                lineHeight = SettingsEditorialTokens.ToggleDescriptionLineHeight,
            ),
            color = SettingsEditorialTokens.SubtitleColor,
            modifier = Modifier.padding(top = SettingsEditorialTokens.ToggleDescriptionGap),
        )
        SettingsStatusPill(
            text = status,
            dotColor = if (isOn) AudiophilePrimary else LossyGrey,
            modifier = Modifier.padding(top = SettingsEditorialTokens.StatusPillTopGap),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10, widthDp = 390)
@Composable
private fun EqualizerEntryCardPreview() {
    AudiophileMusicPlayerTheme {
        EqualizerEntryCard(enabled = true, status = "5 bande su 8", isLocked = false, onToggle = {}, onOpen = {})
    }
}
