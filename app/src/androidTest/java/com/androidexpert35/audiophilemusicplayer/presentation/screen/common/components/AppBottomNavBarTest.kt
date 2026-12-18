package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileNight
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import org.junit.Rule
import org.junit.Test

/** Verify that the refracting selection follows both taps and drags. */
class AppBottomNavBarTest {
    @get:Rule
    val compose = createComposeRule()

    private fun tab(destination: BottomNavDestination) = compose.onNodeWithContentDescription(
        InstrumentationRegistry.getInstrumentation().targetContext.getString(destination.labelRes)
    )

    @Test
    fun selectionFollowsTapAndDrag() {
        compose.setContent {
            AudiophileMusicPlayerTheme {
                var current by remember { mutableStateOf(BottomNavDestination.LIBRARY) }
                val backdrop = rememberLayerBackdrop()
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Box(Modifier.fillMaxSize().layerBackdrop(backdrop).background(AudiophileNight))
                    AppBottomNavBar(backdrop, current.route, { current = it })
                }
            }
        }
        tab(BottomNavDestination.LIBRARY).assertIsSelected()
        tab(BottomNavDestination.SEARCH).performClick()
        compose.waitForIdle()
        tab(BottomNavDestination.SEARCH).assertIsSelected().performTouchInput {
            swipe(center, center.copy(x = center.x + width))
        }
        compose.waitForIdle()
        tab(BottomNavDestination.SETTINGS).assertIsSelected()
    }
}
