package com.androidexpert35.audiophilemusicplayer.presentation.screen

import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingUiEvent
import com.androidexpert35.audiophilemusicplayer.domain.model.library.MusicFolderStatus
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.common.LibraryResourceError
import com.androidexpert35.audiophilemusicplayer.domain.model.library.MusicFolder
import com.androidexpert35.audiophilemusicplayer.presentation.screen.onboarding.components.OnboardingEditorialContent
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsViewport
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingFailure
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingState
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingUiModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Verifies the reference onboarding artboard positions without requiring a real folder grant. */
class OnboardingEditorialTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun welcomeArtboardKeepsHeadlineAndActionDimensions() {
        var density = 1f
        var bottomInsetPx = 0f
        var chooseLabel = ""
        compose.setContent {
            val system = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(system.density, 1f)) {
                AudiophileMusicPlayerTheme {
                    Box(Modifier.size(390.dp, 844.dp).testTag("reference_frame")) {
                        SettingsViewport {
                            density = LocalDensity.current.density
                            bottomInsetPx = maxOf(with(LocalDensity.current) { 28.dp.toPx() }, WindowInsets.navigationBars.getBottom(LocalDensity.current) + with(LocalDensity.current) { 12.dp.toPx() })
                            chooseLabel = stringResource(R.string.onboarding_folder_action)
                            OnboardingEditorialContent(OnboardingUiModel(OnboardingState.RequiresMusicFolder())) {}
                        }
                    }
                }
            }
        }
        val root = compose.onNodeWithTag("reference_frame").fetchSemanticsNode().boundsInRoot
        val title = compose.onNodeWithTag("onboarding_headline").fetchSemanticsNode().boundsInRoot
        val choose = compose.onNodeWithText(chooseLabel).fetchSemanticsNode().boundsInRoot
        assertEquals(16f * density, title.left - root.left, 1.5f)
        assertEquals(444f * density, title.top - root.top, 2f)
        assertEquals(52f * density, choose.height, 1.5f)
        assertEquals(358f * density, choose.width, 1.5f)
        val actions = compose.onNodeWithTag("onboarding_actions").fetchSemanticsNode().boundsInRoot
        assertEquals(bottomInsetPx, root.bottom - actions.bottom, 1.5f)
    }

    @Test
    fun selectedFoldersKeepContinuePinnedAndFullWidth() {
        var density = 1f
        var bottomInsetPx = 0f
        compose.setContent {
            val system = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(system.density, 1f)) {
                AudiophileMusicPlayerTheme {
                    Box(Modifier.size(390.dp, 844.dp).testTag("reference_frame")) {
                        SettingsViewport {
                            density = LocalDensity.current.density
                            bottomInsetPx = maxOf(with(LocalDensity.current) { 28.dp.toPx() },
                                WindowInsets.navigationBars.getBottom(LocalDensity.current) + with(LocalDensity.current) { 12.dp.toPx() })
                            OnboardingEditorialContent(
                                OnboardingUiModel(OnboardingState.RequiresMusicFolder(),
                                    listOf(MusicFolder("internal", "Music", "Internal"))),
                            ) {}
                        }
                    }
                }
            }
        }
        val root = compose.onNodeWithTag("reference_frame").fetchSemanticsNode().boundsInRoot
        val button = compose.onNodeWithTag("onboarding_continue").fetchSemanticsNode().boundsInRoot
        assertEquals(16f * density, button.left - root.left, 1.5f)
        assertEquals(358f * density, button.width, 1.5f)
        assertEquals(52f * density, button.height, 1.5f)
        assertEquals(bottomInsetPx, root.bottom - button.bottom, 1.5f)
    }

    @Test
    fun scanningKeepsHeadlineAndFileCardAtReferencePositions() {
        var density = 1f
        compose.setContent {
            val system = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(system.density, 1f)) {
                AudiophileMusicPlayerTheme {
                    Box(Modifier.size(390.dp, 844.dp).testTag("reference_frame")) {
                        SettingsViewport {
                            density = LocalDensity.current.density
                            OnboardingEditorialContent(OnboardingUiModel(
                                OnboardingState.Scanning(0.62f, "Music/Album/song.flac")
                            )) {}
                        }
                    }
                }
            }
        }
        val root = compose.onNodeWithTag("reference_frame").fetchSemanticsNode().boundsInRoot
        val title = compose.onNodeWithTag("onboarding_headline").fetchSemanticsNode().boundsInRoot
        val actions = compose.onNodeWithTag("onboarding_actions").fetchSemanticsNode().boundsInRoot
        assertEquals(444f * density, title.top - root.top, 2f)
        assertEquals(66f * density, actions.height, 1.5f)
    }

    @Test
    fun allRecoveryActionsRemainAvailableOnShortWindowWithLargerFont() {
        var retryLabel = ""
        var chooseLabel = ""
        var reportLabel = ""
        compose.setContent {
            val system = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(system.density, 1.3f)) {
                AudiophileMusicPlayerTheme {
                    Box(Modifier.size(360.dp, 640.dp)) {
                        SettingsViewport {
                            retryLabel = stringResource(R.string.onboarding_retry_action)
                            chooseLabel = stringResource(R.string.onboarding_choose_another_folder)
                            reportLabel = stringResource(R.string.bug_report_action)
                            val failure = OnboardingFailure(LibraryResourceError.STORAGE_UNAVAILABLE,
                                "The storage containing your music is unavailable. Reconnect it and try again.")
                            OnboardingEditorialContent(OnboardingUiModel(OnboardingState.IndexingFailed(failure))) {}
                        }
                    }
                }
            }
        }
        compose.onNodeWithText(retryLabel).assertHasClickAction().assertIsDisplayed()
        compose.onNodeWithText(chooseLabel).assertHasClickAction().assertIsDisplayed()
        compose.onNodeWithText(reportLabel).assertHasClickAction().assertIsDisplayed()
    }

    @Test
    fun readyKeepsReferenceHeadlineAndHasNoAction() {
        var density = 1f
        var chooseLabel = ""
        compose.setContent {
            val system = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(system.density, 1f)) {
                AudiophileMusicPlayerTheme {
                    Box(Modifier.size(390.dp, 844.dp).testTag("reference_frame")) {
                        SettingsViewport {
                            density = LocalDensity.current.density
                            chooseLabel = stringResource(R.string.onboarding_folder_action)
                            OnboardingEditorialContent(OnboardingUiModel(OnboardingState.Completed)) {}
                        }
                    }
                }
            }
        }
        val root = compose.onNodeWithTag("reference_frame").fetchSemanticsNode().boundsInRoot
        val title = compose.onNodeWithTag("onboarding_headline").fetchSemanticsNode().boundsInRoot
        assertEquals(444f * density, title.top - root.top, 2f)
        compose.onNodeWithText(chooseLabel).assertDoesNotExist()
    }

    @Test
    fun failedScanListsFoldersAndRemovesTheTappedOne() {
        val events = mutableListOf<OnboardingUiEvent>()
        var removeLabel = ""
        var retryLabel = ""
        compose.setContent {
            AudiophileMusicPlayerTheme {
                Box(Modifier.size(390.dp, 844.dp)) {
                    SettingsViewport {
                        removeLabel = stringResource(R.string.cd_onboarding_remove_folder, "FLAC")
                        retryLabel = stringResource(R.string.onboarding_retry_action)
                        OnboardingEditorialContent(
                            OnboardingUiModel(
                                OnboardingState.IndexingFailed(OnboardingFailure(LibraryResourceError.STORAGE_UNAVAILABLE, "")),
                                listOf(
                                    MusicFolder("internal", "Music", "Internal"),
                                    MusicFolder("sd", "FLAC", "SD card", MusicFolderStatus.STORAGE_UNAVAILABLE),
                                ),
                            ),
                        ) { events += it }
                    }
                }
            }
        }
        compose.onNodeWithText(retryLabel).assertIsDisplayed()
        compose.onNodeWithContentDescription(removeLabel).performScrollTo().performClick()
        assertEquals(listOf<OnboardingUiEvent>(OnboardingUiEvent.RemoveFolderTapped("sd")), events)
    }
}
