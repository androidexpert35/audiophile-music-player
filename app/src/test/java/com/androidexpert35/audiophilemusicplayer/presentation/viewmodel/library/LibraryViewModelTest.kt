package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library

import com.androidexpert35.audiophilemusicplayer.FakeNavigationManager
import com.androidexpert35.audiophilemusicplayer.FakePlayerOverlayManager
import com.androidexpert35.audiophilemusicplayer.MainDispatcherRule
import com.androidexpert35.audiophilemusicplayer.TestStringResolver
import com.androidexpert35.audiophilemusicplayer.TestUiErrorMapper
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.common.LibraryResourceError
import com.androidexpert35.audiophilemusicplayer.domain.model.indexing.MediaIndexingProgress
import com.androidexpert35.audiophilemusicplayer.domain.model.library.Playlist
import com.androidexpert35.audiophilemusicplayer.domain.model.library.PlaylistKind
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Album
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Artist
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.PlaybackState
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.domain.usecase.AddTrackToPlaylistUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.AddTrackToQueueUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.CreatePlaylistUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.GetAlbumsUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.GetArtistImageUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.GetArtistsUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.GetLibraryDisplayPreferencesUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.GetTracksUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObserveLibraryDisplayPreferencesUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObserveLibrarySectionOrderUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObserveLikedSongIdsUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObserveMediaStoreChangesUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObservePlaybackStateUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObservePlaylistsUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObserveRecentlyPlayedUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.PlayNextUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.PlayTrackUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ScanAndIndexMediaUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.SetLibraryDisplayPreferencesUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ToggleLikeSongUseCase
import com.androidexpert35.audiophilemusicplayer.presentation.navigation.AppRoutes
import com.tony.coreui.domain.resource.Resource
import com.tony.coreui.presentation.state.UIStatus
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val getTracksUseCase = mockk<GetTracksUseCase>()
    private val getAlbumsUseCase = mockk<GetAlbumsUseCase>()
    private val getArtistsUseCase = mockk<GetArtistsUseCase>()
    private val getLibraryDisplayPreferencesUseCase = mockk<GetLibraryDisplayPreferencesUseCase>()
    private val observeLibraryDisplayPreferencesUseCase = mockk<ObserveLibraryDisplayPreferencesUseCase>()
    private val observeLibrarySectionOrderUseCase = mockk<ObserveLibrarySectionOrderUseCase>()
    private val getArtistImageUseCase = mockk<GetArtistImageUseCase>()
    private val playTrackUseCase = mockk<PlayTrackUseCase>()
    private val toggleLikeSongUseCase = mockk<ToggleLikeSongUseCase>()
    private val observeLikedSongIdsUseCase = mockk<ObserveLikedSongIdsUseCase>()
    private val observeRecentlyPlayedUseCase = mockk<ObserveRecentlyPlayedUseCase>()
    private val scanAndIndexMediaUseCase = mockk<ScanAndIndexMediaUseCase>()
    private val observeMediaStoreChangesUseCase = mockk<ObserveMediaStoreChangesUseCase>()
    private val observePlaybackStateUseCase = mockk<ObservePlaybackStateUseCase>()
    private val observePlaylistsUseCase = mockk<ObservePlaylistsUseCase>()
    private val createPlaylistUseCase = mockk<CreatePlaylistUseCase>()
    private val addTrackToPlaylistUseCase = mockk<AddTrackToPlaylistUseCase>()
    private val playNextUseCase = mockk<PlayNextUseCase>()
    private val addTrackToQueueUseCase = mockk<AddTrackToQueueUseCase>()
    private val setLibraryDisplayPreferencesUseCase = mockk<SetLibraryDisplayPreferencesUseCase>()
    private val navigationManager = FakeNavigationManager()
    private val playerOverlayManager = FakePlayerOverlayManager()

    private val tracks = listOf(
        Track(
            id = 1L,
            title = "So What",
            artistName = "Miles Davis",
            albumTitle = "Kind of Blue",
            albumId = 10L,
            durationMs = 545_000L,
            uri = "content://tracks/1",
            trackNumber = 1,
            discNumber = 1,
            audioFormat = AudioFormat.UNKNOWN,
            fileSizeBytes = 12_000_000L,
            dateAdded = 0L
        ),
        Track(
            id = 2L,
            title = "Freddie Freeloader",
            artistName = "Miles Davis",
            albumTitle = "Kind of Blue",
            albumId = 10L,
            durationMs = 589_000L,
            uri = "content://tracks/2",
            trackNumber = 2,
            discNumber = 1,
            audioFormat = AudioFormat.UNKNOWN,
            fileSizeBytes = 12_500_000L,
            dateAdded = 0L
        ),
        Track(
            id = 3L,
            title = "Blue in Green",
            artistName = "Miles Davis",
            albumTitle = "Kind of Blue",
            albumId = 10L,
            durationMs = 337_000L,
            uri = "content://tracks/3",
            trackNumber = 3,
            discNumber = 1,
            audioFormat = AudioFormat.UNKNOWN,
            fileSizeBytes = 11_800_000L,
            dateAdded = 0L
        )
    )

    private val albums = listOf(
        Album(
            id = 10L,
            title = "Kind of Blue",
            artistName = "Miles Davis",
            artUri = null,
            trackCount = 3,
            year = 1959
        )
    )

    private val artists = listOf(
        Artist(
            id = 20L,
            name = "Miles Davis",
            albumCount = 1,
            trackCount = 3
        )
    )

    @Test
    fun `given indexed catalogue when ViewModel initializes then ui model contains tracks albums and artists`() = runTest {
        stubInitialLibrary()

        val viewModel = createViewModel()
        advanceUntilIdle()

        val model = viewModel.uiState.value.data
        assertEquals(tracks, model?.tracks)
        assertEquals(albums, model?.albums)
        assertEquals(artists, model?.artists)
        assertEquals(LibraryContentType.OVERVIEW, model?.selectedContentType)
    }

    @Test
    fun `given partial reloads overlap when all complete then every result reaches the ui model`() = runTest {
        stubInitialLibrary()
        val viewModel = createViewModel()
        advanceUntilIdle()
        val newTracks = tracks.take(1)
        val newAlbums = albums.map { it.copy(title = "Kind of Blue (Remastered)") }
        val newArtists = artists.map { it.copy(trackCount = 1) }
        coEvery { getTracksUseCase.invoke() } coAnswers { delay(300); Resource.Success(newTracks) }
        coEvery { getAlbumsUseCase.invoke() } coAnswers { delay(200); Resource.Success(newAlbums) }
        coEvery { getArtistsUseCase.invoke() } coAnswers { delay(100); Resource.Success(newArtists) }

        viewModel.onEvent(LibraryUiEvent.LoadTracks)
        viewModel.onEvent(LibraryUiEvent.LoadAlbums)
        viewModel.onEvent(LibraryUiEvent.LoadArtists)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(newTracks, state.data?.tracks)
        assertEquals(newAlbums, state.data?.albums)
        assertEquals(newArtists, state.data?.artists)
        assertEquals(UIStatus.SUCCESS, state.status)
    }

    @Test
    fun `given tracks fail when retried then the error clears and the new tracks are published`() = runTest {
        stubInitialLibrary()
        val viewModel = createViewModel()
        advanceUntilIdle()
        val newTracks = tracks.take(1)
        coEvery { getTracksUseCase.invoke() } returnsMany listOf(
            Resource.Error(LibraryResourceError.STORAGE_UNAVAILABLE),
            Resource.Success(newTracks)
        )

        viewModel.onEvent(LibraryUiEvent.LoadTracks)
        advanceUntilIdle()
        val failed = viewModel.uiState.value
        assertEquals(UIStatus.ERROR, failed.status)
        assertEquals(tracks, failed.data?.tracks)

        requireNotNull(failed.error?.retryAction).invoke()
        advanceUntilIdle()

        assertEquals(UIStatus.SUCCESS, viewModel.uiState.value.status)
        assertEquals(null, viewModel.uiState.value.error)
        assertEquals(newTracks, viewModel.uiState.value.data?.tracks)
    }

    @Test
    fun `given rapid track reloads when the first is cancelled then only the last result is shown`() = runTest {
        stubInitialLibrary()
        val viewModel = createViewModel()
        advanceUntilIdle()
        val newTracks = tracks.take(1)
        val statuses = mutableListOf<UIStatus>()
        backgroundScope.launch { viewModel.uiState.collect { statuses += it.status } }
        var calls = 0
        var firstCancelled = false
        coEvery { getTracksUseCase.invoke() } coAnswers {
            if (++calls == 1) {
                try {
                    delay(500)
                } catch (cancelled: CancellationException) {
                    firstCancelled = true
                    throw cancelled
                }
                Resource.Error(LibraryResourceError.SCAN_FAILED)
            } else {
                delay(100)
                Resource.Success(newTracks)
            }
        }

        viewModel.onEvent(LibraryUiEvent.LoadTracks)
        runCurrent()
        viewModel.onEvent(LibraryUiEvent.LoadTracks)
        advanceUntilIdle()

        assertEquals(2, calls)
        assertTrue(firstCancelled)
        assertEquals(newTracks, viewModel.uiState.value.data?.tracks)
        assertEquals(UIStatus.SUCCESS, viewModel.uiState.value.status)
        assertTrue(UIStatus.ERROR !in statuses)
    }

    @Test
    fun `given visible artist has no image when enrichment succeeds then row receives cached URL`() = runTest {
        stubInitialLibrary()
        val imageUrl = "https://cdn.example/miles-davis.jpg"
        coEvery { getArtistImageUseCase.invoke(artists.first().name) } returns
            Resource.Success(imageUrl)

        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onEvent(LibraryUiEvent.LoadArtistImage(artists.first()))
        advanceUntilIdle()

        assertEquals(imageUrl, viewModel.uiState.value.data?.artists?.first()?.imageUrl)
        coVerify(exactly = 1) { getArtistImageUseCase.invoke(artists.first().name) }
    }

    @Test
    fun `given a track already playing when the catalogue arrives then its row stays highlighted`() = runTest {
        stubInitialLibrary()
        stubSlowLibrarySources()
        // The engine reports the active track on subscription, before the IO-bound
        // catalogue query answers — the highlight must survive that ordering.
        every { observePlaybackStateUseCase.invoke() } returns flowOf(
            PlaybackState(currentTrack = tracks[1])
        )

        val viewModel = createViewModel()
        advanceUntilIdle()

        val model = viewModel.uiState.value.data
        assertEquals(tracks, model?.tracks)
        assertEquals(tracks[1].id, model?.currentPlayingTrackId)
    }

    @Test
    fun `given playback stops when state clears then no library row remains highlighted`() = runTest {
        stubInitialLibrary()
        every { observePlaybackStateUseCase.invoke() } returns flowOf(
            PlaybackState(currentTrack = tracks[0]),
            PlaybackState.IDLE
        )

        val viewModel = createViewModel()
        advanceUntilIdle()

        assertEquals(null, viewModel.uiState.value.data?.currentPlayingTrackId)
    }

    @Test
    fun `given indexed catalogue when ViewModel initializes then it does not re-index automatically`() = runTest {
        stubInitialLibrary()

        createViewModel()
        advanceUntilIdle()

        verify(exactly = 0) { scanAndIndexMediaUseCase.invoke() }
    }

    @Test
    fun `given open search event when handled then search screen route is requested`() = runTest {
        stubInitialLibrary()

        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onEvent(LibraryUiEvent.OpenSearch)
        advanceUntilIdle()

        assertEquals(AppRoutes.Search.route, navigationManager.lastRoute)
    }

    @Test
    fun `given playable track when track tap handled then playback starts and player overlay opens`() = runTest {
        stubInitialLibrary()
        coEvery { playTrackUseCase.invoke(tracks.first(), tracks) } returns Resource.Success(Unit)

        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onEvent(LibraryUiEvent.PlayTrack(tracks.first()))
        advanceUntilIdle()

        coVerify(exactly = 1) { playTrackUseCase.invoke(tracks.first(), tracks) }
        assertTrue(playerOverlayManager.opened)
    }

    @Test
    fun `given track action when play next handled then selected track is inserted next`() = runTest {
        stubInitialLibrary()
        coEvery { playNextUseCase.invoke(tracks[1]) } returns Resource.Success(Unit)

        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onEvent(LibraryUiEvent.PlayNext(tracks[1]))
        advanceUntilIdle()

        coVerify(exactly = 1) { playNextUseCase.invoke(tracks[1]) }
    }

    @Test
    fun `given track action when add to queue handled then selected track is appended`() = runTest {
        stubInitialLibrary()
        coEvery { addTrackToQueueUseCase.invoke(tracks[2]) } returns Resource.Success(Unit)

        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onEvent(LibraryUiEvent.AddToQueue(tracks[2]))
        advanceUntilIdle()

        coVerify(exactly = 1) { addTrackToQueueUseCase.invoke(tracks[2]) }
    }

    @Test
    fun `given album has no indexed tracks when play album handled then playback error effect is emitted`() = runTest {
        coEvery { getTracksUseCase.invoke() } returns Resource.Success(emptyList())
        coEvery { getAlbumsUseCase.invoke() } returns Resource.Success(albums)
        coEvery { getArtistsUseCase.invoke() } returns Resource.Success(artists)
        coEvery { getLibraryDisplayPreferencesUseCase.invoke() } returns Resource.Success(
            com.androidexpert35.audiophilemusicplayer.domain.model.library.LibraryDisplayPreferences()
        )
        coEvery { setLibraryDisplayPreferencesUseCase.invoke(any()) } returns Resource.Success(Unit)
        every { observeLibraryDisplayPreferencesUseCase.invoke() } returns flowOf(
            com.androidexpert35.audiophilemusicplayer.domain.model.library.LibraryDisplayPreferences()
        )
        every { observeLibrarySectionOrderUseCase.invoke() } returns flowOf(
            LibraryContentType.entries.map { it.name }
        )
        every { observeLikedSongIdsUseCase.invoke() } returns flowOf(emptySet())
        every { observeRecentlyPlayedUseCase.invoke(any()) } returns flowOf(emptyList())
        every { observeMediaStoreChangesUseCase.invoke() } returns kotlinx.coroutines.flow.emptyFlow()
        every { observePlaybackStateUseCase.invoke() } returns flowOf(PlaybackState.IDLE)
        every { observePlaylistsUseCase.invoke() } returns flowOf(emptyList())

        val viewModel = createViewModel()
        advanceUntilIdle()

        val effectDeferred = async(start = CoroutineStart.UNDISPATCHED) {
            viewModel.uiEffect.first()
        }

        viewModel.onEvent(LibraryUiEvent.PlayAlbum(albums.first()))

        assertTrue(effectDeferred.await() is LibraryUiEffect.PlaybackError)
        coVerify(exactly = 0) { playTrackUseCase.invoke(any(), any()) }
    }

    @Test
    fun `given open settings event when handled then settings route is requested`() = runTest {
        stubInitialLibrary()

        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onEvent(LibraryUiEvent.OpenSettings)
        advanceUntilIdle()

        assertEquals(AppRoutes.SettingsHub.route, navigationManager.lastRoute)
    }

    @Test
    fun `given a metadata collection when selected then its filtered-track route is requested`() = runTest {
        stubInitialLibrary()
        val filter = LibraryFacetFilter(LibraryContentType.GENRES, "Jazz")
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onEvent(LibraryUiEvent.OpenFacetTracks(filter))
        advanceUntilIdle()

        assertEquals(AppRoutes.libraryFacetTracksRoute(filter), navigationManager.lastRoute)
    }

    @Test
    fun `given different sort choices when switching sections then each section retains its own choice`() = runTest {
        stubInitialLibrary()

        val viewModel = createViewModel()
        advanceUntilIdle()

        // Panoramica opens first; these choices belong to the Songs section.
        viewModel.onEvent(LibraryUiEvent.SelectContentType(LibraryContentType.TRACKS))
        viewModel.onEvent(LibraryUiEvent.SetSortOrder(LibrarySortOrder.ALPHABETICAL))
        viewModel.onEvent(LibraryUiEvent.SelectContentType(LibraryContentType.ALBUMS))
        viewModel.onEvent(LibraryUiEvent.SetSortOrder(LibrarySortOrder.RECENTLY_PLAYED))
        viewModel.onEvent(LibraryUiEvent.SelectContentType(LibraryContentType.TRACKS))

        assertEquals(LibrarySortOrder.ALPHABETICAL, viewModel.uiState.value.data?.sortOrder)

        viewModel.onEvent(LibraryUiEvent.SelectContentType(LibraryContentType.ALBUMS))

        assertEquals(LibrarySortOrder.RECENTLY_PLAYED, viewModel.uiState.value.data?.sortOrder)
    }

    @Test
    fun `given different view modes when switching sections then each section retains its own mode`() = runTest {
        stubInitialLibrary()

        val viewModel = createViewModel()
        advanceUntilIdle()

        // Panoramica opens first; these choices belong to the Songs section.
        viewModel.onEvent(LibraryUiEvent.SelectContentType(LibraryContentType.TRACKS))
        viewModel.onEvent(LibraryUiEvent.ToggleViewMode)
        viewModel.onEvent(LibraryUiEvent.SelectContentType(LibraryContentType.ARTISTS))
        assertEquals(false, viewModel.uiState.value.data?.isGridView)

        viewModel.onEvent(LibraryUiEvent.ToggleViewMode)
        viewModel.onEvent(LibraryUiEvent.SelectContentType(LibraryContentType.TRACKS))
        assertEquals(true, viewModel.uiState.value.data?.isGridView)

        viewModel.onEvent(LibraryUiEvent.SelectContentType(LibraryContentType.ARTISTS))
        assertEquals(true, viewModel.uiState.value.data?.isGridView)
    }

    @Test
    fun `given a display choice when changed then it is persisted`() = runTest {
        stubInitialLibrary()

        val viewModel = createViewModel()
        advanceUntilIdle()

        // Panoramica opens first; these choices belong to the Songs section.
        viewModel.onEvent(LibraryUiEvent.SelectContentType(LibraryContentType.TRACKS))
        viewModel.onEvent(LibraryUiEvent.ToggleViewMode)
        advanceUntilIdle()

        coVerify(exactly = 1) {
            setLibraryDisplayPreferencesUseCase.invoke(
                match { preferences ->
                    preferences.preferenceFor(LibraryContentType.TRACKS.name).isGridView
                }
            )
        }
    }

    @Test
    fun `given a hidden section when another section display choice changes then its visibility is retained`() = runTest {
        val preferences = com.androidexpert35.audiophilemusicplayer.domain.model.library.LibraryDisplayPreferences(
            sections = mapOf(
                LibraryContentType.GENRES.name to
                    com.androidexpert35.audiophilemusicplayer.domain.model.library.LibrarySectionDisplayPreference(
                        isVisible = false
                    )
            )
        )
        stubInitialLibrary()
        coEvery { getLibraryDisplayPreferencesUseCase.invoke() } returns Resource.Success(preferences)
        every { observeLibraryDisplayPreferencesUseCase.invoke() } returns flowOf(preferences)

        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onEvent(LibraryUiEvent.ToggleViewMode)
        advanceUntilIdle()

        coVerify {
            setLibraryDisplayPreferencesUseCase.invoke(
                match { saved -> !saved.preferenceFor(LibraryContentType.GENRES.name).isVisible }
            )
        }
    }

    @Test
    fun `given a saved section order emitted before the catalogue loads then the chip order is retained`() = runTest {
        val savedOrder = listOf(
            LibraryContentType.ALBUMS,
            LibraryContentType.GENRES,
            LibraryContentType.TRACKS,
            LibraryContentType.PLAYLISTS,
            LibraryContentType.ARTISTS,
            LibraryContentType.YEARS,
            LibraryContentType.COMPOSERS,
        )
        stubInitialLibrary()
        stubSlowLibrarySources()
        every { observeLibrarySectionOrderUseCase.invoke() } returns flowOf(savedOrder.map { it.name })

        val viewModel = createViewModel()
        advanceUntilIdle()

        // Panoramica is pinned first; the saved order applies to the other sections.
        assertEquals(
            listOf(LibraryContentType.OVERVIEW) + savedOrder,
            viewModel.uiState.value.data?.visibleOrderedSections
        )
        assertEquals(tracks, viewModel.uiState.value.data?.tracks)
    }

    @Test
    fun `given a hidden section emitted before the catalogue loads then it stays off the chip row`() = runTest {
        val preferences = com.androidexpert35.audiophilemusicplayer.domain.model.library.LibraryDisplayPreferences(
            sections = mapOf(
                LibraryContentType.TRACKS.name to
                    com.androidexpert35.audiophilemusicplayer.domain.model.library.LibrarySectionDisplayPreference(
                        isVisible = false
                    )
            )
        )
        stubInitialLibrary()
        stubSlowLibrarySources()
        every { observeLibraryDisplayPreferencesUseCase.invoke() } returns flowOf(preferences)
        coEvery { getLibraryDisplayPreferencesUseCase.invoke() } coAnswers {
            delay(10)
            Resource.Success(preferences)
        }

        val viewModel = createViewModel()
        advanceUntilIdle()

        val model = viewModel.uiState.value.data
        assertEquals(false, model?.visibleOrderedSections?.contains(LibraryContentType.TRACKS))
        // The pinned Panoramica default can never be hidden, so the selection stays on it.
        assertEquals(LibraryContentType.OVERVIEW, model?.selectedContentType)
    }

    @Test
    fun `given favorites playlist when selected then playlist detail opens without starting playback`() = runTest {
        val favorites = Playlist(
            id = "favorites.m3u",
            name = "Liked Songs",
            trackUris = listOf(tracks.first().uri),
            kind = PlaylistKind.FAVORITES
        )
        stubInitialLibrary()
        every { observePlaylistsUseCase.invoke() } returns flowOf(listOf(favorites))

        val viewModel = createViewModel()
        advanceUntilIdle()
        val playlist = viewModel.uiState.value.data?.playlists?.single()

        viewModel.onEvent(LibraryUiEvent.OpenPlaylistOverview(requireNotNull(playlist)))
        advanceUntilIdle()

        assertEquals(AppRoutes.playlistOverviewRoute(favorites.id), navigationManager.lastRoute)
        assertEquals(PlaylistKind.FAVORITES, playlist.kind)
        coVerify(exactly = 0) { playTrackUseCase.invoke(any(), any()) }
    }

    /**
     * Makes every catalogue and Room-backed source answer only after a delay.
     *
     * On a device those are IO-bound while the two library-section preference flows read
     * SharedPreferences synchronously on subscription — so the section order reaches the
     * ViewModel before any other source has produced a UI model. Stubs that answer
     * instantly hide that ordering, and with it the bug where the first (and, absent a
     * further settings change, only) section-order emission is discarded.
     */
    private val qualityTracks = listOf(
        tracks[0].copy(
            id = 11L,
            title = "Aurora",
            audioFormat = AudioFormat(2_822_400, 1, 2, AudioCodec.DSD_64, isLossless = true),
        ),
        tracks[1].copy(
            id = 12L,
            title = "Blue Hour",
            audioFormat = AudioFormat(96_000, 24, 2, AudioCodec.FLAC, isLossless = true),
        ),
        tracks[2].copy(
            id = 13L,
            title = "Shoreline",
            audioFormat = AudioFormat(44_100, 16, 2, AudioCodec.FLAC, isLossless = true),
        ),
        tracks[0].copy(
            id = 14L,
            title = "Paper Moons",
            audioFormat = AudioFormat(44_100, 0, 2, AudioCodec.MP3, isLossless = false),
        ),
    )

    @Test
    fun `given each quality filter when selected then songs and queue keep only that class`() = runTest {
        stubInitialLibrary()
        coEvery { getTracksUseCase.invoke() } returns Resource.Success(qualityTracks)

        val viewModel = createViewModel()
        advanceUntilIdle()
        assertEquals(LibraryQualityFilter.ALL, viewModel.uiState.value.data?.qualityFilter)
        assertEquals(4, viewModel.uiState.value.data?.visibleTracks?.size)

        val expected = mapOf(
            LibraryQualityFilter.DSD to listOf(11L),
            LibraryQualityFilter.HI_RES to listOf(12L),
            LibraryQualityFilter.LOSSLESS to listOf(13L),
            LibraryQualityFilter.LOSSY to listOf(14L),
        )
        expected.forEach { (filter, ids) ->
            viewModel.onEvent(LibraryUiEvent.SetQualityFilter(filter))
            assertEquals(filter, viewModel.uiState.value.data?.qualityFilter)
            assertEquals(ids, viewModel.uiState.value.data?.visibleTracks?.map { it.id })
        }

        viewModel.onEvent(LibraryUiEvent.SetQualityFilter(LibraryQualityFilter.ALL))
        assertEquals(4, viewModel.uiState.value.data?.visibleTracks?.size)
    }

    @Test
    fun `given a quality filter when play all is tapped then only the filtered songs are queued`() = runTest {
        stubInitialLibrary()
        coEvery { getTracksUseCase.invoke() } returns Resource.Success(qualityTracks)

        val viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.onEvent(LibraryUiEvent.SetQualityFilter(LibraryQualityFilter.HI_RES))
        viewModel.onEvent(LibraryUiEvent.PlayAllTracks)
        advanceUntilIdle()

        coVerify(exactly = 1) { playTrackUseCase.invoke(qualityTracks[1], listOf(qualityTracks[1])) }
        assertTrue(playerOverlayManager.opened)
    }

    @Test
    fun `given songs when shuffle is tapped then the whole visible list is queued in some order`() = runTest {
        stubInitialLibrary()
        coEvery { getTracksUseCase.invoke() } returns Resource.Success(qualityTracks)

        val viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.onEvent(LibraryUiEvent.ShuffleTracks)
        advanceUntilIdle()

        coVerify(exactly = 1) {
            playTrackUseCase.invoke(
                any(),
                match { queue -> queue.size == qualityTracks.size && queue.toSet() == qualityTracks.toSet() },
            )
        }
    }

    @Test
    fun `given a filter with no match when play all is tapped then nothing plays`() = runTest {
        stubInitialLibrary()

        val viewModel = createViewModel()
        advanceUntilIdle()
        // The default catalogue has unknown formats only, so it holds no DSD.
        viewModel.onEvent(LibraryUiEvent.SetQualityFilter(LibraryQualityFilter.DSD))
        viewModel.onEvent(LibraryUiEvent.PlayAllTracks)
        advanceUntilIdle()

        coVerify(exactly = 0) { playTrackUseCase.invoke(any(), any()) }
        assertEquals(false, playerOverlayManager.opened)
    }

    @Test
    fun `given the songs sorted by title then letter groups are exposed and other sorts drop them`() = runTest {
        stubInitialLibrary()
        coEvery { getTracksUseCase.invoke() } returns Resource.Success(qualityTracks)

        val viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.onEvent(LibraryUiEvent.SelectContentType(LibraryContentType.TRACKS))
        viewModel.onEvent(LibraryUiEvent.SetSortOrder(LibrarySortOrder.ALPHABETICAL))

        assertEquals(
            listOf("A", "B", "P", "S"),
            viewModel.uiState.value.data?.trackLetterGroups?.map { it.letter },
        )

        viewModel.onEvent(LibraryUiEvent.SetSortOrder(LibrarySortOrder.RECENTLY_ADDED))
        assertEquals(null, viewModel.uiState.value.data?.trackLetterGroups)
    }

    @Test
    fun `given play history when resume is tapped then the last track plays inside its album`() = runTest {
        stubInitialLibrary()
        every { observeRecentlyPlayedUseCase.invoke(any()) } returns flowOf(listOf(99L, tracks[1].id))

        val viewModel = createViewModel()
        advanceUntilIdle()
        // 99 is no longer in the library, so the hero falls back to the next history entry.
        assertEquals(tracks[1], viewModel.uiState.value.data?.resumeTrack)

        viewModel.onEvent(LibraryUiEvent.ResumeListening)
        advanceUntilIdle()

        coVerify(exactly = 1) { playTrackUseCase.invoke(tracks[1], tracks) }
    }

    @Test
    fun `given a recent album with a synthetic id when tapped then its album route is requested`() = runTest {
        stubInitialLibrary()
        val documentTrack = tracks.first().copy(albumId = -10L)
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onEvent(LibraryUiEvent.OpenTrackAlbum(documentTrack))
        advanceUntilIdle()

        assertEquals(AppRoutes.albumOverviewRoute(documentTrack.albumId), navigationManager.lastRoute)
    }

    @Test
    fun `given a quality filter when see all new songs is tapped then songs open unfiltered and newest first`() = runTest {
        stubInitialLibrary()

        val viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.onEvent(LibraryUiEvent.SetQualityFilter(LibraryQualityFilter.DSD))
        viewModel.onEvent(LibraryUiEvent.ShowRecentlyAddedSongs)

        val model = viewModel.uiState.value.data
        assertEquals(LibraryContentType.TRACKS, model?.selectedContentType)
        assertEquals(LibraryQualityFilter.ALL, model?.qualityFilter)
        assertEquals(LibrarySortOrder.RECENTLY_ADDED, model?.sortOrder)
    }

    private fun stubSlowLibrarySources() {
        coEvery { getTracksUseCase.invoke() } coAnswers { delay(10); Resource.Success(tracks) }
        coEvery { getAlbumsUseCase.invoke() } coAnswers { delay(10); Resource.Success(albums) }
        coEvery { getArtistsUseCase.invoke() } coAnswers { delay(10); Resource.Success(artists) }
        coEvery { getLibraryDisplayPreferencesUseCase.invoke() } coAnswers {
            delay(10)
            Resource.Success(
                com.androidexpert35.audiophilemusicplayer.domain.model.library.LibraryDisplayPreferences()
            )
        }
        every { observeLikedSongIdsUseCase.invoke() } returns flow { delay(10); emit(emptySet()) }
        every { observeRecentlyPlayedUseCase.invoke(any()) } returns flow { delay(10); emit(emptyList()) }
        every { observePlaylistsUseCase.invoke() } returns flow { delay(10); emit(emptyList()) }
    }

    private fun stubInitialLibrary() {
        coEvery { getTracksUseCase.invoke() } returns Resource.Success(tracks)
        coEvery { getAlbumsUseCase.invoke() } returns Resource.Success(albums)
        coEvery { getArtistsUseCase.invoke() } returns Resource.Success(artists)
        coEvery { getLibraryDisplayPreferencesUseCase.invoke() } returns Resource.Success(
            com.androidexpert35.audiophilemusicplayer.domain.model.library.LibraryDisplayPreferences()
        )
        coEvery { setLibraryDisplayPreferencesUseCase.invoke(any()) } returns Resource.Success(Unit)
        every { observeLibraryDisplayPreferencesUseCase.invoke() } returns flowOf(
            com.androidexpert35.audiophilemusicplayer.domain.model.library.LibraryDisplayPreferences()
        )
        every { observeLibrarySectionOrderUseCase.invoke() } returns flowOf(
            LibraryContentType.entries.map { it.name }
        )
        coEvery { playTrackUseCase.invoke(any(), any()) } returns Resource.Success(Unit)
        coEvery { toggleLikeSongUseCase.invoke(any()) } returns Resource.Success(Unit)
        every { observeLikedSongIdsUseCase.invoke() } returns flowOf(emptySet())
        every { observeRecentlyPlayedUseCase.invoke(any()) } returns flowOf(emptyList())
        every { observeMediaStoreChangesUseCase.invoke() } returns kotlinx.coroutines.flow.emptyFlow()
        every { observePlaybackStateUseCase.invoke() } returns flowOf(PlaybackState.IDLE)
        every { observePlaylistsUseCase.invoke() } returns flowOf(emptyList())
    }

    @Test
    fun `given a manual refresh fails then the error is shown once and loading always ends`() = runTest {
        stubInitialLibrary()
        every { scanAndIndexMediaUseCase.invoke() } returns flowOf(
            Resource.Error(LibraryResourceError.SCAN_READ_FAILED)
        )
        val viewModel = createViewModel()
        advanceUntilIdle()
        val effect = async(start = CoroutineStart.UNDISPATCHED) {
            viewModel.uiEffect.first { it is LibraryUiEffect.ScanError }
        }

        viewModel.onEvent(LibraryUiEvent.RefreshLibrary)
        advanceUntilIdle()

        assertTrue(effect.await() is LibraryUiEffect.ScanError)
        val model = viewModel.uiState.value.data
        assertEquals(false, model?.isRefreshing)
        assertTrue(model?.catalogueStaleMessage != null)
        // The last committed catalogue stays visible.
        assertEquals(tracks, model?.tracks)
    }

    @Test
    fun `given a manual refresh throws then loading still ends`() = runTest {
        stubInitialLibrary()
        every { scanAndIndexMediaUseCase.invoke() } returns flow { throw IllegalStateException("boom") }
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onEvent(LibraryUiEvent.RefreshLibrary)
        advanceUntilIdle()

        assertEquals(false, viewModel.uiState.value.data?.isRefreshing)
    }

    @Test
    fun `given storage stays unavailable in background then the scan is retried after 1, 2 and 4 s without a dialog`() =
        runTest {
            stubInitialLibrary()
            every { observeMediaStoreChangesUseCase.invoke() } returns flowOf(Unit, Unit)
            every { scanAndIndexMediaUseCase.invoke() } returns flowOf(
                Resource.Error(LibraryResourceError.STORAGE_UNAVAILABLE)
            )

            val viewModel = createViewModel()
            advanceUntilIdle()

            verify(exactly = 4) { scanAndIndexMediaUseCase.invoke() }
            assertEquals(false, viewModel.uiState.value.showErrorDialog)
            assertTrue(viewModel.uiState.value.data?.catalogueStaleMessage != null)
        }

    @Test
    fun `given a revoked grant in background then the scan is not retried automatically`() = runTest {
        stubInitialLibrary()
        every { observeMediaStoreChangesUseCase.invoke() } returns flowOf(Unit, Unit)
        every { scanAndIndexMediaUseCase.invoke() } returns flowOf(
            Resource.Error(LibraryResourceError.SCAN_PERMISSION_DENIED)
        )

        val viewModel = createViewModel()
        advanceUntilIdle()

        verify(exactly = 1) { scanAndIndexMediaUseCase.invoke() }
        assertTrue(viewModel.uiState.value.data?.catalogueStaleMessage != null)
    }

    @Test
    fun `given storage returns during the retries then the stale banner clears`() = runTest {
        stubInitialLibrary()
        every { observeMediaStoreChangesUseCase.invoke() } returns flowOf(Unit, Unit)
        every { scanAndIndexMediaUseCase.invoke() } returnsMany listOf(
            flowOf(Resource.Error(LibraryResourceError.STORAGE_UNAVAILABLE)),
            flowOf(Resource.Success(MediaIndexingProgress(1f, "a.flac", 1, 1))),
        )

        val viewModel = createViewModel()
        advanceUntilIdle()

        verify(exactly = 2) { scanAndIndexMediaUseCase.invoke() }
        assertEquals(null, viewModel.uiState.value.data?.catalogueStaleMessage)
    }


    @Test
    fun `create destination and add pending source`() = runTest {
        stubInitialLibrary()
        val playlist = Playlist("new.m3u", "New", emptyList(), PlaylistKind.STANDARD)
        val viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.onEvent(LibraryUiEvent.ShowPlaylistPicker(tracks.first()))
        coEvery { createPlaylistUseCase.invoke(playlist.name) } returns Resource.Success(playlist)
        coEvery { addTrackToPlaylistUseCase.invoke(playlist.id, tracks.first()) } returns Resource.Success(Unit)
        viewModel.onEvent(LibraryUiEvent.ShowCreatePlaylistDialog)
        viewModel.onEvent(LibraryUiEvent.CreatePlaylist(playlist.name))
        viewModel.onEvent(LibraryUiEvent.CreatePlaylist(playlist.name))
        viewModel.onEvent(LibraryUiEvent.DismissPlaylistPicker)
        advanceUntilIdle()
        coVerify(exactly = 1) { createPlaylistUseCase.invoke(playlist.name) }
        coVerify(exactly = 1) { addTrackToPlaylistUseCase.invoke(playlist.id, tracks.first()) }
        assertTrue(viewModel.uiState.value.data?.playlistPickerTrack == null)
    }

    @Test
    fun `failed add retains source and retries existing destination`() = runTest {
        stubInitialLibrary()
        val playlist = Playlist("new.m3u", "New", emptyList(), PlaylistKind.STANDARD)
        val viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.onEvent(LibraryUiEvent.ShowPlaylistPicker(tracks.first()))
        coEvery { createPlaylistUseCase.invoke(playlist.name) } returns Resource.Success(playlist)
        coEvery { addTrackToPlaylistUseCase.invoke(playlist.id, tracks.first()) } returnsMany listOf(Resource.Error(LibraryResourceError.STORAGE_UNAVAILABLE), Resource.Success(Unit))
        viewModel.onEvent(LibraryUiEvent.ShowCreatePlaylistDialog)
        viewModel.onEvent(LibraryUiEvent.CreatePlaylist(playlist.name))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.data?.playlistPickerTrack == tracks.first())
        viewModel.onEvent(LibraryUiEvent.AddTrackToPlaylist(playlist.id))
        advanceUntilIdle()
        coVerify(exactly = 1) { createPlaylistUseCase.invoke(playlist.name) }
        assertTrue(viewModel.uiState.value.data?.playlistPickerTrack == null)
    }

    @Test
    fun `cancel create returns to pending source`() = runTest {
        stubInitialLibrary()
        val playlist = Playlist("new.m3u", "New", emptyList(), PlaylistKind.STANDARD)
        val viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.onEvent(LibraryUiEvent.ShowPlaylistPicker(tracks.first()))
        viewModel.onEvent(LibraryUiEvent.ShowCreatePlaylistDialog)
        viewModel.onEvent(LibraryUiEvent.DismissCreatePlaylistDialog)
        assertTrue(viewModel.uiState.value.data?.playlistPickerTrack == tracks.first())
        assertTrue(viewModel.uiState.value.data?.isCreatePlaylistDialogVisible == false)
    }

    @Test
    fun `failed creation retains pending source`() = runTest {
        stubInitialLibrary()
        val playlist = Playlist("new.m3u", "New", emptyList(), PlaylistKind.STANDARD)
        val viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.onEvent(LibraryUiEvent.ShowPlaylistPicker(tracks.first()))
        coEvery { createPlaylistUseCase.invoke(playlist.name) } returns Resource.Error(LibraryResourceError.STORAGE_UNAVAILABLE)
        viewModel.onEvent(LibraryUiEvent.ShowCreatePlaylistDialog)
        viewModel.onEvent(LibraryUiEvent.CreatePlaylist(playlist.name))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.data?.playlistPickerTrack == tracks.first())
        coVerify(exactly = 0) { addTrackToPlaylistUseCase.invoke(playlist.id, tracks.first()) }
    }

    @Test
    fun `create from library creates an empty playlist`() = runTest {
        stubInitialLibrary()
        val playlist = Playlist("new.m3u", "New", emptyList(), PlaylistKind.STANDARD)
        val viewModel = createViewModel()
        advanceUntilIdle()
        coEvery { createPlaylistUseCase.invoke(playlist.name) } returns Resource.Success(playlist)
        viewModel.onEvent(LibraryUiEvent.ShowCreatePlaylistDialog)
        viewModel.onEvent(LibraryUiEvent.CreatePlaylist(playlist.name))
        advanceUntilIdle()
        coVerify(exactly = 0) { addTrackToPlaylistUseCase.invoke(any(), any()) }
        assertTrue(viewModel.uiState.value.data?.isCreatePlaylistDialogVisible == false)
    }

    private fun createViewModel(): LibraryViewModel = LibraryViewModel(
        getTracksUseCase = getTracksUseCase,
        getAlbumsUseCase = getAlbumsUseCase,
        getArtistsUseCase = getArtistsUseCase,
        getLibraryDisplayPreferencesUseCase = getLibraryDisplayPreferencesUseCase,
        observeLibraryDisplayPreferencesUseCase = observeLibraryDisplayPreferencesUseCase,
        observeLibrarySectionOrderUseCase = observeLibrarySectionOrderUseCase,
        getArtistImageUseCase = getArtistImageUseCase,
        playTrackUseCase = playTrackUseCase,
        toggleLikeSongUseCase = toggleLikeSongUseCase,
        observeLikedSongIdsUseCase = observeLikedSongIdsUseCase,
        observeRecentlyPlayedUseCase = observeRecentlyPlayedUseCase,
        scanAndIndexMediaUseCase = scanAndIndexMediaUseCase,
        observeMediaStoreChangesUseCase = observeMediaStoreChangesUseCase,
        observePlaybackStateUseCase = observePlaybackStateUseCase,
        observePlaylistsUseCase = observePlaylistsUseCase,
        createPlaylistUseCase = createPlaylistUseCase,
        addTrackToPlaylistUseCase = addTrackToPlaylistUseCase,
        playNextUseCase = playNextUseCase,
        addTrackToQueueUseCase = addTrackToQueueUseCase,
        setLibraryDisplayPreferencesUseCase = setLibraryDisplayPreferencesUseCase,
        navigationManager = navigationManager,
        stringResolver = TestStringResolver,
        uiErrorMapper = TestUiErrorMapper,
        playerOverlayManager = playerOverlayManager
    )
}
