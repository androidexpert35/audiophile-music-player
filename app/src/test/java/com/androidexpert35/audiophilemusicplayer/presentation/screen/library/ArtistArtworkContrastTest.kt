package com.androidexpert35.audiophilemusicplayer.presentation.screen.library

import androidx.compose.ui.graphics.Color
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.artworkContrastForeground
import org.junit.Assert.assertEquals
import org.junit.Test

class ArtistArtworkContrastTest {
    @Test
    fun `dark artwork scrim selects white foreground`() {
        assertEquals(Color.White, artworkContrastForeground(Color.Black.copy(alpha = 0.68f)))
    }

    @Test
    fun `light artwork scrim selects black foreground`() {
        assertEquals(Color.Black, artworkContrastForeground(Color.White.copy(alpha = 0.68f)))
    }
}
