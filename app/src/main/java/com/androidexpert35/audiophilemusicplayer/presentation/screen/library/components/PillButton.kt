package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/**
 * Editorial capsule button used for play-all / shuffle and the quality filters.
 *
 * [compact] switches to the 32 dp filter size (12 sp label, no icon); the full size is
 * 44 dp with a 14 sp label. Drawn with a plain fill or border, never glass, so a row of
 * them costs nothing while the list scrolls under it.
 *
 * @param text Visible label.
 * @param onClick Invoked when the pill is tapped.
 * @param style Fill variant, see [PillButtonStyle].
 * @param modifier Optional [Modifier] for the pill.
 * @param leadingIcon Optional icon drawn before the label (full size only).
 * @param compact Whether to use the smaller filter-pill size.
 * @param enabled When `false` the pill is dimmed and ignores taps.
 * @param ensureMinimumTouchTarget Whether to reserve the viewport's system touch target.
 * @param isSelected Selection state exposed to accessibility for toggle-like pills;
 *   `null` for plain action buttons.
 */
/** Opacity of a disabled pill. */
private const val DisabledAlpha = 0.5f

@Composable
internal fun PillButton(
    text: String,
    onClick: () -> Unit,
    style: PillButtonStyle,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    compact: Boolean = false,
    isSelected: Boolean? = null,
    enabled: Boolean = true,
    ensureMinimumTouchTarget: Boolean = false,
) {
    val (container, content) = when (style) {
        PillButtonStyle.PRIMARY -> MaterialTheme.colorScheme.primary to LibraryEditorialTokens.OnTeal
        PillButtonStyle.SELECTED -> MaterialTheme.colorScheme.onSurface to AudiophileBlack
        PillButtonStyle.OUTLINED -> Color.Transparent to if (compact) {
            MaterialTheme.colorScheme.onSurfaceVariant
        } else {
            MaterialTheme.colorScheme.onSurface
        }
    }
    val height = if (compact) LibraryEditorialTokens.CompactPillHeight else LibraryEditorialTokens.PillHeight
    val horizontalPadding = if (compact) {
        LibraryEditorialTokens.CompactPillHorizontalPadding
    } else {
        LibraryEditorialTokens.PillHorizontalPadding
    }

    val interaction = if (isSelected != null) {
        Modifier.selectable(
            selected = isSelected,
            enabled = enabled,
            role = Role.RadioButton,
            onClick = onClick,
        )
    } else {
        Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    }

    Row(
        modifier = modifier
            .then(if (ensureMinimumTouchTarget) interaction.minimumInteractiveComponentSize() else Modifier)
            .height(height)
            .alpha(if (enabled) 1f else DisabledAlpha)
            .clip(CircleShape)
            .background(container)
            .then(
                if (style == PillButtonStyle.OUTLINED) {
                    Modifier.border(LibraryEditorialTokens.StrokeWidth, LibraryEditorialTokens.Outline, CircleShape)
                } else {
                    Modifier
                },
            )
            .then(if (ensureMinimumTouchTarget) Modifier else interaction)
            .padding(horizontal = horizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LibraryEditorialTokens.PillIconGap),
    ) {
        if (leadingIcon != null && !compact) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(LibraryEditorialTokens.PillIconSize),
            )
        }
        Text(
            text = text,
            color = content,
            fontSize = if (compact) LibraryEditorialTokens.CompactPillTextSize else LibraryEditorialTokens.PillTextSize,
            fontWeight = if (style == PillButtonStyle.PRIMARY) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun PillButtonPreview() {
    AudiophileMusicPlayerTheme {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton("Riproduci", {}, PillButtonStyle.PRIMARY, leadingIcon = Icons.Rounded.PlayArrow)
                PillButton("Casuale", {}, PillButtonStyle.OUTLINED, leadingIcon = Icons.Rounded.Shuffle)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton("Tutti", {}, PillButtonStyle.SELECTED, compact = true, isSelected = true)
                PillButton("Hi-Res", {}, PillButtonStyle.OUTLINED, compact = true, isSelected = false)
                PillButton("DSD", {}, PillButtonStyle.OUTLINED, compact = true, isSelected = false)
            }
        }
    }
}
