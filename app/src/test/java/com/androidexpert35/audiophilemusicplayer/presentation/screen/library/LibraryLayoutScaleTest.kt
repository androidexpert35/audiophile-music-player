package com.androidexpert35.audiophilemusicplayer.presentation.screen.library

import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.libraryLayoutScale
import org.junit.Assert.assertEquals
import org.junit.Test

/** Checks that the Library frame maps every phone width onto the 390 dp artboard. */
class LibraryLayoutScaleTest {

    @Test
    fun `artboard width keeps the system density`() {
        assertEquals(1f, libraryLayoutScale(390f), 0.0001f)
    }

    @Test
    fun `zoomed Samsung and Oppo widths shrink the frame to fit`() {
        assertEquals(360f / 390f, libraryLayoutScale(360f), 0.0001f)
        assertEquals(384f / 390f, libraryLayoutScale(384f), 0.0001f)
    }

    @Test
    fun `Pixel width grows the frame to fill the screen`() {
        assertEquals(411f / 390f, libraryLayoutScale(411f), 0.0001f)
    }

    @Test
    fun `artist mockup keeps the same proportions across supported phone widths`() {
        listOf(312f, 320f, 360f, 375f, 384f, 390f, 393f, 411f, 430f, 448.5f).forEach { width ->
            val scale = libraryLayoutScale(width)
            assertEquals(390f, width / scale, 0.001f)
            assertEquals(440f / 390f, 440f * scale / width, 0.0001f)
            assertEquals(150f / 390f, 150f * scale / width, 0.0001f)
        }
    }

    @Test
    fun `extreme widths are clamped`() {
        assertEquals(0.8f, libraryLayoutScale(200f), 0.0001f)
        assertEquals(1.15f, libraryLayoutScale(800f), 0.0001f)
    }
}
