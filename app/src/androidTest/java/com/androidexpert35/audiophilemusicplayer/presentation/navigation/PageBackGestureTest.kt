package com.androidexpert35.audiophilemusicplayer.presentation.navigation

import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedDispatcher
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Performs the system Back gesture on real pages and checks that they follow the app's motion. */
class PageBackGestureTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var navController: NavHostController

    @Before
    fun openAlbumFromLibrary() {
        compose.setContent {
            navController = rememberNavController()
            PageNavHost(navController, AppRoutes.Library.route, route = null, isCovered = { false }) {
                composable(AppRoutes.Library.route) { Box(Modifier.fillMaxSize().testTag(LIBRARY)) }
                composable(ALBUM) { Box(Modifier.fillMaxSize().testTag(ALBUM)) }
            }
        }
        compose.runOnIdle { navController.navigate(ALBUM) }
        compose.onNodeWithTag(ALBUM).assertIsDisplayed()
    }

    @Test
    fun givenAnAlbum_whenTheBackGestureProgresses_thenThePageSlidesAtFullSize() {
        val atRest = compose.onNodeWithTag(ALBUM).fetchSemanticsNode().boundsInRoot

        back { dispatchOnBackStarted(event(0f)) }
        back { dispatchOnBackProgressed(event(0.5f)) }

        val page = compose.onNodeWithTag(ALBUM).fetchSemanticsNode()
        // The transform reaches the position, so a shrinking page would also move down.
        assertTrue("The page must slide to the right", page.positionInRoot.x > 0f)
        assertEquals("The page must not shrink", atRest.top, page.positionInRoot.y, 0.5f)
        assertEquals("The page must keep its height", atRest.height, page.boundsInRoot.height, 0.5f)

        val pageBelow = compose.onNodeWithTag(LIBRARY).fetchSemanticsNode()
        assertTrue("The page below must come in from the left", pageBelow.positionInRoot.x < 0f)
        assertEquals("The page below must not be scaled", 0f, pageBelow.positionInRoot.y, 0.5f)
    }

    @Test
    fun givenTheGestureInProgress_whenItIsCancelled_thenTheAlbumStays() {
        back { dispatchOnBackStarted(event(0f)) }
        back { dispatchOnBackProgressed(event(0.5f)) }
        back { dispatchOnBackCancelled() }

        assertEquals(ALBUM, navController.currentDestination?.route)
        assertEquals(0f, compose.onNodeWithTag(ALBUM).fetchSemanticsNode().positionInRoot.x, 0.5f)
    }

    @Test
    fun givenTheGestureInProgress_whenItCompletes_thenTheLibraryReturns() {
        back { dispatchOnBackStarted(event(0f)) }
        back { dispatchOnBackProgressed(event(0.5f)) }
        back { onBackPressed() }

        assertEquals(AppRoutes.Library.route, navController.currentDestination?.route)
        compose.onNodeWithTag(LIBRARY).assertIsDisplayed()
        compose.onNodeWithTag(ALBUM).assertDoesNotExist()
    }

    private fun back(action: OnBackPressedDispatcher.() -> Unit) {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.action() }
        compose.waitForIdle()
    }

    private fun event(progress: Float) = BackEventCompat(0f, 0f, progress, BackEventCompat.EDGE_LEFT)

    private companion object {
        const val LIBRARY = "library"
        const val ALBUM = "album"
    }
}
