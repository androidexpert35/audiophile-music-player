package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryContentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Drives [LibrarySectionPager] the way `LibraryScreen` does: the host owns the selection as the
 * ViewModel would, the pager reports where gestures leave it and follows selection changes. The
 * Panoramica page holds a horizontal carousel like "Nuovi nella cartella".
 */
class LibrarySectionPagerTest {
    @get:Rule
    val compose = createComposeRule()

    private val sections = listOf(
        LibraryContentType.OVERVIEW,
        LibraryContentType.ALBUMS,
        LibraryContentType.ARTISTS,
        LibraryContentType.TRACKS,
        LibraryContentType.PLAYLISTS,
        LibraryContentType.GENRES,
    )
    private var selected by mutableStateOf(LibraryContentType.OVERVIEW)
    private val reported = mutableListOf<LibraryContentType>()
    private lateinit var pagerState: PagerState

    /** @param carouselItems Cards in the Panoramica carousel; 2 fit on screen, so it cannot scroll. */
    private fun show(carouselItems: Int = 30) {
        compose.setContent {
            pagerState = rememberLibrarySectionPagerState(sections, selected)
            LibrarySectionPager(
                sections = sections,
                selected = selected,
                onSelect = { section ->
                    reported += section
                    selected = section
                },
                state = pagerState,
                modifier = Modifier.fillMaxSize().testTag(PAGER),
            ) { section ->
                Box(Modifier.fillMaxSize().testTag("page_$section")) {
                    if (section == LibraryContentType.OVERVIEW) {
                        LazyRow(Modifier.fillMaxWidth().testTag(CAROUSEL)) {
                            items((0 until carouselItems).toList()) { index ->
                                Text("card $index", Modifier.size(120.dp).testTag("card_$index"))
                            }
                        }
                    }
                }
            }
        }
    }

    /** The page on screen and the selection the tab row shows agree once everything is idle. */
    private fun assertInSync() {
        compose.runOnIdle {
            assertEquals(sections[pagerState.currentPage], selected)
            assertEquals(0f, pagerState.currentPageOffsetFraction, 1e-3f)
        }
        compose.onNodeWithTag("page_$selected").assertIsDisplayed()
    }

    @Test
    fun givenSwipesInBothDirections_thenEachSettledSectionIsReportedOnce() {
        show()

        compose.onNodeWithTag(PAGER).performTouchInput { swipeLeft(startX = right - 1f, endX = left, durationMillis = 200) }
        assertInSync()
        assertEquals(LibraryContentType.ALBUMS, selected)

        compose.onNodeWithTag(PAGER).performTouchInput { swipeLeft(startX = right - 1f, endX = left, durationMillis = 200) }
        assertInSync()
        assertEquals(LibraryContentType.ARTISTS, selected)

        compose.onNodeWithTag(PAGER).performTouchInput { swipeRight(startX = left + 1f, endX = right, durationMillis = 200) }
        assertInSync()
        assertEquals(
            listOf(LibraryContentType.ALBUMS, LibraryContentType.ARTISTS, LibraryContentType.ALBUMS),
            reported,
        )
    }

    @Test
    fun givenASwipeOnAScrollableCarousel_thenTheCarouselScrollsNotThePager() {
        show()

        compose.onNodeWithTag("card_0").assertIsDisplayed()
        compose.onNodeWithTag(CAROUSEL).performTouchInput { swipeLeft(durationMillis = 300) }

        compose.onNodeWithTag("card_0").assertIsNotDisplayed()
        assertInSync()
        assertEquals(LibraryContentType.OVERVIEW, selected)
        assertEquals(emptyList<LibraryContentType>(), reported)
    }

    @Test
    fun givenASlowDragHandedOverByACarouselAtItsEnd_thenNothingIsReportedUntilTheFingerLifts() {
        show(carouselItems = 2)

        compose.onNodeWithTag(CAROUSEL).performTouchInput {
            down(centerRight)
            repeat(20) { moveBy(Offset(-width * 0.035f, 0f), delayMillis = 32) }
        }
        compose.runOnIdle {
            // Past half a page with the finger still down: the pager moved, nothing was reported.
            assertTrue(pagerState.currentPageOffsetFraction != 0f || pagerState.currentPage != 0)
            assertEquals(emptyList<LibraryContentType>(), reported)
        }
        compose.onNodeWithTag(CAROUSEL).performTouchInput { up() }

        assertInSync()
        assertEquals(listOf(LibraryContentType.ALBUMS), reported)
    }

    @Test
    fun givenATabSelection_thenThePagerAnimatesThereWithoutReportingBack() {
        show()

        compose.runOnIdle { selected = LibraryContentType.TRACKS }

        assertInSync()
        assertEquals(LibraryContentType.TRACKS, selected)
        assertEquals(emptyList<LibraryContentType>(), reported)
    }

    @Test
    fun givenASecondTabTapMidAnimation_thenItWinsOverThePagePassedThrough() {
        show()
        compose.mainClock.autoAdvance = false

        compose.runOnIdle { selected = LibraryContentType.GENRES }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(64L)
        compose.runOnIdle {
            assertTrue("the first tap must still be animating", pagerState.isScrollInProgress)
            selected = LibraryContentType.ALBUMS
        }
        compose.mainClock.autoAdvance = true

        assertInSync()
        assertEquals(LibraryContentType.ALBUMS, selected)
        assertEquals(emptyList<LibraryContentType>(), reported)
    }

    @Test
    fun givenATouchThatInterruptsATabAnimation_thenTabAndPageEndInSync() {
        show()
        compose.mainClock.autoAdvance = false

        compose.runOnIdle { selected = LibraryContentType.ALBUMS }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(32L)
        compose.runOnIdle { assertTrue("the tap must still be animating", pagerState.isScrollInProgress) }
        compose.mainClock.autoAdvance = true
        // A bare touch stops the animation; the pager snaps to the nearest page, whichever it is.
        compose.onNodeWithTag(PAGER).performTouchInput {
            down(center)
            up()
        }

        assertInSync()
    }

    private companion object {
        const val PAGER = "section_pager"
        const val CAROUSEL = "carousel"
    }
}
