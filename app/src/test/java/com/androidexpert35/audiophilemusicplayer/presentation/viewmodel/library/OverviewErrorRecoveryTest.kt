package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library

import com.androidexpert35.audiophilemusicplayer.FakeNavigationManager
import com.androidexpert35.audiophilemusicplayer.MainDispatcherRule
import com.androidexpert35.audiophilemusicplayer.TestStringResolver
import com.androidexpert35.audiophilemusicplayer.TestUiErrorMapper
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.PlaybackState
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.domain.model.common.LibraryResourceError
import com.androidexpert35.audiophilemusicplayer.domain.model.library.Playlist
import com.androidexpert35.audiophilemusicplayer.domain.model.library.PlaylistKind
import com.androidexpert35.audiophilemusicplayer.domain.repository.SessionDiagnosticsRepository
import com.androidexpert35.audiophilemusicplayer.domain.usecase.GetAlbumsUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.GetArtistImageUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.GetTracksUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObserveMostPlayedTracksUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObservePlaybackStateUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObservePlaylistsUseCase
import com.androidexpert35.audiophilemusicplayer.presentation.error.AudiophileUiErrorMapper
import com.androidexpert35.audiophilemusicplayer.presentation.navigation.AppRoutes
import com.tony.coreui.data.strings.CoreUiStringProvider
import com.tony.coreui.domain.resource.Resource
import com.tony.coreui.presentation.error.UiErrorMapper
import com.tony.coreui.presentation.state.UIStatus
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Error, retry and navigation behaviour of the artist and playlist overview screens. */
@OptIn(ExperimentalCoroutinesApi::class)
class OverviewErrorRecoveryTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val getTracksUseCase = mockk<GetTracksUseCase>()
    private val getAlbumsUseCase = mockk<GetAlbumsUseCase>()
    private val getArtistImageUseCase = mockk<GetArtistImageUseCase>()
    private val observeMostPlayedTracksUseCase = mockk<ObserveMostPlayedTracksUseCase>()
    private val observePlaybackStateUseCase = mockk<ObservePlaybackStateUseCase>()
    private val observePlaylistsUseCase = mockk<ObservePlaylistsUseCase>()
    private val navigationManager = FakeNavigationManager()

    private val track = Track(
        id = 1L,
        title = "So What",
        artistName = ARTIST,
        albumTitle = "Kind of Blue",
        albumId = 10L,
        durationMs = 180_000L,
        uri = "content://tracks/1",
        trackNumber = 1,
        discNumber = 1,
        audioFormat = AudioFormat.UNKNOWN,
        fileSizeBytes = 1L,
        dateAdded = 0L
    )

    private val playlist = Playlist(
        id = "road-trip.m3u",
        name = "Road Trip",
        trackUris = listOf(track.uri),
        kind = PlaylistKind.STANDARD
    )

    @Before
    fun stubSources() {
        mockkObject(CoreUiStringProvider)
        every { CoreUiStringProvider.get(any()) } returns "Unknown"
        every { observePlaybackStateUseCase.invoke() } returns flowOf(PlaybackState.IDLE)
        every { observePlaylistsUseCase.invoke() } returns flowOf(listOf(playlist))
        every { observeMostPlayedTracksUseCase.invoke(any(), any()) } returns flowOf(listOf(track))
        coEvery { getAlbumsUseCase.invoke() } returns Resource.Success(emptyList())
        coEvery { getArtistImageUseCase.invoke(ARTIST) } returns Resource.Success(IMAGE_URL)
        coEvery { getTracksUseCase.invoke() } returnsMany listOf(
            Resource.Error(LibraryResourceError.STORAGE_UNAVAILABLE),
            Resource.Success(listOf(track))
        )
    }

    @After
    fun tearDownStringProvider() {
        unmockkObject(CoreUiStringProvider)
    }

    @Test
    fun `given artist load fails when retried then content and enrichment are published`() = runTest {
        val viewModel = artistViewModel()

        viewModel.onEvent(ArtistDescriptionUiEvent.Initialize(ARTIST))
        advanceUntilIdle()

        val failed = viewModel.uiState.value
        assertEquals(UIStatus.ERROR, failed.status)
        assertEquals(LibraryResourceError.STORAGE_UNAVAILABLE, failed.error?.type)
        // The completion callback reports a failure, so the hero must not be enriched yet.
        coVerify(exactly = 0) { getArtistImageUseCase.invoke(any()) }

        requireNotNull(failed.error?.retryAction).invoke()
        advanceUntilIdle()

        val recovered = viewModel.uiState.value
        assertEquals(UIStatus.SUCCESS, recovered.status)
        assertNull(recovered.error)
        assertEquals(listOf(track), recovered.data?.allTracks)
        assertEquals(listOf(track), recovered.data?.popularTracks)
        assertEquals(IMAGE_URL, recovered.data?.artistImageUrl)
    }

    @Test
    fun `given the error mapper itself fails when loading fails then a retryable error is still shown`() = runTest {
        val diagnostics = mockk<SessionDiagnosticsRepository>()
        every { diagnostics.record(any()) } throws IllegalStateException("log unavailable")
        val viewModel = artistViewModel(AudiophileUiErrorMapper(TestStringResolver, diagnostics))

        viewModel.onEvent(ArtistDescriptionUiEvent.Initialize(ARTIST))
        advanceUntilIdle()

        val failed = viewModel.uiState.value
        assertEquals(UIStatus.ERROR, failed.status)
        assertNotNull(failed.error)
        verify { diagnostics.record(LibraryResourceError.STORAGE_UNAVAILABLE) }

        requireNotNull(failed.error?.retryAction).invoke()
        advanceUntilIdle()

        assertEquals(UIStatus.SUCCESS, viewModel.uiState.value.status)
        assertEquals(listOf(track), viewModel.uiState.value.data?.allTracks)
    }

    @Test
    fun `when an album is opened from the artist then its route is requested`() = runTest {
        artistViewModel().onEvent(ArtistDescriptionUiEvent.OpenAlbum(10L))
        advanceUntilIdle()

        assertEquals(AppRoutes.albumOverviewRoute(10L), navigationManager.lastRoute)
    }

    @Test
    fun `given playlist load fails when retried then the playlist is published`() = runTest {
        val viewModel = playlistViewModel()

        viewModel.onEvent(PlaylistOverviewUiEvent.Initialize(playlist.id))
        advanceUntilIdle()

        val failed = viewModel.uiState.value
        assertEquals(UIStatus.ERROR, failed.status)

        requireNotNull(failed.error?.retryAction).invoke()
        advanceUntilIdle()

        assertEquals(UIStatus.SUCCESS, viewModel.uiState.value.status)
        assertNull(viewModel.uiState.value.error)
        assertEquals(listOf(track), viewModel.uiState.value.data?.tracks)
        coVerify(exactly = 2) { getTracksUseCase.invoke() }
    }

    private fun artistViewModel(errorMapper: UiErrorMapper = TestUiErrorMapper) =
        ArtistDescriptionViewModel(
            getTracksUseCase = getTracksUseCase,
            getAlbumsUseCase = getAlbumsUseCase,
            getArtistImageUseCase = getArtistImageUseCase,
            observeMostPlayedTracksUseCase = observeMostPlayedTracksUseCase,
            playTrackUseCase = mockk(),
            observePlaybackStateUseCase = observePlaybackStateUseCase,
            navigationManager = navigationManager,
            stringResolver = TestStringResolver,
            uiErrorMapper = errorMapper
        )

    private fun playlistViewModel() = PlaylistOverviewViewModel(
        getTracksUseCase = getTracksUseCase,
        observePlaylistsUseCase = observePlaylistsUseCase,
        observePlaybackStateUseCase = observePlaybackStateUseCase,
        playTrackUseCase = mockk(),
        replacePlaylistTracksUseCase = mockk(),
        playNextUseCase = mockk(),
        addTrackToQueueUseCase = mockk(),
        deletePlaylistUseCase = mockk(),
        navigationManager = navigationManager,
        stringResolver = TestStringResolver,
        uiErrorMapper = TestUiErrorMapper
    )

    private companion object {
        const val ARTIST = "Miles Davis"
        const val IMAGE_URL = "https://cdn.example/miles-davis.jpg"
    }
}
