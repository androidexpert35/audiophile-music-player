package com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimary
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens

/**
 * Editorial toggle card: 16 sp Bold title and a [SettingsSwitch] on one row, the 13 sp
 * description underneath, and — while the option is on — a teal 28 % border plus the
 * [statusContent] (usually one or more [SettingsStatusPill]s).
 *
 * @param title Card title.
 * @param description Description under the title; callers pass the live state description.
 * @param checked Current switch value.
 * @param onCheckedChange Invoked with the new value when the user flips the switch.
 * @param modifier Optional [Modifier] for the card.
 * @param inProgress Whether a change is being applied; disables the switch and shows a spinner.
 * @param infoLabel Text of the optional "Come funziona" link under the description.
 * @param onInfoClick Invoked when the info link is tapped; the link shows only when both are set.
 * @param infoContentDescription Accessible name of the info link, telling the cards apart.
 * @param statusContent Live status shown under the description while [checked] is `true`;
 *   `null` for none.
 */
@Composable
internal fun SettingsToggleCard(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    inProgress: Boolean = false,
    infoLabel: String? = null,
    onInfoClick: (() -> Unit)? = null,
    infoContentDescription: String? = null,
    statusContent: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val borderColor = if (checked) {
        AudiophilePrimary.copy(alpha = SettingsEditorialTokens.ActiveBorderAlpha)
    } else {
        LibraryEditorialTokens.Hairline
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .settingsCardSurface(borderColor = borderColor)
            .padding(SettingsEditorialTokens.ToggleCardPadding),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = TextStyle(
                    fontSize = SettingsEditorialTokens.ToggleTitleSize,
                    lineHeight = SettingsEditorialTokens.ToggleTitleLineHeight,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            SettingsSwitch(
                contentDescription = title,
                checked = checked,
                onCheckedChange = onCheckedChange,
                inProgress = inProgress,
            )
        }
        Text(
            text = description,
            style = TextStyle(
                fontSize = SettingsEditorialTokens.ToggleDescriptionSize,
                lineHeight = SettingsEditorialTokens.ToggleDescriptionLineHeight,
            ),
            color = SettingsEditorialTokens.SubtitleColor,
            modifier = Modifier.padding(top = SettingsEditorialTokens.ToggleDescriptionGap),
        )
        if (infoLabel != null && onInfoClick != null) {
            Text(
                text = infoLabel,
                fontSize = SettingsEditorialTokens.ToggleDescriptionSize,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    // 48 dp touch height around the short link text.
                    .heightIn(min = 48.dp)
                    .clip(MaterialTheme.shapes.small)
                    .clickable(role = Role.Button, onClick = onInfoClick)
                    .then(
                        if (infoContentDescription != null) {
                            Modifier.semantics { contentDescription = infoContentDescription }
                        } else {
                            Modifier
                        }
                    )
                    .wrapContentHeight(),
            )
        }
        AnimatedVisibility(
            visible = checked && statusContent != null,
            enter = fadeIn(tween(MotionTokens.DurationMedium)) +
                expandVertically(tween(MotionTokens.DurationMedium)),
            exit = fadeOut(tween(MotionTokens.DurationShort)) +
                shrinkVertically(tween(MotionTokens.DurationShort)),
        ) {
            Column(
                modifier = Modifier.padding(top = SettingsEditorialTokens.StatusPillTopGap),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                statusContent?.invoke(this)
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun SettingsToggleCardPreview() {
    AudiophileMusicPlayerTheme {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SettingsToggleCard(
                title = "Lossy Audio Restoration",
                description = "Attivo — ricostruisce armoniche e spazialità dell'audio compresso.",
                checked = true,
                onCheckedChange = {},
                infoLabel = "Come funziona",
                onInfoClick = {},
                statusContent = { SettingsStatusPill(text = "Codec sorgente: AAC") },
            )
            SettingsToggleCard(
                title = "Hi-Res Dynamic Remaster",
                description = "Hi-Res Dynamic Remaster è disattivato.",
                checked = false,
                onCheckedChange = {},
            )
        }
    }
}
