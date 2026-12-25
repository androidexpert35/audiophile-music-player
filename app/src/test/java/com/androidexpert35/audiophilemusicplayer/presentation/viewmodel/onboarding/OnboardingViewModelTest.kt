package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding

import com.androidexpert35.audiophilemusicplayer.FakeNavigationManager
import com.androidexpert35.audiophilemusicplayer.MainDispatcherRule
import com.androidexpert35.audiophilemusicplayer.TestStringResolver
import com.androidexpert35.audiophilemusicplayer.TestUiErrorMapper
import com.androidexpert35.audiophilemusicplayer.domain.model.common.LibraryResourceError
import com.androidexpert35.audiophilemusicplayer.domain.model.indexing.MediaIndexingProgress
import com.androidexpert35.audiophilemusicplayer.domain.model.library.MusicFolder
import com.androidexpert35.audiophilemusicplayer.domain.model.library.MusicFolderStatus
import com.androidexpert35.audiophilemusicplayer.domain.usecase.AddMusicFolderUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.HasMusicFoldersUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.IsMediaLibraryIndexedUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObserveMusicFoldersUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.RemoveMusicFolderUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ReportBugUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ScanAndIndexMediaUseCase
import com.tony.coreui.domain.resource.Resource
import com.tony.coreui.domain.resource.ResourceError
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val scanAndIndexMediaUseCase = mockk<ScanAndIndexMediaUseCase>()
    private val isMediaLibraryIndexedUseCase = mockk<IsMediaLibraryIndexedUseCase>()
    private val hasMusicFoldersUseCase = mockk<HasMusicFoldersUseCase>()
    private val addMusicFolderUseCase = mockk<AddMusicFolderUseCase>()
    private val removeMusicFolderUseCase = mockk<RemoveMusicFolderUseCase>()
    private val reportBugUseCase = mockk<ReportBugUseCase>()
    private val selectedFolders = MutableStateFlow<List<MusicFolder>>(emptyList())
    private val observeMusicFoldersUseCase = mockk<ObserveMusicFoldersUseCase>().also {
        every { it.invoke() } returns selectedFolders
    }
    private val navigationManager = FakeNavigationManager()

    @Test
    fun `reporting keeps the original failure and prevents duplicate drafts`() = runTest {
        val failure = LibraryResourceError.SCAN_READ_FAILED
        every { scanAndIndexMediaUseCase.invoke() } returns flowOf(Resource.Error(failure))
        val completion = CompletableDeferred<Resource<Unit>>()
        coEvery { reportBugUseCase.invoke(failure) } coAnswers { completion.await() }
        val viewModel = createViewModel()
        viewModel.onEvent(OnboardingUiEvent.RetryIndexing)
        advanceUntilIdle()
        assertEquals(false, viewModel.uiState.value.showErrorDialog)
        assertEquals(failure, (viewModel.uiState.value.data?.state as OnboardingState.IndexingFailed).failure.error)
        viewModel.onEvent(OnboardingUiEvent.ReportBug)
        viewModel.onEvent(OnboardingUiEvent.ReportBug)
        runCurrent()
        assertTrue(viewModel.uiState.value.data?.preparingReport == true)
        completion.complete(Resource.Error(ResourceError.ServiceError("No email app installed", null)))
        advanceUntilIdle()
        coVerify(exactly = 1) { reportBugUseCase.invoke(failure) }
        assertEquals("No email app installed", viewModel.uiState.value.data?.reportFailure)
        assertEquals(false, viewModel.uiState.value.data?.preparingReport)
        assertEquals(failure, (viewModel.uiState.value.data?.state as OnboardingState.IndexingFailed).failure.error)
        assertEquals(false, viewModel.uiState.value.showErrorDialog)
    }

    @Test
    fun `given the system folder picker is missing then a dedicated non retryable error is shown`() = runTest {
        val viewModel = createViewModel()

        viewModel.onEvent(OnboardingUiEvent.MusicFolderPickerUnavailable)
        advanceUntilIdle()

        val state = viewModel.uiState.value.data?.state as OnboardingState.RequiresMusicFolder
        assertEquals(LibraryResourceError.FOLDER_PICKER_UNAVAILABLE, state.failure?.error)
        assertEquals(false, state.failure?.canRetry)
        assertEquals(OnboardingScreenKind.FolderFailed, viewModel.uiState.value.data?.screenKind())
        coVerify(exactly = 0) { addMusicFolderUseCase.invoke(any()) }
    }

    @Test
    fun `given missing permission and no folder when initialized then the folder step is shown`() = runTest {
        // The audio permission is optional: the folder grant is what the library is built from.
        coEvery { hasMusicFoldersUseCase.invoke() } returns false
        val viewModel = createViewModel()

        viewModel.onEvent(OnboardingUiEvent.Initialize(hasMediaPermission = false))
        advanceUntilIdle()

        assertEquals(OnboardingState.RequiresMusicFolder(), viewModel.uiState.value.data?.state)
        assertEquals(false, viewModel.uiState.value.data?.audioPermissionGranted)
    }

    @Test
    fun `given missing permission and a cached library when initialized then onboarding is skipped`() = runTest {
        coEvery { hasMusicFoldersUseCase.invoke() } returns true
        coEvery { isMediaLibraryIndexedUseCase.invoke() } returns true
        val viewModel = createViewModel()
        val effect = async(start = CoroutineStart.UNDISPATCHED) { viewModel.uiEffect.first() }

        viewModel.onEvent(OnboardingUiEvent.Initialize(hasMediaPermission = false))

        assertEquals(OnboardingUiEffect.NavigateToHome, effect.await())
    }

    @Test
    fun `given the permission is denied then the folder step stays usable`() = runTest {
        coEvery { hasMusicFoldersUseCase.invoke() } returns false
        val viewModel = createViewModel()
        viewModel.onEvent(OnboardingUiEvent.Initialize(hasMediaPermission = false))
        advanceUntilIdle()

        viewModel.onEvent(OnboardingUiEvent.PermissionResult(granted = false))
        advanceUntilIdle()

        assertEquals(OnboardingState.RequiresMusicFolder(), viewModel.uiState.value.data?.state)
    }

    @Test
    fun `given a folder is selected when a second pick is cancelled then the first folder is kept`() = runTest {
        selectedFolders.value = listOf(MusicFolder(id = FOLDER_ID, displayPath = "Music", storageLabel = "Internal"))
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onEvent(OnboardingUiEvent.MusicFolderPicked(folderId = null))
        advanceUntilIdle()

        assertEquals(OnboardingState.RequiresMusicFolder(), viewModel.uiState.value.data?.state)
        assertEquals(1, viewModel.uiState.value.data?.selectedFolders?.size)
        coVerify(exactly = 0) { scanAndIndexMediaUseCase.invoke() }
    }

    @Test
    fun `given permission button tapped when handled then permission effect is emitted`() = runTest {
        val viewModel = createViewModel()
        val effectDeferred = async(start = CoroutineStart.UNDISPATCHED) {
            viewModel.uiEffect.first()
        }

        viewModel.onEvent(OnboardingUiEvent.RequestPermissionTapped)

        assertEquals(OnboardingUiEffect.RequestPermission, effectDeferred.await())
    }

    @Test
    fun `given permission granted and no music folder when initialized then state requires a folder`() = runTest {
        coEvery { hasMusicFoldersUseCase.invoke() } returns false

        val viewModel = createViewModel()

        viewModel.onEvent(OnboardingUiEvent.Initialize(hasMediaPermission = true))
        advanceUntilIdle()

        assertEquals(
            OnboardingState.RequiresMusicFolder(),
            viewModel.uiState.value.data?.state
        )
    }

    @Test
    fun `given no music folder when cached index exists then indexing is not skipped`() = runTest {
        // A library indexed before folders existed came from a whole-device scan and must
        // not be trusted: the user is sent back to the folder step instead.
        coEvery { hasMusicFoldersUseCase.invoke() } returns false
        coEvery { isMediaLibraryIndexedUseCase.invoke() } returns true

        val viewModel = createViewModel()

        viewModel.onEvent(OnboardingUiEvent.Initialize(hasMediaPermission = true))
        advanceUntilIdle()

        assertEquals(
            OnboardingState.RequiresMusicFolder(),
            viewModel.uiState.value.data?.state
        )
    }

    @Test
    fun `given folder chooser dismissed when result handled then folder step reports the failed attempt`() = runTest {
        val viewModel = createViewModel()

        viewModel.onEvent(OnboardingUiEvent.MusicFolderPicked(folderId = null))
        advanceUntilIdle()

        assertEquals(
            OnboardingState.RequiresMusicFolder(hasFailedAttempt = true),
            viewModel.uiState.value.data?.state
        )
    }

    @Test
    fun `given folder picked when grant succeeds then more folders can be added before continuing`() = runTest {
        coEvery { addMusicFolderUseCase.invoke(FOLDER_ID) } returns Resource.Success(Unit)
        coEvery { hasMusicFoldersUseCase.invoke() } returns true
        every { scanAndIndexMediaUseCase.invoke() } returns flowOf(
            Resource.Success(
                MediaIndexingProgress(
                    progress = 1f,
                    currentFile = "Music/DSD/01 - So What.dsf",
                    indexedFiles = 1,
                    totalFiles = 1
                )
            )
        )

        val viewModel = createViewModel()
        viewModel.onEvent(OnboardingUiEvent.MusicFolderPicked(folderId = FOLDER_ID))
        advanceUntilIdle()

        // No scan yet: the user may add the SD card's folder too.
        assertEquals(OnboardingState.RequiresMusicFolder(), viewModel.uiState.value.data?.state)
        coVerify(exactly = 0) { scanAndIndexMediaUseCase.invoke() }

        val effectDeferred = async(start = CoroutineStart.UNDISPATCHED) {
            viewModel.uiEffect.first()
        }
        viewModel.onEvent(OnboardingUiEvent.ContinueWithSelectedFolders)

        assertEquals(OnboardingUiEffect.NavigateToHome, effectDeferred.await())
        advanceUntilIdle()

        coVerify(exactly = 1) { addMusicFolderUseCase.invoke(FOLDER_ID) }
        assertEquals(OnboardingState.Completed, viewModel.uiState.value.data?.state)
    }

    @Test
    fun `given no folder selected when continue tapped then the folder step asks for one`() = runTest {
        coEvery { hasMusicFoldersUseCase.invoke() } returns false
        val viewModel = createViewModel()

        viewModel.onEvent(OnboardingUiEvent.ContinueWithSelectedFolders)
        advanceUntilIdle()

        assertEquals(
            OnboardingState.RequiresMusicFolder(hasFailedAttempt = true),
            viewModel.uiState.value.data?.state
        )
        coVerify(exactly = 0) { scanAndIndexMediaUseCase.invoke() }
    }

    @Test
    fun `given folder picked when grant fails then folder step stays actionable`() = runTest {
        coEvery { addMusicFolderUseCase.invoke(FOLDER_ID) } returns Resource.Error(
            ResourceError.StorageError("grant lost")
        )

        val viewModel = createViewModel()

        viewModel.onEvent(OnboardingUiEvent.MusicFolderPicked(folderId = FOLDER_ID))
        advanceUntilIdle()

        assertTrue(
            viewModel.uiState.value.data?.state is OnboardingState.RequiresMusicFolder
        )
        assertEquals(
            TestUiErrorMapper.mapResourceError(LibraryResourceError.FOLDER_FAILED).message,
            (viewModel.uiState.value.data?.state as OnboardingState.RequiresMusicFolder).failure?.message
        )
    }

    @Test
    fun `given scan failure when retry tapped then saved folders are scanned without another grant`() = runTest {
        every { scanAndIndexMediaUseCase.invoke() } returnsMany listOf(
            flowOf(Resource.Error(LibraryResourceError.STORAGE_UNAVAILABLE)),
            flowOf(Resource.Success(MediaIndexingProgress(1f, "song.flac", 1, 1)))
        )
        val viewModel = createViewModel()
        viewModel.onEvent(OnboardingUiEvent.RetryIndexing)
        advanceUntilIdle()

        assertEquals(
            OnboardingState.IndexingFailed(failure(LibraryResourceError.STORAGE_UNAVAILABLE)),
            viewModel.uiState.value.data?.state
        )
        viewModel.onEvent(OnboardingUiEvent.MusicFolderPicked(null))
        advanceUntilIdle()
        assertEquals(
            OnboardingState.IndexingFailed(failure(LibraryResourceError.STORAGE_UNAVAILABLE)),
            viewModel.uiState.value.data?.state
        )

        val effect = async(start = CoroutineStart.UNDISPATCHED) { viewModel.uiEffect.first() }
        viewModel.onEvent(OnboardingUiEvent.RetryIndexing)
        assertEquals(OnboardingUiEffect.NavigateToHome, effect.await())
        advanceUntilIdle()
        assertEquals(OnboardingState.Completed, viewModel.uiState.value.data?.state)
        coVerify(exactly = 0) { addMusicFolderUseCase.invoke(any()) }
    }

    @Test
    fun `given scan throws when collecting then persistent failure replaces scanning`() = runTest {
        every { scanAndIndexMediaUseCase.invoke() } returns flow {
            throw IllegalStateException("Provider unavailable")
        }
        val viewModel = createViewModel()
        viewModel.onEvent(OnboardingUiEvent.RetryIndexing)
        advanceUntilIdle()
        assertEquals(
            OnboardingState.IndexingFailed(failure(LibraryResourceError.SCAN_FAILED)),
            viewModel.uiState.value.data?.state
        )
    }

    @Test
    fun `given permission granted and indexing needed when initialized then state completes and navigation effect is emitted`() = runTest {
        coEvery { hasMusicFoldersUseCase.invoke() } returns true
        every { scanAndIndexMediaUseCase.invoke() } returns flowOf(
            Resource.Success(
                MediaIndexingProgress(
                    progress = 0.45f,
                    currentFile = "Music/Example/Track01.flac",
                    indexedFiles = 1,
                    totalFiles = 2
                )
            ),
            Resource.Success(
                MediaIndexingProgress(
                    progress = 1f,
                    currentFile = "Music/Example/Track02.flac",
                    indexedFiles = 2,
                    totalFiles = 2
                )
            )
        )
        coEvery { isMediaLibraryIndexedUseCase.invoke() } returns false

        val viewModel = createViewModel()
        val effectDeferred = async(start = CoroutineStart.UNDISPATCHED) {
            viewModel.uiEffect.first()
        }

        viewModel.onEvent(OnboardingUiEvent.Initialize(hasMediaPermission = true))

        assertEquals(OnboardingUiEffect.NavigateToHome, effectDeferred.await())
        advanceUntilIdle()

        assertEquals(
            OnboardingState.Completed,
            viewModel.uiState.value.data?.state
        )
    }

    @Test
    fun `given permission granted and cached library when initialized then navigation skips onboarding`() = runTest {
        coEvery { hasMusicFoldersUseCase.invoke() } returns true
        coEvery { isMediaLibraryIndexedUseCase.invoke() } returns true

        val viewModel = createViewModel()
        val effectDeferred = async(start = CoroutineStart.UNDISPATCHED) {
            viewModel.uiEffect.first()
        }

        viewModel.onEvent(OnboardingUiEvent.Initialize(hasMediaPermission = true))

        runCurrent()
        assertTrue(effectDeferred.isCompleted)
        assertEquals(OnboardingUiEffect.NavigateToHome, effectDeferred.await())
        assertEquals(OnboardingState.Checking, viewModel.uiState.value.data?.state)
    }

    @Test
    fun `recoverable folder failure retries the same folder and ignores duplicate taps`() = runTest {
        val completion = CompletableDeferred<Resource<Unit>>()
        var attempts = 0
        coEvery { addMusicFolderUseCase.invoke(FOLDER_ID) } coAnswers {
            if (++attempts == 1) Resource.Error(LibraryResourceError.FOLDER_SAVE_FAILED) else completion.await()
        }
        val viewModel = createViewModel()
        viewModel.onEvent(OnboardingUiEvent.MusicFolderPicked(FOLDER_ID))
        advanceUntilIdle()
        assertEquals(failure(LibraryResourceError.FOLDER_SAVE_FAILED),
            (viewModel.uiState.value.data?.state as OnboardingState.RequiresMusicFolder).failure)
        viewModel.onEvent(OnboardingUiEvent.RetryFolder)
        runCurrent()
        viewModel.onEvent(OnboardingUiEvent.RetryFolder)
        viewModel.onEvent(OnboardingUiEvent.ContinueWithSelectedFolders)
        runCurrent()
        coVerify(exactly = 2) { addMusicFolderUseCase.invoke(FOLDER_ID) }
        coVerify(exactly = 0) { scanAndIndexMediaUseCase.invoke() }
        completion.complete(Resource.Success(Unit))
        advanceUntilIdle()
        assertEquals(OnboardingState.RequiresMusicFolder(), viewModel.uiState.value.data?.state)
    }

    @Test
    fun `unavailable chooser retains the selected folders and replaces the displayed failure`() = runTest {
        selectedFolders.value = listOf(MusicFolder(FOLDER_ID, "Music", "Internal"))
        val viewModel = createViewModel()
        viewModel.onEvent(OnboardingUiEvent.MusicFolderPickerUnavailable)
        advanceUntilIdle()
        assertEquals(OnboardingScreenKind.Folders, viewModel.uiState.value.data?.screenKind())
        assertEquals(LibraryResourceError.FOLDER_PICKER_UNAVAILABLE,
            (viewModel.uiState.value.data?.state as OnboardingState.RequiresMusicFolder).failure?.error)
        assertEquals(1, viewModel.uiState.value.data?.selectedFolders?.size)
    }

    @Test
    fun `unavailable chooser on failed scan preserves retry and reports the visible error`() = runTest {
        every { scanAndIndexMediaUseCase.invoke() } returns flowOf(Resource.Error(LibraryResourceError.STORAGE_UNAVAILABLE))
        coEvery { reportBugUseCase.invoke(LibraryResourceError.FOLDER_PICKER_UNAVAILABLE) } returns Resource.Success(Unit)
        val viewModel = createViewModel()
        viewModel.onEvent(OnboardingUiEvent.RetryIndexing)
        advanceUntilIdle()
        viewModel.onEvent(OnboardingUiEvent.MusicFolderPickerUnavailable)
        advanceUntilIdle()
        assertEquals(OnboardingState.IndexingFailed(failure(LibraryResourceError.FOLDER_PICKER_UNAVAILABLE), true),
            viewModel.uiState.value.data?.state)
        viewModel.onEvent(OnboardingUiEvent.ReportBug)
        advanceUntilIdle()
        coVerify(exactly = 1) { reportBugUseCase.invoke(LibraryResourceError.FOLDER_PICKER_UNAVAILABLE) }
    }

    @Test
    fun `a newer failure clears feedback and ignores the earlier report result`() = runTest {
        val completion = CompletableDeferred<Resource<Unit>>()
        every { scanAndIndexMediaUseCase.invoke() } returns flowOf(Resource.Error(LibraryResourceError.STORAGE_UNAVAILABLE))
        coEvery { reportBugUseCase.invoke(LibraryResourceError.STORAGE_UNAVAILABLE) } coAnswers { completion.await() }
        val viewModel = createViewModel()
        viewModel.onEvent(OnboardingUiEvent.RetryIndexing)
        advanceUntilIdle()
        viewModel.onEvent(OnboardingUiEvent.ReportBug)
        runCurrent()
        viewModel.onEvent(OnboardingUiEvent.MusicFolderPickerUnavailable)
        runCurrent()
        completion.complete(Resource.Error(ResourceError.ServiceError("No email app installed", null)))
        advanceUntilIdle()
        assertEquals(null, viewModel.uiState.value.data?.reportFailure)
        assertEquals(false, viewModel.uiState.value.data?.preparingReport)
        assertEquals(LibraryResourceError.FOLDER_PICKER_UNAVAILABLE,
            (viewModel.uiState.value.data?.state as OnboardingState.IndexingFailed).failure.error)
    }

    @Test
    fun `given a failed scan when a folder is removed then the remaining folders are scanned`() = runTest {
        val viewModel = createFailedScan(MusicFolder(FOLDER_ID, "Music", "Internal"), MusicFolder("sd", "FLAC", "SD card"))
        coEvery { removeMusicFolderUseCase.invoke("sd") } returns Resource.Success(Unit)
        coEvery { hasMusicFoldersUseCase.invoke() } returns true
        every { scanAndIndexMediaUseCase.invoke() } returns flowOf(
            Resource.Success(MediaIndexingProgress(progress = 1f, currentFile = "", indexedFiles = 1, totalFiles = 1))
        )

        viewModel.onEvent(OnboardingUiEvent.RemoveFolderTapped("sd"))
        advanceUntilIdle()

        assertEquals(OnboardingState.Completed, viewModel.uiState.value.data?.state)
        assertEquals(listOf(FOLDER_ID), viewModel.uiState.value.data?.selectedFolders?.map { it.id })
        verify(exactly = 2) { scanAndIndexMediaUseCase.invoke() }
    }

    @Test
    fun `given a failed scan when the last folder is removed then the welcome step asks for a folder`() = runTest {
        val viewModel = createFailedScan(MusicFolder("sd", "FLAC", "SD card"))
        coEvery { removeMusicFolderUseCase.invoke("sd") } returns Resource.Success(Unit)
        coEvery { hasMusicFoldersUseCase.invoke() } returns false

        viewModel.onEvent(OnboardingUiEvent.RemoveFolderTapped("sd"))
        advanceUntilIdle()

        assertEquals(OnboardingState.RequiresMusicFolder(), viewModel.uiState.value.data?.state)
        assertEquals(OnboardingScreenKind.Welcome, viewModel.uiState.value.data?.screenKind())
        verify(exactly = 1) { scanAndIndexMediaUseCase.invoke() }
    }

    @Test
    fun `given only a folder without access is left when another is removed then the failure lists it`() = runTest {
        val lost = MusicFolder("lost", "Old", "Internal", MusicFolderStatus.NEEDS_REAUTHORIZATION)
        val viewModel = createFailedScan(lost, MusicFolder("sd", "FLAC", "SD card", MusicFolderStatus.STORAGE_UNAVAILABLE))
        coEvery { removeMusicFolderUseCase.invoke("sd") } returns Resource.Success(Unit)
        coEvery { hasMusicFoldersUseCase.invoke() } returns false
        every { scanAndIndexMediaUseCase.invoke() } returns flowOf(Resource.Error(LibraryResourceError.SCAN_PERMISSION_DENIED))

        viewModel.onEvent(OnboardingUiEvent.RemoveFolderTapped("sd"))
        advanceUntilIdle()

        val state = viewModel.uiState.value.data?.state as OnboardingState.IndexingFailed
        assertEquals(LibraryResourceError.SCAN_PERMISSION_DENIED, state.failure.error)
        assertEquals(listOf(lost), viewModel.uiState.value.data?.selectedFolders)
    }

    @Test
    fun `given every folder lost its access when continue is tapped then the failure screen explains it`() = runTest {
        selectedFolders.value = listOf(MusicFolder("lost", "Old", "Internal", MusicFolderStatus.NEEDS_REAUTHORIZATION))
        coEvery { hasMusicFoldersUseCase.invoke() } returns false
        every { scanAndIndexMediaUseCase.invoke() } returns flowOf(Resource.Error(LibraryResourceError.SCAN_PERMISSION_DENIED))
        val viewModel = createViewModel()
        viewModel.onEvent(OnboardingUiEvent.Initialize(hasMediaPermission = false))
        advanceUntilIdle()

        viewModel.onEvent(OnboardingUiEvent.ContinueWithSelectedFolders)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.data?.state is OnboardingState.IndexingFailed)
    }

    @Test
    fun `given a removal fails then the folder stays listed with a save error and no scan starts`() = runTest {
        val viewModel = createFailedScan(MusicFolder("sd", "FLAC", "SD card"))
        coEvery { removeMusicFolderUseCase.invoke("sd") } returns
            Resource.Error(ResourceError.StorageError("Unable to stop scanning that folder."))

        viewModel.onEvent(OnboardingUiEvent.RemoveFolderTapped("sd"))
        advanceUntilIdle()

        val state = viewModel.uiState.value.data?.state as OnboardingState.IndexingFailed
        assertEquals(LibraryResourceError.FOLDER_SAVE_FAILED, state.failure.error)
        assertTrue(state.canRetry)
        assertEquals(1, viewModel.uiState.value.data?.selectedFolders?.size)
        verify(exactly = 1) { scanAndIndexMediaUseCase.invoke() }

        // The failed attempt must not block the next one.
        viewModel.onEvent(OnboardingUiEvent.RemoveFolderTapped("sd"))
        advanceUntilIdle()
        coVerify(exactly = 2) { removeMusicFolderUseCase.invoke("sd") }
    }

    @Test
    fun `given a removal in flight then duplicate taps and retries are ignored`() = runTest {
        val viewModel = createFailedScan(MusicFolder("sd", "FLAC", "SD card"))
        val removal = CompletableDeferred<Resource<Unit>>()
        coEvery { removeMusicFolderUseCase.invoke("sd") } coAnswers { removal.await() }
        coEvery { hasMusicFoldersUseCase.invoke() } returns false

        viewModel.onEvent(OnboardingUiEvent.RemoveFolderTapped("sd"))
        runCurrent()
        viewModel.onEvent(OnboardingUiEvent.RemoveFolderTapped("sd"))
        viewModel.onEvent(OnboardingUiEvent.RetryIndexing)
        runCurrent()
        removal.complete(Resource.Success(Unit))
        advanceUntilIdle()

        coVerify(exactly = 1) { removeMusicFolderUseCase.invoke("sd") }
        verify(exactly = 1) { scanAndIndexMediaUseCase.invoke() }
    }

    @Test
    fun `given the folder step when a removal event arrives then it is ignored`() = runTest {
        val viewModel = createViewModel()

        viewModel.onEvent(OnboardingUiEvent.RemoveFolderTapped("sd"))
        advanceUntilIdle()

        coVerify(exactly = 0) { removeMusicFolderUseCase.invoke(any()) }
    }

    /** Creates a ViewModel whose first scan failed because storage is unavailable. */
    private fun TestScope.createFailedScan(vararg folders: MusicFolder): OnboardingViewModel {
        selectedFolders.value = folders.toList()
        every { scanAndIndexMediaUseCase.invoke() } returns flowOf(Resource.Error(LibraryResourceError.STORAGE_UNAVAILABLE))
        return createViewModel().also {
            it.onEvent(OnboardingUiEvent.RetryIndexing)
            advanceUntilIdle()
        }
    }

    private fun failure(error: LibraryResourceError) = OnboardingFailure(error, TestUiErrorMapper.mapResourceError(error).message)

    private fun createViewModel(): OnboardingViewModel = OnboardingViewModel(
        scanAndIndexMediaUseCase = scanAndIndexMediaUseCase,
        isMediaLibraryIndexedUseCase = isMediaLibraryIndexedUseCase,
        hasMusicFoldersUseCase = hasMusicFoldersUseCase,
        addMusicFolderUseCase = addMusicFolderUseCase,
        removeMusicFolderUseCase = removeMusicFolderUseCase,
        reportBugUseCase = reportBugUseCase,
        observeMusicFoldersUseCase = observeMusicFoldersUseCase,
        navigationManager = navigationManager,
        stringResolver = TestStringResolver,
        uiErrorMapper = TestUiErrorMapper
    )

    private companion object {
        const val FOLDER_ID = "content://com.android.externalstorage.documents/tree/primary%3AMusic"
    }
}
