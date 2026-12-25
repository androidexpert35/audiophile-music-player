package com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsLineIcons
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsSwitch
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant

/** Back button, title with the live status line under it, and the equalizer switch. */
@Composable
internal fun EqualizerHeader(
    status: String,
    isEnabled: Boolean,
    isLocked: Boolean,
    onBack: () -> Unit,
    onEnabledChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = stringResource(R.string.equalizer_title)
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = EqualizerTokens.HeaderMinHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(EqualizerTokens.HeaderGap),
    ) {
        EqualizerIconButton(
            icon = SettingsLineIcons.Back,
            contentDescription = stringResource(R.string.cd_navigate_back),
            onClick = onBack,
            shape = CircleShape,
            fill = EqualizerTokens.CardFill,
            outline = EqualizerTokens.Hairline,
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = AudiophileOnSurface,
                fontSize = EqualizerTokens.TitleSize,
                lineHeight = EqualizerTokens.TitleLineHeight,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = EqualizerTokens.TitleTracking,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = status,
                color = AudiophileOnSurfaceVariant,
                fontSize = EqualizerTokens.StatusSize,
                lineHeight = EqualizerTokens.StatusLineHeight,
            )
        }
        SettingsSwitch(
            checked = isEnabled && !isLocked,
            onCheckedChange = onEnabledChange,
            contentDescription = title,
            enabled = !isLocked,
            modifier = Modifier.alpha(if (isLocked) EqualizerTokens.DisabledAlpha else 1f),
        )
    }
}
