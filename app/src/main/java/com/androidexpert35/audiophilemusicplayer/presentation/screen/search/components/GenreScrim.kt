package com.androidexpert35.audiophilemusicplayer.presentation.screen.search.components

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface

/** WCAG contrast the genre name needs over its cover. */
private const val MIN_NAME_CONTRAST = 4.5f

/** Opacity step used to search for the weakest sufficient scrim. */
private const val ALPHA_STEP = 0.02f

/** Side of the reduced cover that is inspected; enough to find light areas behind the name. */
private const val SAMPLE_SIDE = 32

/**
 * Horizontal scrim of a genre tile: 60 % · 45 % · 0 % unless the cover is too light for the name.
 *
 * Same reasoning as `artworkContrastForeground`, but the name colour is fixed here, so the scrim
 * adapts instead. A strengthened scrim holds [neededAlpha] up to the end of the name.
 *
 * @param neededAlpha Weakest opacity that keeps the name readable, from [scrimAlphaFor].
 * @param nameEnd Where the name ends, as a fraction of the tile width.
 * @return Gradient stops from left to right.
 */
internal fun genreScrimStops(neededAlpha: Float, nameEnd: Float): Array<Pair<Float, Color>> {
    val start = SearchEditorialTokens.GenreScrimStartAlpha
    val middle = SearchEditorialTokens.GenreScrimMiddleAlpha
    val end = nameEnd.coerceIn(0f, 0.99f)
    val designAlphaAtEnd = if (end <= 0.5f) {
        start + (middle - start) * end / 0.5f
    } else {
        middle * (1f - end) / 0.5f
    }
    fun scrim(alpha: Float) = AudiophileBlack.copy(alpha = alpha)
    return if (designAlphaAtEnd >= neededAlpha) {
        arrayOf(0f to scrim(start), 0.5f to scrim(middle), 1f to scrim(0f))
    } else {
        arrayOf(
            0f to scrim(maxOf(start, neededAlpha)),
            0.5f to scrim(maxOf(middle, neededAlpha)),
            end.coerceAtLeast(0.501f) to scrim(neededAlpha),
            1f to scrim(0f),
        )
    }
}

/** Weakest scrim opacity that gives the genre name 4.5:1 over [background]. */
internal fun scrimAlphaFor(background: Color): Float {
    val name = AudiophileOnSurface.luminance() + 0.05f
    var alpha = 0f
    while (alpha < 1f) {
        val behind = AudiophileBlack.copy(alpha = alpha).compositeOver(background).luminance() + 0.05f
        if (name / behind >= MIN_NAME_CONTRAST) return alpha
        alpha += ALPHA_STEP
    }
    return 1f
}

/**
 * Finds the lightest colour behind the name in a centre-cropped cover.
 *
 * @receiver CPU-readable cover.
 * @param tile Size of the tile.
 * @param name Bounds of the name inside the tile, in the same unit.
 */
internal fun Bitmap.lightestColorBehind(tile: Size, name: Rect): Color {
    val scale = maxOf(tile.width / width, tile.height / height)
    val cropX = (width * scale - tile.width) / 2
    val cropY = (height * scale - tile.height) / 2
    fun cell(position: Float, crop: Float, side: Int) =
        ((position + crop) / (side * scale) * SAMPLE_SIDE).toInt().coerceIn(0, SAMPLE_SIDE - 1)

    val sample = Bitmap.createScaledBitmap(this, SAMPLE_SIDE, SAMPLE_SIDE, true)
    var lightest = Color.Black
    for (y in cell(name.top, cropY, height)..cell(name.bottom, cropY, height)) {
        for (x in cell(name.left, cropX, width)..cell(name.right, cropX, width)) {
            val color = Color(sample.getPixel(x, y)).compositeOver(AudiophileBlack)
            if (color.luminance() > lightest.luminance()) lightest = color
        }
    }
    return lightest
}
