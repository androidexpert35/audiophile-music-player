package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.shell

import app.cash.turbine.test
import com.androidexpert35.audiophilemusicplayer.FakeNavigationManager
import com.androidexpert35.audiophilemusicplayer.MainDispatcherRule
import com.androidexpert35.audiophilemusicplayer.TestStringResolver
import com.androidexpert35.audiophilemusicplayer.TestUiErrorMapper
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.PlaybackState
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObservePlaybackStateUseCase
import com.androidexpert35.audiophilemusicplayer.presentation.navigation.AppRoutes
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.BottomNavDestination
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class AppShellViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val navigationManager = FakeNavigationManager()

    private fun viewModel(): AppShellViewModel {
        val observePlayback = mockk<ObservePlaybackStateUseCase> {
            every { this@mockk.invoke() } returns flowOf(PlaybackState.IDLE)
        }
        return AppShellViewModel(
            pausePlaybackUseCase = mockk(relaxed = true),
            resumePlaybackUseCase = mockk(relaxed = true),
            skipNextUseCase = mockk(relaxed = true),
            observePlaybackStateUseCase = observePlayback,
            recordRecentlyPlayedUseCase = mockk(relaxed = true),
            navigationManager = navigationManager,
            stringResolver = TestStringResolver,
            uiErrorMapper = TestUiErrorMapper,
        )
    }

    @Test
    fun `given search is open when its tab is tapped again then a reselection is emitted without navigating`() = runTest {
        navigationManager.onRouteChanged(AppRoutes.Search.route)
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.uiEffect.test {
            viewModel.onEvent(AppShellUiEvent.BottomNavDestinationSelected(BottomNavDestination.SEARCH))
            assertEquals(AppShellUiEffect.DestinationReselected(BottomNavDestination.SEARCH), awaitItem())
        }
        assertNull(navigationManager.lastRoute)
    }

    @Test
    fun `given another tab is open when search is tapped then it navigates to search`() = runTest {
        navigationManager.onRouteChanged(AppRoutes.Library.route)
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.uiEffect.test {
            viewModel.onEvent(AppShellUiEvent.BottomNavDestinationSelected(BottomNavDestination.SEARCH))
            advanceUntilIdle()
            expectNoEvents()
        }
        assertEquals(AppRoutes.Search.route, navigationManager.lastRoute)
    }

    private fun AppShellViewModel.isPlayerOpen() = uiState.value.data?.isPlayerOpen

    @Test
    fun `given the player opened the equalizer when it is left then the player comes back once`() = runTest {
        navigationManager.onRouteChanged(AppRoutes.Library.route)
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onEvent(AppShellUiEvent.MiniPlayerClicked)
        viewModel.onEvent(AppShellUiEvent.OpenEqualizerFromPlayer)
        advanceUntilIdle()
        assertEquals(AppRoutes.SettingsEqualizer.route, navigationManager.lastRoute)

        navigationManager.onRouteChanged(AppRoutes.SettingsEqualizer.route)
        advanceUntilIdle()
        assertEquals(false, viewModel.isPlayerOpen())

        navigationManager.onRouteChanged(AppRoutes.Library.route)
        advanceUntilIdle()
        assertEquals(true, viewModel.isPlayerOpen())

        navigationManager.onRouteChanged(AppRoutes.Search.route)
        advanceUntilIdle()
        assertEquals(false, viewModel.isPlayerOpen())
    }

    @Test
    fun `given settings opened the equalizer when it is left then the player stays closed`() = runTest {
        navigationManager.onRouteChanged(AppRoutes.SettingsEqualizer.route)
        val viewModel = viewModel()
        advanceUntilIdle()

        navigationManager.onRouteChanged(AppRoutes.SettingsAudioEngine.route)
        advanceUntilIdle()

        assertEquals(false, viewModel.isPlayerOpen())
    }

    @Test
    fun `given the player covers the equalizer when the equalizer is chosen then the player just closes`() = runTest {
        navigationManager.onRouteChanged(AppRoutes.SettingsEqualizer.route)
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onEvent(AppShellUiEvent.MiniPlayerClicked)
        viewModel.onEvent(AppShellUiEvent.OpenEqualizerFromPlayer)
        advanceUntilIdle()

        assertEquals(false, viewModel.isPlayerOpen())
        assertNull(navigationManager.lastRoute)
        navigationManager.onRouteChanged(AppRoutes.SettingsAudioEngine.route)
        advanceUntilIdle()
        assertEquals(false, viewModel.isPlayerOpen())
    }

    @Test
    fun `given the activity is recreated on the equalizer when it is left then the player still comes back`() = runTest {
        navigationManager.onRouteChanged(AppRoutes.Library.route)
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onEvent(AppShellUiEvent.OpenEqualizerFromPlayer)
        listOf(AppRoutes.SettingsEqualizer.route, null, AppRoutes.SettingsEqualizer.route, AppRoutes.Library.route)
            .forEach { route ->
                navigationManager.onRouteChanged(route)
                advanceUntilIdle()
            }

        assertEquals(true, viewModel.isPlayerOpen())
    }

    @Test
    fun `given the player was dismissed over the equalizer when the equalizer is left then it stays closed`() = runTest {
        navigationManager.onRouteChanged(AppRoutes.Library.route)
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onEvent(AppShellUiEvent.OpenEqualizerFromPlayer)
        navigationManager.onRouteChanged(AppRoutes.SettingsEqualizer.route)
        advanceUntilIdle()
        viewModel.onEvent(AppShellUiEvent.MiniPlayerClicked)
        viewModel.onEvent(AppShellUiEvent.ClosePlayer)
        navigationManager.onRouteChanged(AppRoutes.Library.route)
        advanceUntilIdle()

        assertEquals(false, viewModel.isPlayerOpen())
    }
}
