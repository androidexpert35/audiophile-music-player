package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.settings

import com.androidexpert35.audiophilemusicplayer.FakeNavigationManager
import com.androidexpert35.audiophilemusicplayer.MainDispatcherRule
import com.androidexpert35.audiophilemusicplayer.TestStringResolver
import com.androidexpert35.audiophilemusicplayer.TestUiErrorMapper
import app.cash.turbine.test
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.UsbAudioStatus
import com.androidexpert35.audiophilemusicplayer.domain.model.common.PlaybackResourceError
import com.androidexpert35.audiophilemusicplayer.domain.model.library.LibraryDisplayPreferences
import com.androidexpert35.audiophilemusicplayer.domain.model.library.LibrarySectionDisplayPreference
import com.androidexpert35.audiophilemusicplayer.domain.model.library.MusicFolder
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObserveAudiophileEngineEnabledUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObserveClearQueueOnExitUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObserveLibraryDisplayPreferencesUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObserveMusicFoldersUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObserveUsbAudioStatusUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.SetAudiophileEngineEnabledUseCase
import com.tony.coreui.domain.resource.Resource
import io.mockk.coEvery
import io.mockk.coVerify
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsCategory
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryContentType
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val observeAudiophileEngineEnabledUseCase = mockk<ObserveAudiophileEngineEnabledUseCase>()
    private val observeUsbAudioStatusUseCase = mockk<ObserveUsbAudioStatusUseCase>()
    private val observeMusicFoldersUseCase = mockk<ObserveMusicFoldersUseCase>()
    private val observeLibraryDisplayPreferencesUseCase = mockk<ObserveLibraryDisplayPreferencesUseCase>()
    private val observeClearQueueOnExitUseCase = mockk<ObserveClearQueueOnExitUseCase>()
    private val setAudiophileEngineEnabledUseCase = mockk<SetAudiophileEngineEnabledUseCase>()
    private val navigationManager = FakeNavigationManager()

    private val audiophileEnabledFlow = MutableStateFlow(false)
    private val usbAudioStatusFlow = MutableStateFlow(UsbAudioStatus())
    private val musicFoldersFlow = MutableStateFlow(emptyList<MusicFolder>())
    private val libraryDisplayPreferencesFlow = MutableStateFlow(LibraryDisplayPreferences())
    private val clearQueueOnExitFlow = MutableStateFlow(false)

    /** Derived so adding a catalogue section never silently stales these expectations. */
    private val sectionCount = LibraryContentType.orderableEntries.size

    @Test
    fun `given every source flow when combined then hub model reflects all category subtitles`() = runTest {
        stubObservationUseCases()
        audiophileEnabledFlow.value = true
        usbAudioStatusFlow.value = UsbAudioStatus(isDeviceConnected = true)
        musicFoldersFlow.value = listOf(
            MusicFolder(id = "1", displayPath = "Music", storageLabel = "Internal storage")
        )
        clearQueueOnExitFlow.value = true

        val viewModel = createViewModel()
        advanceUntilIdle()

        val model = viewModel.uiState.value.data
        assertEquals(true, model?.audiophileEngineEnabled)
        assertEquals(true, model?.isUsbDacConnected)
        assertEquals(1, model?.musicFolderCount)
        assertEquals(sectionCount, model?.totalLibrarySectionCount)
        assertEquals(sectionCount, model?.visibleLibrarySectionCount)
        assertEquals(true, model?.clearQueueOnExit)
    }

    @Test
    fun `given a hidden section when preferences are observed then visible count excludes it`() = runTest {
        stubObservationUseCases()
        libraryDisplayPreferencesFlow.value = LibraryDisplayPreferences(
            sections = mapOf("PLAYLISTS" to LibrarySectionDisplayPreference(isVisible = false))
        )

        val viewModel = createViewModel()
        advanceUntilIdle()

        val model = viewModel.uiState.value.data
        assertEquals(sectionCount, model?.totalLibrarySectionCount)
        assertEquals(sectionCount - 1, model?.visibleLibrarySectionCount)
    }

    @Test
    fun `given open category event when handled then the category route is requested`() = runTest {
        stubObservationUseCases()
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onEvent(SettingsUiEvent.OpenCategory(SettingsCategory.USB))
        advanceUntilIdle()

        assertEquals(SettingsCategory.USB.route, navigationManager.lastRoute)
    }

    @Test
    fun `given engine toggle on the audio path card when persistence succeeds then the engine is on`() = runTest {
        stubObservationUseCases()
        coEvery { setAudiophileEngineEnabledUseCase.invoke(true) } returns Resource.Success(Unit)
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onEvent(SettingsUiEvent.SetAudiophileEngineEnabled(true))
        advanceUntilIdle()

        coVerify(exactly = 1) { setAudiophileEngineEnabledUseCase.invoke(true) }
        val model = viewModel.uiState.value.data
        assertEquals(true, model?.audiophileEngineEnabled)
        assertFalse(model?.isAudiophileEngineSwitchInProgress ?: true)
    }

    @Test
    fun `given engine already in the requested state when toggled then the use case is not called`() = runTest {
        stubObservationUseCases()
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onEvent(SettingsUiEvent.SetAudiophileEngineEnabled(false))
        advanceUntilIdle()

        coVerify(exactly = 0) { setAudiophileEngineEnabledUseCase.invoke(any()) }
    }

    @Test
    fun `given engine toggle fails when persistence errors then a toggle error effect is emitted`() = runTest {
        stubObservationUseCases()
        coEvery { setAudiophileEngineEnabledUseCase.invoke(true) } returns Resource.Error(
            PlaybackResourceError("engine switch failed")
        )
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.uiEffect.test {
            viewModel.onEvent(SettingsUiEvent.SetAudiophileEngineEnabled(true))
            advanceUntilIdle()

            assertTrue(awaitItem() is SettingsUiEffect.ToggleError)
            cancelAndIgnoreRemainingEvents()
        }
        val model = viewModel.uiState.value.data
        assertFalse(model?.isAudiophileEngineSwitchInProgress ?: true)
        assertFalse(model?.audiophileEngineEnabled ?: true)
    }

    @Test
    fun `given a switch in progress when toggled again or sources emit then one call and the flag survives`() = runTest {
        stubObservationUseCases()
        val pending = CompletableDeferred<Resource<Unit>>()
        coEvery { setAudiophileEngineEnabledUseCase.invoke(true) } coAnswers { pending.await() }
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onEvent(SettingsUiEvent.SetAudiophileEngineEnabled(true))
        advanceUntilIdle()
        usbAudioStatusFlow.value = UsbAudioStatus(isDeviceConnected = true)
        advanceUntilIdle()
        viewModel.onEvent(SettingsUiEvent.SetAudiophileEngineEnabled(true))
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.data?.isAudiophileEngineSwitchInProgress == true)
        assertEquals(true, viewModel.uiState.value.data?.isUsbDacConnected)
        coVerify(exactly = 1) { setAudiophileEngineEnabledUseCase.invoke(true) }

        pending.complete(Resource.Success(Unit))
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.data?.isAudiophileEngineSwitchInProgress ?: true)
    }

    private fun stubObservationUseCases() {
        every { observeAudiophileEngineEnabledUseCase.invoke() } returns audiophileEnabledFlow
        every { observeUsbAudioStatusUseCase.invoke() } returns usbAudioStatusFlow
        every { observeMusicFoldersUseCase.invoke() } returns musicFoldersFlow
        every { observeLibraryDisplayPreferencesUseCase.invoke() } returns libraryDisplayPreferencesFlow
        every { observeClearQueueOnExitUseCase.invoke() } returns clearQueueOnExitFlow
    }

    private fun createViewModel(): SettingsViewModel = SettingsViewModel(
        observeAudiophileEngineEnabledUseCase = observeAudiophileEngineEnabledUseCase,
        observeUsbAudioStatusUseCase = observeUsbAudioStatusUseCase,
        observeMusicFoldersUseCase = observeMusicFoldersUseCase,
        observeLibraryDisplayPreferencesUseCase = observeLibraryDisplayPreferencesUseCase,
        observeClearQueueOnExitUseCase = observeClearQueueOnExitUseCase,
        setAudiophileEngineEnabledUseCase = setAudiophileEngineEnabledUseCase,
        navigationManager = navigationManager,
        stringResolver = TestStringResolver,
        uiErrorMapper = TestUiErrorMapper,
    )
}
