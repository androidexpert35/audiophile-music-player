package com.androidexpert35.audiophilemusicplayer.presentation.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.QualityBadge
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.ArtistEditorialActions
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryViewport
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerQualityTag
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsToggleCard
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsViewport
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Keeps visual spacing aligned with the 390 px artboard even on zoomed display densities. */
class EditorialSpacingTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun settingsSwitchAndDescriptionUseReferenceDimensions() {
        var referenceDensity = 0f
        compose.setContent {
            val system = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(system.density, 1f)) {
                AudiophileMusicPlayerTheme {
                    SettingsViewport {
                        referenceDensity = LocalDensity.current.density
                        SettingsToggleCard(
                            title = "Audio mode",
                            description = "Audio mode description",
                            checked = false,
                            onCheckedChange = {},
                        )
                    }
                }
            }
        }

        val switch = compose.onNodeWithContentDescription("Audio mode").fetchSemanticsNode().boundsInRoot
        val description = compose.onNodeWithText("Audio mode description").fetchSemanticsNode().boundsInRoot
        assertEquals(52f * referenceDensity, switch.width, 1.5f)
        assertEquals(32f * referenceDensity, switch.height, 1.5f)
        assertEquals(6f * referenceDensity, description.top - switch.bottom, 1.5f)
    }

    @Test
    fun artistPillsAndQualityBadgesKeepTheirVisualSpacing() {
        var referenceDensity = 0f
        var playLabel = ""
        var shuffleLabel = ""
        compose.setContent {
            AudiophileMusicPlayerTheme {
                LibraryViewport(shellBottomPadding = 0.dp, useSystemFontScale = false) {
                    referenceDensity = LocalDensity.current.density
                    playLabel = stringResource(R.string.artist_description_play_label)
                    shuffleLabel = stringResource(R.string.artist_description_shuffle_label)
                    Column {
                        ArtistEditorialActions(false, {}, {}, {}, Modifier.testTag("artist-actions"))
                        QualityBadge(PlayerQualityTag.HiRes, Modifier.testTag("hi-res"))
                        QualityBadge(PlayerQualityTag.Dsd("DSD64"), Modifier.testTag("dsd"))
                    }
                }
            }
        }

        val actions = compose.onNodeWithTag("artist-actions").fetchSemanticsNode().boundsInRoot
        val play = compose.onNodeWithText(playLabel).fetchSemanticsNode().boundsInRoot
        val shuffle = compose.onNodeWithText(shuffleLabel).fetchSemanticsNode().boundsInRoot
        assertEquals(44f * referenceDensity, actions.height, 1.5f)
        assertEquals(10f * referenceDensity, shuffle.left - play.right, 1.5f)
        for (tag in listOf("hi-res", "dsd")) {
            val badge = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
            assertEquals(16f * referenceDensity, badge.height, 2f)
        }
    }
}
