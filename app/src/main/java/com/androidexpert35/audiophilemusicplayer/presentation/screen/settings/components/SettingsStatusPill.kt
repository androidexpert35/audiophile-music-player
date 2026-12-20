package com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimary
import com.androidexpert35.audiophilemusicplayer.presentation.theme.EditorialRobotoMono

/**
 * Live status pill of a [SettingsToggleCard]: a dark capsule with a 6 dp dot and monospace
 * 11 sp text ("Codec sorgente: AAC").
 *
 * @param text Status text, taken from the existing live status strings.
 * @param modifier Optional [Modifier] for the pill.
 * @param dotColor Dot colour: teal for a working state, the error colour for a failure.
 * @param textColor Text colour; the error colour for a failure message.
 */
@Composable
internal fun SettingsStatusPill(
    text: String,
    modifier: Modifier = Modifier,
    dotColor: Color = AudiophilePrimary,
    textColor: Color = Color.Unspecified,
) {
    Row(
        modifier = modifier
            .heightIn(min = SettingsEditorialTokens.StatusPillMinHeight)
            .background(
                SettingsEditorialTokens.ChipFill,
                RoundedCornerShape(SettingsEditorialTokens.StatusPillMinHeight / 2),
            )
            .padding(horizontal = SettingsEditorialTokens.ChipHorizontalPadding, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SettingsEditorialTokens.StatusPillGap),
    ) {
        Box(
            modifier = Modifier
                .size(SettingsEditorialTokens.StatusPillDotSize)
                .background(dotColor, CircleShape),
        )
        Text(
            text = text,
            fontFamily = EditorialRobotoMono,
            fontSize = SettingsEditorialTokens.StatusPillTextSize,
            lineHeight = SettingsEditorialTokens.StatusPillLineHeight,
            color = textColor.takeOrElse { MaterialTheme.colorScheme.onSurface },
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF1E2430)
@Composable
private fun SettingsStatusPillPreview() {
    AudiophileMusicPlayerTheme {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsStatusPill(text = "Codec sorgente: AAC")
            SettingsStatusPill(text = "Native SUE stage failed", dotColor = MaterialTheme.colorScheme.error)
        }
    }
}
