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

    private fun AppShellViewModel.isEqualizerOverPlayer() = uiState.value.data?.isEqualizerOverPlayer

    @Test
    fun `given the player opened the equalizer when it is left then the player is still open`() = runTest {
        navigationManager.onRouteChanged(AppRoutes.Library.route)
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onEvent(AppShellUiEvent.MiniPlayerClicked)
        viewModel.onEvent(AppShellUiEvent.OpenEqualizerFromPlayer)
        advanceUntilIdle()
        // The equalizer lies above the player: no page changes underneath.
        assertNull(navigationManager.lastRoute)
        assertEquals(true, viewModel.isPlayerOpen())
        assertEquals(true, viewModel.isEqualizerOverPlayer())

        viewModel.onEvent(AppShellUiEvent.CloseEqualizerOverPlayer)
        advanceUntilIdle()
        assertEquals(true, viewModel.isPlayerOpen())
        assertEquals(false, viewModel.isEqualizerOverPlayer())
    }

    @Test
    fun `given the player covers the equalizer page when the equalizer is chosen then the player just closes`() = runTest {
        navigationManager.onRouteChanged(AppRoutes.SettingsEqualizer.route)
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onEvent(AppShellUiEvent.MiniPlayerClicked)
        viewModel.onEvent(AppShellUiEvent.OpenEqualizerFromPlayer)
        advanceUntilIdle()

        assertEquals(false, viewModel.isPlayerOpen())
        assertEquals(false, viewModel.isEqualizerOverPlayer())
        assertNull(navigationManager.lastRoute)
    }

    @Test
    fun `given the activity is recreated when the same route returns then the open layers stay`() = runTest {
        navigationManager.onRouteChanged(AppRoutes.Library.route)
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onEvent(AppShellUiEvent.MiniPlayerClicked)
        viewModel.onEvent(AppShellUiEvent.OpenEqualizerFromPlayer)
        listOf(null, AppRoutes.Library.route).forEach { route ->
            navigationManager.onRouteChanged(route)
            advanceUntilIdle()
        }

        assertEquals(true, viewModel.isPlayerOpen())
        assertEquals(true, viewModel.isEqualizerOverPlayer())
    }

    @Test
    fun `given open layers when another page is shown then they all close`() = runTest {
        navigationManager.onRouteChanged(AppRoutes.Library.route)
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onEvent(AppShellUiEvent.MiniPlayerClicked)
        viewModel.onEvent(AppShellUiEvent.OpenEqualizerFromPlayer)
        navigationManager.onRouteChanged(AppRoutes.AlbumOverview.route)
        advanceUntilIdle()

        assertEquals(false, viewModel.isPlayerOpen())
        assertEquals(false, viewModel.isEqualizerOverPlayer())
    }

    @Test
    fun `given the player was closed when a late equalizer exit arrives then it stays closed`() = runTest {
        navigationManager.onRouteChanged(AppRoutes.Library.route)
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onEvent(AppShellUiEvent.MiniPlayerClicked)
        viewModel.onEvent(AppShellUiEvent.ClosePlayer)
        viewModel.onEvent(AppShellUiEvent.CloseEqualizerOverPlayer)
        advanceUntilIdle()

        assertEquals(false, viewModel.isPlayerOpen())
    }
}
