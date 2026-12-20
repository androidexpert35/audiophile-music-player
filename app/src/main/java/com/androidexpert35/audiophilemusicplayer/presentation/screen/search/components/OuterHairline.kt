package com.androidexpert35.audiophilemusicplayer.presentation.screen.search.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileArtworkHairline

/**
 * Draws the 1 dp white hairline of the design around, not over, an opaque rounded artwork.
 *
 * Apply it before any clip: the line sits just outside the bounds and takes no layout space.
 *
 * @param corner Corner radius of the artwork itself.
 */
internal fun Modifier.outerHairline(corner: Dp): Modifier = drawBehind {
    val stroke = LibraryEditorialTokens.StrokeWidth.toPx()
    drawRoundRect(
        color = AudiophileArtworkHairline,
        topLeft = Offset(-stroke, -stroke),
        size = Size(size.width + 2 * stroke, size.height + 2 * stroke),
        cornerRadius = CornerRadius(corner.toPx() + stroke),
    )
}
