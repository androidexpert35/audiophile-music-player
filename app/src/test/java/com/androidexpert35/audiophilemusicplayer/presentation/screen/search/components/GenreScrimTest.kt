package com.androidexpert35.audiophilemusicplayer.presentation.screen.search.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GenreScrimTest {

    private fun contrastAt(position: Float, stops: Array<Pair<Float, Color>>, cover: Color): Float {
        val right = stops.indexOfFirst { it.first >= position }.coerceAtLeast(1)
        val (x0, c0) = stops[right - 1]
        val (x1, c1) = stops[right]
        val alpha = c0.alpha + (c1.alpha - c0.alpha) * (position - x0) / (x1 - x0)
        val behind = AudiophileBlack.copy(alpha = alpha).compositeOver(cover).luminance()
        return (AudiophileOnSurface.luminance() + 0.05f) / (behind + 0.05f)
    }

    @Test
    fun `dark cover keeps the design scrim`() {
        val stops = genreScrimStops(scrimAlphaFor(Color(0xFF17284A)), nameEnd = 0.7f)
        assertEquals(listOf(0f, 0.5f, 1f), stops.map { it.first })
        assertEquals(listOf(0.60f, 0.45f, 0f), stops.map { Math.round(it.second.alpha * 100) / 100f })
    }

    @Test
    fun `white cover stays readable along the whole name`() {
        listOf(0.3f, 0.5f, 0.73f, 0.92f).forEach { nameEnd ->
            val stops = genreScrimStops(scrimAlphaFor(Color.White), nameEnd)
            generateSequence(0.05f) { it + 0.05f }.takeWhile { it < nameEnd }.forEach { x ->
                assertTrue("$x of $nameEnd", contrastAt(x, stops, Color.White) >= 4.45f)
            }
            assertEquals(0f, stops.last().second.alpha, 0f)
        }
    }
}
