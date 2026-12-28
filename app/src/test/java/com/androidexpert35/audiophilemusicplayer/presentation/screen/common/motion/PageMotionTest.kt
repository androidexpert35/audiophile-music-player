package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion

import com.androidexpert35.audiophilemusicplayer.presentation.navigation.AppRoutes
import org.junit.Assert.assertEquals
import org.junit.Test

/** Covers which motion each kind of page change follows. */
class PageMotionTest {

    private val library = AppRoutes.Library.route
    private val search = AppRoutes.Search.route
    private val album = AppRoutes.AlbumOverview.route

    @Test
    fun `given two tabs when switching then pages fade both ways`() {
        assertEquals(PageMotion.Fade, motion(library, search))
        assertEquals(PageMotion.Fade, motion(search, library, isBack = true))
    }

    @Test
    fun `given a tab when a page opens and closes then it slides both ways`() {
        assertEquals(PageMotion.Slide, motion(library, album))
        assertEquals(PageMotion.Slide, motion(album, library, isBack = true))
    }

    @Test
    fun `given a deep page when a tab is chosen then it fades and fades back`() {
        assertEquals(PageMotion.Fade, motion(album, search))
        assertEquals(PageMotion.Fade, motion(search, album, isBack = true))
    }

    @Test
    fun `given the player covers the pages when they change then nothing moves`() {
        assertEquals(PageMotion.None, motion(library, album, isCovered = true))
    }

    private fun motion(from: String, to: String, isBack: Boolean = false, isCovered: Boolean = false) =
        PageMotion.between(from, to, isBack, isCovered)
}
