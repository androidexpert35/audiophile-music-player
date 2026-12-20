package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.search

import com.androidexpert35.audiophilemusicplayer.FakeNavigationManager
import com.androidexpert35.audiophilemusicplayer.FakePlayerOverlayManager
import com.androidexpert35.audiophilemusicplayer.MainDispatcherRule
import com.androidexpert35.audiophilemusicplayer.TestStringResolver
import com.androidexpert35.audiophilemusicplayer.TestUiErrorMapper
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.library.RecentSearch
import com.androidexpert35.audiophilemusicplayer.domain.model.library.RecentSearchKind
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.PlaybackState
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Album
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Artist
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ClearRecentSearchesUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.GetAlbumsUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.GetArtistImageUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.GetArtistsUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.GetTracksUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObservePlaybackStateUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObserveRecentSearchesUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.PlayTrackUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.RecordRecentSearchUseCase
import com.androidexpert35.audiophilemusicplayer.presentation.navigation.AppRoutes
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryContentType
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryFacetFilter
import com.tony.coreui.domain.resource.Resource
import com.tony.coreui.domain.resource.ResourceError
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val getTracks = mockk<GetTracksUseCase>()
    private val getArtistImage = mockk<GetArtistImageUseCase>()
    private val playTrack = mockk<PlayTrackUseCase>()
    private val recordRecent = mockk<RecordRecentSearchUseCase>()
    private val clearRecents = mockk<ClearRecentSearchesUseCase>()
    private val playback = MutableStateFlow(PlaybackState())
    private val history = MutableStateFlow(listOf(RecentSearch(RecentSearchKind.ARTIST, "Aria Lenz")))
    private val navigation = FakeNavigationManager()
    private val overlay = FakePlayerOverlayManager()

    private val album = album(1)
    private val artist = Artist(7, "Aria Lenz", 1, 2)
    private val tracks = listOf(track(1, 1, "Jazz", "Blue Hour"), track(2, 1, "Jazz", "Cobalt"))

    private fun viewModel(): SearchViewModel {
        coEvery { recordRecent(any()) } returns Resource.Success(Unit)
        coEvery { clearRecents() } returns Resource.Success(Unit)
        coEvery { playTrack(any(), any()) } returns Resource.Success(Unit)
        return SearchViewModel(
            getTracksUseCase = getTracks,
            getAlbumsUseCase = mockk<GetAlbumsUseCase>().also {
                coEvery { it() } returns Resource.Success(listOf(album))
            },
            getArtistsUseCase = mockk<GetArtistsUseCase>().also {
                coEvery { it() } returns Resource.Success(listOf(artist))
            },
            getArtistImageUseCase = getArtistImage,
            playTrackUseCase = playTrack,
            observePlaybackStateUseCase = mockk<ObservePlaybackStateUseCase>().also { every { it() } returns playback },
            observeRecentSearchesUseCase = mockk<ObserveRecentSearchesUseCase>().also { every { it() } returns history },
            recordRecentSearchUseCase = recordRecent,
            clearRecentSearchesUseCase = clearRecents,
            defaultDispatcher = mainDispatcherRule.dispatcher,
            navigationManager = navigation,
            stringResolver = TestStringResolver,
            uiErrorMapper = TestUiErrorMapper,
            playerOverlayManager = overlay,
        )
    }

    private fun TestScope.loaded(): SearchViewModel {
        coEvery { getTracks() } returns Resource.Success(tracks)
        return viewModel().also { advanceUntilIdle() }
    }

    private val SearchViewModel.model get() = requireNotNull(uiState.value.data)

    @Test
    fun `given loading library when query typed then no result state is shown before the filter`() =
        runTest(mainDispatcherRule.dispatcher) {
            val pending = CompletableDeferred<Resource<List<Track>>>()
            coEvery { getTracks() } coAnswers { pending.await() }
            val viewModel = viewModel()
            viewModel.onEvent(SearchUiEvent.QueryChanged("blue"))
            advanceUntilIdle()

            assertEquals("blue", viewModel.model.query)
            assertFalse(viewModel.model.isLibraryReady)
            assertFalse(viewModel.model.isSearchActive)

            pending.complete(Resource.Success(tracks))
            advanceUntilIdle()
            assertTrue(viewModel.model.isSearchActive)
            assertEquals(listOf(1L), viewModel.model.trackResults.map { it.id })
            assertEquals(listOf("artist_7"), viewModel.model.recentItems.map { it.key })
        }

    @Test
    fun `given active search when playback and photo arrive then no other field is lost`() =
        runTest(mainDispatcherRule.dispatcher) {
            val photo = CompletableDeferred<Resource<String>>()
            coEvery { getArtistImage("Aria Lenz") } coAnswers { photo.await() }
            val viewModel = loaded()
            viewModel.onEvent(SearchUiEvent.QueryChanged("aria"))
            advanceUntilIdle()
            val before = viewModel.model

            viewModel.onEvent(SearchUiEvent.LoadArtistImage(artist))
            playback.value = PlaybackState(currentTrack = tracks[1])
            runCurrent()
            // Newer text, still inside the debounce, must survive the photo.
            viewModel.onEvent(SearchUiEvent.QueryChanged("aria l"))
            photo.complete(Resource.Success("https://photo"))
            runCurrent()

            val after = viewModel.model
            assertEquals("aria l", after.query)
            assertEquals(2L, after.currentPlayingTrackId)
            assertEquals("https://photo", after.artistResults.single().imageUrl)
            assertEquals(
                "https://photo",
                (after.recentItems.single() as SearchRecentItem.ArtistItem).artist.imageUrl
            )
            assertEquals(before.trackResults, after.trackResults)
            assertEquals(before.albumResults, after.albumResults)
            assertEquals(before.genreTiles, after.genreTiles)
            assertEquals(listOf("Jazz"), after.genreTiles.map { it.name })
            assertEquals(before.artistCovers, after.artistCovers)
        }

    @Test
    fun `given results when one of each group is opened then each is recorded`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = loaded()
            viewModel.onEvent(SearchUiEvent.QueryChanged("blue"))
            advanceUntilIdle()

            viewModel.onEvent(SearchUiEvent.OpenArtistDescription(artist))
            assertEquals(AppRoutes.artistDescriptionRoute("Aria Lenz"), navigation.lastRoute)
            viewModel.onEvent(SearchUiEvent.OpenAlbumOverview(album))
            assertEquals(AppRoutes.albumOverviewRoute(1), navigation.lastRoute)
            viewModel.onEvent(SearchUiEvent.PlayTrack(tracks[0]))
            advanceUntilIdle()

            assertTrue(overlay.opened)
            coVerify(exactly = 1) {
                recordRecent(RecentSearch(RecentSearchKind.ARTIST, "Aria Lenz"))
                recordRecent(RecentSearch(RecentSearchKind.ALBUM, "1"))
                recordRecent(RecentSearch(RecentSearchKind.TRACK, "1"))
                playTrack(tracks[0], listOf(tracks[0]))
            }
        }

    @Test
    fun `given typed text only when nothing is opened then nothing is recorded`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = loaded()
            viewModel.onEvent(SearchUiEvent.QueryChanged("blue"))
            advanceUntilIdle()
            viewModel.onEvent(SearchUiEvent.ClearSearch)
            advanceUntilIdle()

            coVerify(exactly = 0) { recordRecent(any()) }
            assertEquals("", viewModel.model.query)
            assertFalse(viewModel.model.isSearchActive)
            assertTrue(viewModel.model.trackResults.isEmpty())
            assertEquals(1, viewModel.model.recentItems.size)
            assertEquals(1, viewModel.model.genreTiles.size)
        }

    @Test
    fun `given recents when cleared then the section empties at once`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = loaded()
            viewModel.onEvent(SearchUiEvent.ClearRecentSearches)

            assertTrue(viewModel.model.recentItems.isEmpty())
            advanceUntilIdle()
            coVerify(exactly = 1) { clearRecents() }
        }

    @Test
    fun `given broken history storage when a result is opened then navigation still works`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = loaded()
            coEvery { recordRecent(any()) } returns Resource.Error(ResourceError.DatabaseError("disk"))
            viewModel.onEvent(SearchUiEvent.OpenAlbumOverview(album))
            advanceUntilIdle()

            assertEquals(AppRoutes.albumOverviewRoute(1), navigation.lastRoute)
            assertEquals(null, viewModel.uiState.value.error)
        }

    @Test
    fun `given genre tile when tapped then its track list opens without being recorded`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = loaded()
            viewModel.onEvent(SearchUiEvent.OpenGenre("Jazz"))
            advanceUntilIdle()

            assertEquals(
                AppRoutes.libraryFacetTracksRoute(LibraryFacetFilter(LibraryContentType.GENRES, "Jazz")),
                navigation.lastRoute
            )
            coVerify(exactly = 0) { recordRecent(any()) }
        }

    private fun track(id: Long, albumId: Long, genre: String? = null, title: String = "Track $id") = Track(
        id = id, title = title, artistName = "Aria Lenz", albumTitle = "Album $albumId",
        albumId = albumId, durationMs = 60_000L, uri = "content://tracks/$id", trackNumber = 1,
        discNumber = 1, audioFormat = AudioFormat.UNKNOWN, fileSizeBytes = 1L, dateAdded = 0L,
        genre = genre,
    )

    private fun album(id: Long, art: String? = "art$id", artist: String = "Aria Lenz", year: Int = 2020) =
        Album(id, "Album $id", artist, art, trackCount = 1, year = year)
}
