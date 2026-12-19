package com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryEditorialTokens

/**
 * Translucent Editorial card surface shared by every Settings container: the 55 % surface fill,
 * a 1 dp hairline border and rounded corners, clipped so ripples stay inside.
 *
 * @param corner Corner radius (20 dp for groups and toggle cards, 22 dp for the audio path card).
 * @param borderColor Border colour, the white hairline unless the card is highlighted.
 */
internal fun Modifier.settingsCardSurface(
    corner: Dp = SettingsEditorialTokens.GroupCorner,
    borderColor: Color = LibraryEditorialTokens.Hairline,
): Modifier {
    val shape = RoundedCornerShape(corner)
    return this
        .clip(shape)
        .background(SettingsEditorialTokens.CardFill, shape)
        .border(LibraryEditorialTokens.StrokeWidth, borderColor, shape)
}
