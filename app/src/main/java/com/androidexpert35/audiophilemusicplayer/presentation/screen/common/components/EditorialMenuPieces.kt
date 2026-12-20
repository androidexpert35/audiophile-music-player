package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.presentation.theme.*

/** Returns a bundled-font text style in the reference artboard units. */
internal fun editorialMenuTextStyle(
    size: TextUnit,
    lineHeight: TextUnit,
    weight: FontWeight = FontWeight.Normal,
    tracking: TextUnit = 0.sp,
    mono: Boolean = false,
): TextStyle = TextStyle(
    fontFamily = if (mono) EditorialRobotoMono else EditorialRoboto,
    fontSize = size, lineHeight = lineHeight, fontWeight = weight, letterSpacing = tracking,
)

/** Draws two equal-width confirmation actions, with a disabled and a destructive state. */
@Composable
internal fun EditorialDialogButtons(
    cancel: String,
    confirm: String,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    danger: Boolean = false,
) {
    val t = EditorialMenuTokens
    val shape = RoundedCornerShape(t.ButtonCorner)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(t.ButtonGap)) {
        Box(Modifier.weight(1f).heightIn(min = t.ButtonHeight).clip(shape)
            .border(t.Stroke, t.PillOutline, shape).clickable(role = Role.Button, onClick = onCancel),
            contentAlignment = Alignment.Center) {
            Text(cancel, color = AudiophileOnSurface,
                style = editorialMenuTextStyle(t.ButtonText, t.ButtonLine, FontWeight.SemiBold))
        }
        val fill = when {
            !enabled -> AudiophileOnSurface.copy(alpha = .08f)
            danger -> t.DangerFill
            else -> AudiophilePrimary
        }
        Box(Modifier.weight(1f).heightIn(min = t.ButtonHeight).clip(shape).background(fill)
            .clickable(enabled = enabled, role = Role.Button, onClick = onConfirm),
            contentAlignment = Alignment.Center) {
            Text(confirm, color = when {
                !enabled -> t.MutedIcon
                danger -> t.DangerInk
                else -> Color(0xFF06231F)
            }, style = editorialMenuTextStyle(t.ButtonText, t.ButtonLine, FontWeight.Bold))
        }
    }
}

/** Draws a compact, accessible circular action. */
@Composable
internal fun EditorialCircleButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
) {
    val t = EditorialMenuTokens
    Box(modifier.size(t.CircleSize).clip(CircleShape)
        .background(if (selected) AudiophilePrimary else AudiophileSurfaceContainer.copy(alpha = .55f))
        .border(t.Stroke, t.CircleOutline, CircleShape)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center) {
        Icon(icon, description, Modifier.size(t.CircleIcon),
            tint = (if (selected) Color(0xFF06231F) else AudiophileOnSurface)
                .copy(alpha = if (enabled) 1f else .38f))
    }
}

/** Draws the section title and its trailing divider. */
@Composable
internal fun EditorialSectionHeader(title: String, modifier: Modifier = Modifier) {
    val t = EditorialMenuTokens
    Row(modifier.fillMaxWidth().heightIn(min = t.SectionHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.SectionGap)) {
        Text(title, style = editorialMenuTextStyle(t.SectionText, t.SectionLine, FontWeight.ExtraBold),
            color = AudiophileOnSurface)
        Spacer(Modifier.weight(1f).height(t.Stroke).background(t.Hairline))
    }
}
