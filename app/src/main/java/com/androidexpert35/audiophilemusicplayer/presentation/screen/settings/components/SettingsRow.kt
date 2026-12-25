package com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/**
 * One 64 dp Editorial settings row: a 36 dp tinted icon tile, a 15 sp SemiBold title over a
 * one-line live subtitle, and a chevron. Meant to sit inside a contained [SettingsGroup].
 *
 * @param icon Line icon drawn in the tile.
 * @param tint Tile tint.
 * @param title Row title.
 * @param subtitle Live one-line status.
 * @param onClick Invoked when the row is tapped, or null for a read-only row.
 * @param showChevron Whether to draw the navigation glyph.
 * @param titleColor Ink used for the title, including accent actions.
 * @param subtitleColor Ink used for the subtitle, including problem states.
 * @param hideEmptySubtitle Whether to center a single title when the subtitle is empty.
 * @param modifier Optional [Modifier] for the row.
 * @param subtitleMaxLines Lines the subtitle may take before it is cut; the row grows with it.
 * @param trailing Optional action drawn at the end of the row, after the chevron slot.
 * @param showDivider Draws the 6 % hairline on top; pass `true` for every row but the first.
 */
@Composable
internal fun SettingsRow(
    icon: ImageVector,
    tint: SettingsTileTint,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    showDivider: Boolean = false,
    showChevron: Boolean = onClick != null,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    hideEmptySubtitle: Boolean = false,
    subtitleColor: Color = SettingsEditorialTokens.SubtitleColor,
    subtitleMaxLines: Int = 1,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = SettingsEditorialTokens.RowHeight)
            .then(
                if (showDivider) {
                    Modifier.drawBehind {
                        drawLine(
                            color = SettingsEditorialTokens.RowDivider,
                            start = Offset(0f, 0f),
                            end = Offset(size.width, 0f),
                            strokeWidth = LibraryEditorialTokens.StrokeWidth.toPx(),
                        )
                    }
                } else {
                    Modifier
                }
            )
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = SettingsEditorialTokens.RowHorizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SettingsEditorialTokens.RowGap),
    ) {
        Box(
            modifier = Modifier
                .size(SettingsEditorialTokens.TileSize)
                .background(tint.background, RoundedCornerShape(SettingsEditorialTokens.TileCorner)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint.foreground,
                modifier = Modifier.size(SettingsEditorialTokens.TileIconSize),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(SettingsEditorialTokens.RowTextGap),
        ) {
            Text(
                text = title,
                fontSize = SettingsEditorialTokens.RowTitleSize,
                lineHeight = SettingsEditorialTokens.RowTitleLineHeight,
                fontWeight = FontWeight.SemiBold,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!hideEmptySubtitle || subtitle.isNotBlank()) Text(
                text = subtitle,
                fontSize = SettingsEditorialTokens.RowSubtitleSize,
                lineHeight = SettingsEditorialTokens.RowSubtitleLineHeight,
                color = subtitleColor,
                maxLines = subtitleMaxLines,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (showChevron) Icon(
            imageVector = SettingsLineIcons.Chevron,
            contentDescription = null,
            tint = SettingsEditorialTokens.CaptionColor,
            modifier = Modifier.size(SettingsEditorialTokens.ChevronSize),
        )
        trailing?.invoke()
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun SettingsRowPreview() {
    AudiophileMusicPlayerTheme {
        Column(Modifier.padding(16.dp).settingsCardSurface()) {
            SettingsRow(
                icon = SettingsLineIcons.Folder,
                tint = SettingsTileTint.GOLD,
                title = "Cartelle libreria",
                subtitle = "2 cartelle",
                onClick = {},
            )
            SettingsRow(
                icon = SettingsLineIcons.Coffee,
                tint = SettingsTileTint.GOLD,
                title = "Offrimi un caffè",
                subtitle = "L’app resta gratuita e senza pubblicità",
                onClick = {},
                showDivider = true,
            )
        }
    }
}
