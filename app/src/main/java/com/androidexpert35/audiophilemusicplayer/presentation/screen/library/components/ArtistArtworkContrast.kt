package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance

/**
 * Selects the black or white foreground with the best guaranteed contrast over artwork.
 *
 * The image may contain any color, including adjacent light and dark pixels. Evaluating the
 * extreme backgrounds after compositing the scrim gives the lower bound on contrast for each
 * foreground, without decoding additional bitmaps or sampling during scrolling.
 *
 * @param scrim Surface tint composited over the artwork under the foreground.
 * @return Black or white, whichever has the higher minimum WCAG contrast ratio.
 */
internal fun artworkContrastForeground(scrim: Color): Color {
    val darkest = scrim.compositeOver(Color.Black).luminance()
    val lightest = scrim.compositeOver(Color.White).luminance()
    val blackContrast = (darkest + 0.05f) / 0.05f
    val whiteContrast = 1.05f / (lightest + 0.05f)
    return if (whiteContrast >= blackContrast) Color.White else Color.Black
}
