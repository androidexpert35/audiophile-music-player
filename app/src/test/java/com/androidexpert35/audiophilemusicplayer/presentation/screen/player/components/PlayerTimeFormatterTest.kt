package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerTimeFormatterTest {

    @Test
    fun `given position under an hour when formatting elapsed then minutes are not padded`() {
        assertEquals("1:37", PlayerTimeFormatter.formatElapsed(97_000L))
        assertEquals("0:00", PlayerTimeFormatter.formatElapsed(0L))
        assertEquals("12:05", PlayerTimeFormatter.formatElapsed(725_999L))
    }

    @Test
    fun `given position over an hour when formatting elapsed then hours are added`() {
        assertEquals("1:02:05", PlayerTimeFormatter.formatElapsed(3_725_000L))
    }

    @Test
    fun `given negative position when formatting elapsed then zero is shown`() {
        assertEquals("0:00", PlayerTimeFormatter.formatElapsed(-500L))
    }

    @Test
    fun `given position and duration when formatting remaining then unicode minus prefixes the rest`() {
        assertEquals("−7:48", PlayerTimeFormatter.formatRemaining(97_000L, 565_000L))
    }

    @Test
    fun `given unknown or exceeded duration when formatting remaining then zero is shown`() {
        assertEquals("−0:00", PlayerTimeFormatter.formatRemaining(10_000L, 0L))
        assertEquals("−0:00", PlayerTimeFormatter.formatRemaining(600_000L, 565_000L))
    }

    @Test
    fun `given sub-second position when formatting remaining then it rounds up so labels add up to the total`() {
        assertEquals("−7:48", PlayerTimeFormatter.formatRemaining(97_400L, 565_000L))
    }
}
