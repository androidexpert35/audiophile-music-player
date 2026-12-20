package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.presentation.theme.EditorialRoboto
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
 * @param large Whether to use the 52 dp onboarding action size.
 * @param centered Centers the icon and label in a full-width button.
 * @param enabled When `false` the pill is dimmed and ignores taps.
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
    large: Boolean = false,
    centered: Boolean = large,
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
    val height = if (large) LibraryEditorialTokens.LargePillHeight else if (compact) LibraryEditorialTokens.CompactPillHeight else LibraryEditorialTokens.PillHeight
    val horizontalPadding = when {
        compact -> LibraryEditorialTokens.CompactPillHorizontalPadding
        style == PillButtonStyle.OUTLINED -> LibraryEditorialTokens.OutlinedPillHorizontalPadding
        else -> LibraryEditorialTokens.PillHorizontalPadding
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
            .heightIn(min = height)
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
            .then(interaction)
            .padding(horizontal = horizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (centered) Arrangement.spacedBy(
            if (large) LibraryEditorialTokens.LargePillIconGap else LibraryEditorialTokens.PillIconGap, Alignment.CenterHorizontally,
        ) else Arrangement.spacedBy(LibraryEditorialTokens.PillIconGap),
    ) {
        if (leadingIcon != null && !compact) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(
                    if (large) { if (style == PillButtonStyle.OUTLINED) LibraryEditorialTokens.LargeOutlinedPillIconSize else LibraryEditorialTokens.LargePillIconSize }
                    else if (style == PillButtonStyle.OUTLINED) LibraryEditorialTokens.OutlinedPillIconSize
                    else LibraryEditorialTokens.PillIconSize
                ),
            )
        }
        Text(
            text = text,
            color = content,
            fontSize = if (large) LibraryEditorialTokens.LargePillTextSize else if (compact) LibraryEditorialTokens.CompactPillTextSize else LibraryEditorialTokens.PillTextSize,
            fontFamily = EditorialRoboto,
            lineHeight = if (large) 18.sp else if (compact) 14.sp else 20.sp,
            fontWeight = if (style == PillButtonStyle.PRIMARY) FontWeight.Bold else FontWeight.SemiBold,
            letterSpacing = 0.sp,
            maxLines = if (centered) Int.MAX_VALUE else 1,
            textAlign = if (centered) TextAlign.Center else null,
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

