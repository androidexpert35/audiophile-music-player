package com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.SectionHeader
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/**
 * Editorial settings group: a 21 sp ExtraBold `h2` ([SectionHeader]), an optional grey caption
 * and the group body, 28 dp below the previous block.
 *
 * With [contained] the body sits in one rounded 20 dp card ([settingsCardSurface]), as the root
 * screen's grouped rows do; without it the body is laid out bare, so it can stack its own cards
 * (the toggle cards of "Motore audio e DSP").
 *
 * @param title Group title.
 * @param modifier Optional [Modifier] for the group.
 * @param caption Optional one-line caption under the title.
 * @param contained Whether the body is wrapped in a single card.
 * @param content Group body.
 */
@Composable
internal fun SettingsGroup(
    title: String,
    modifier: Modifier = Modifier,
    caption: String? = null,
    contained: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth().padding(top = SettingsEditorialTokens.SectionTopGap)) {
        SectionHeader(title = title, modifier = Modifier.semantics { heading() })
        caption?.let {
            Text(
                text = it,
                fontSize = SettingsEditorialTokens.SectionCaptionSize,
                lineHeight = SettingsEditorialTokens.SectionCaptionLineHeight,
                color = SettingsEditorialTokens.CaptionColor,
                modifier = Modifier.padding(top = SettingsEditorialTokens.SectionCaptionGap),
            )
        }
        if (contained) {
            Column(
                modifier = Modifier
                    .padding(top = SettingsEditorialTokens.GroupTitleGap)
                    .fillMaxWidth()
                    .settingsCardSurface(),
                content = content,
            )
        } else {
            content()
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun SettingsGroupPreview() {
    AudiophileMusicPlayerTheme {
        Column(Modifier.padding(16.dp)) {
            SettingsGroup(title = "Audio") {
                SettingsRow(
                    icon = SettingsLineIcons.Engine,
                    tint = SettingsTileTint.TEAL,
                    title = "Motore audio e DSP",
                    subtitle = "Motore bit-perfect attivo",
                    onClick = {},
                )
                SettingsRow(
                    icon = SettingsLineIcons.Usb,
                    tint = SettingsTileTint.VIOLET,
                    title = "USB e DAC",
                    subtitle = "DAC connesso",
                    onClick = {},
                    showDivider = true,
                )
            }
        }
    }
}
