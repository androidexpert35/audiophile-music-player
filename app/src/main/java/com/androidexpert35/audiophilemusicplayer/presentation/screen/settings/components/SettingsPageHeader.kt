package com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/**
 * Header of every Settings sub-page: a 44 dp glass Back button, the 30 sp ExtraBold title and an
 * optional grey caption. Replaces the Material top app bar on those pages.
 *
 * @param title Page title.
 * @param onBack Invoked when the Back button is tapped.
 * @param modifier Optional [Modifier] for the header.
 * @param caption Optional one-line caption under the title.
 */
@Composable
internal fun SettingsPageHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    caption: String? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                // 48 dp touch target around the 44 dp glass button.
                .minimumInteractiveComponentSize()
                .size(SettingsEditorialTokens.BackButtonSize)
                .clip(CircleShape)
                .background(SettingsEditorialTokens.CardFill, CircleShape)
                .border(LibraryEditorialTokens.StrokeWidth, SettingsEditorialTokens.BackButtonBorder, CircleShape)
                .clickable(role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = SettingsLineIcons.Back,
                contentDescription = stringResource(R.string.cd_navigate_back),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(SettingsEditorialTokens.BackButtonIconSize),
            )
        }
        Text(
            text = title,
            style = TextStyle(
                fontSize = SettingsEditorialTokens.SubPageTitleSize,
                lineHeight = SettingsEditorialTokens.SubPageTitleLineHeight,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = SettingsEditorialTokens.SubPageTitleLetterSpacing,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .padding(top = SettingsEditorialTokens.SubPageTitleTopGap)
                .semantics { heading() },
        )
        caption?.let {
            Text(
                text = it,
                fontSize = SettingsEditorialTokens.SubPageCaptionSize,
                color = SettingsEditorialTokens.SubtitleColor,
                modifier = Modifier.padding(top = SettingsEditorialTokens.SubPageCaptionGap),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun SettingsPageHeaderPreview() {
    AudiophileMusicPlayerTheme {
        SettingsPageHeader(
            title = "Motore audio e DSP",
            caption = "Come il segnale arriva alle tue cuffie",
            onBack = {},
        )
    }
}
