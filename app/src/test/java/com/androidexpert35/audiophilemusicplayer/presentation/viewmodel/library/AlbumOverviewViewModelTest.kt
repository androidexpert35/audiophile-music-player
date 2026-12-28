package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library

import com.androidexpert35.audiophilemusicplayer.FakeNavigationManager
import com.androidexpert35.audiophilemusicplayer.MainDispatcherRule
import com.androidexpert35.audiophilemusicplayer.TestStringResolver
import com.androidexpert35.audiophilemusicplayer.TestUiErrorMapper
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.library.Playlist
import com.androidexpert35.audiophilemusicplayer.domain.model.library.PlaylistKind
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.PlaybackState
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Album
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Artist
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.domain.model.common.LibraryResourceError
import com.androidexpert35.audiophilemusicplayer.domain.usecase.CreatePlaylistUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.AddTrackToPlaylistUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.AddTrackToQueueUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.AddTracksToPlaylistUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.AddTracksToQueueUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.GetAlbumsUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.GetArtistsUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.GetTracksUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObserveLikedSongIdsUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObservePlaybackStateUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObservePlaylistsUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.PlayNextUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.PlayTrackUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.PlayTracksNextUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.SetTracksLikedUseCase
import com.tony.coreui.data.strings.CoreUiStringProvider
import com.tony.coreui.domain.resource.Resource
import com.tony.coreui.presentation.state.UIStatus
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AlbumOverviewViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val getAlbumsUseCase = mockk<GetAlbumsUseCase>()
    private val getArtistsUseCase = mockk<GetArtistsUseCase>()
    private val getTracksUseCase = mockk<GetTracksUseCase>()
    private val playTrackUseCase = mockk<PlayTrackUseCase>()
    private val observePlaybackStateUseCase = mockk<ObservePlaybackStateUseCase>()
    private val observeLikedSongIdsUseCase = mockk<ObserveLikedSongIdsUseCase>()
    private val setTracksLikedUseCase = mockk<SetTracksLikedUseCase>()
    private val observePlaylistsUseCase = mockk<ObservePlaylistsUseCase>()
    private val createPlaylistUseCase = mockk<CreatePlaylistUseCase>()
    private val addTrackToPlaylistUseCase = mockk<AddTrackToPlaylistUseCase>()
    private val addTracksToPlaylistUseCase = mockk<AddTracksToPlaylistUseCase>()
    private val playNextUseCase = mockk<PlayNextUseCase>()
    private val playTracksNextUseCase = mockk<PlayTracksNextUseCase>()
    private val addTrackToQueueUseCase = mockk<AddTrackToQueueUseCase>()
    private val addTracksToQueueUseCase = mockk<AddTracksToQueueUseCase>()

    private val album = Album(
        id = 10L,
        title = "Kind of Blue",
        artistName = "Miles Davis",
        artUri = null,
        trackCount = 2,
        year = 1959
    )
    private val tracks = listOf(
        sampleTrack(id = 1L, number = 1),
        sampleTrack(id = 2L, number = 2)
    )
    private val playlist = Playlist(
        id = "road-trip.m3u",
        name = "Road Trip",
        trackUris = emptyList(),
        kind = PlaylistKind.STANDARD
    )

    @Before
    fun setUpStringProvider() {
        mockkObject(CoreUiStringProvider)
        every { CoreUiStringProvider.get(any()) } returns "Unknown"
    }

    @After
    fun tearDownStringProvider() {
        unmockkObject(CoreUiStringProvider)
    }

    @Test
    fun `given loaded album when play album next selected then ordered tracks use batch command`() = runTest {
        stubLoadedAlbum()
        coEvery { playTracksNextUseCase.invoke(tracks) } returns Resource.Success(Unit)
        val viewModel = createViewModel()
        initialize(viewModel)

        viewModel.onEvent(AlbumOverviewUiEvent.PlayAlbumNext)
        advanceUntilIdle()

        coVerify(exactly = 1) { playTracksNextUseCase.invoke(tracks) }
    }

    @Test
    fun `given loaded album when add album to queue selected then ordered tracks use batch command`() = runTest {
        stubLoadedAlbum()
        coEvery { addTracksToQueueUseCase.invoke(tracks) } returns Resource.Success(Unit)
        val viewModel = createViewModel()
        initialize(viewModel)

        viewModel.onEvent(AlbumOverviewUiEvent.AddAlbumToQueue)
        advanceUntilIdle()

        coVerify(exactly = 1) { addTracksToQueueUseCase.invoke(tracks) }
    }

    @Test
    fun `given album playlist picker when destination selected then complete album is appended`() = runTest {
        stubLoadedAlbum()
        coEvery {
            addTracksToPlaylistUseCase.invoke(playlist.id, tracks)
        } returns Resource.Success(Unit)
        val viewModel = createViewModel()
        initialize(viewModel)

        viewModel.onEvent(AlbumOverviewUiEvent.ShowAlbumPlaylistPicker)
        assertEquals(tracks, viewModel.uiState.value.data?.playlistPickerTracks)

        viewModel.onEvent(AlbumOverviewUiEvent.AddTrackToPlaylist(playlist.id))
        advanceUntilIdle()

        coVerify(exactly = 1) {
            addTracksToPlaylistUseCase.invoke(playlist.id, tracks)
        }
        assertTrue(viewModel.uiState.value.data?.playlistPickerTracks?.isEmpty() == true)
    }

    @Test
    fun `given album is not fully liked when heart selected then every track is liked`() = runTest {
        stubLoadedAlbum(likedIds = setOf(tracks.first().id))
        coEvery {
            setTracksLikedUseCase.invoke(tracks.map(Track::id), true)
        } returns Resource.Success(Unit)
        val viewModel = createViewModel()
        initialize(viewModel)

        assertEquals(false, viewModel.uiState.value.data?.isLiked)
        viewModel.onEvent(AlbumOverviewUiEvent.ToggleLike)
        advanceUntilIdle()

        coVerify(exactly = 1) {
            setTracksLikedUseCase.invoke(tracks.map(Track::id), true)
        }
        assertTrue(viewModel.uiState.value.data?.isLiked == true)
    }

    @Test
    fun `given every album track is liked when album loads then album heart is selected`() = runTest {
        stubLoadedAlbum(likedIds = tracks.mapTo(mutableSetOf(), Track::id))
        val viewModel = createViewModel()

        initialize(viewModel)

        assertTrue(viewModel.uiState.value.data?.isLiked == true)
    }

    @Test
    fun `related albums include document-only releases and exclude other artists and unavailable albums`() = runTest {
        stubLoadedAlbum()
        val documentAlbum = album.copy(id = -42L, title = "Bitches Brew", year = 1970)
        val emptyAlbum = album.copy(id = 12L, title = "No tracks")
        val unrelatedAlbum = album.copy(id = 13L, artistName = "Other artist")
        val documentTrack = tracks.first().copy(
            id = -8L,
            albumId = documentAlbum.id,
            albumTitle = documentAlbum.title,
        )
        val unrelatedTrack = tracks.first().copy(id = 3L, albumId = unrelatedAlbum.id)
        coEvery { getAlbumsUseCase.invoke() } returns Resource.Success(
            listOf(album, documentAlbum, emptyAlbum, unrelatedAlbum)
        )
        coEvery { getTracksUseCase.invoke() } returns Resource.Success(tracks + documentTrack + unrelatedTrack)
        val viewModel = createViewModel()

        initialize(viewModel)

        val related = viewModel.uiState.value.data?.relatedAlbums.orEmpty()
        assertEquals(listOf(documentAlbum.id), related.map { it.coverTrack.albumId })
        assertEquals(documentAlbum.year, related.single().coverTrack.year)
    }

    private fun stubLoadedAlbum(likedIds: Set<Long> = emptySet()) {
        every { observePlaybackStateUseCase.invoke() } returns flowOf(PlaybackState.IDLE)
        every { observeLikedSongIdsUseCase.invoke() } returns flowOf(likedIds)
        every { observePlaylistsUseCase.invoke() } returns flowOf(listOf(playlist))
        coEvery { getAlbumsUseCase.invoke() } returns Resource.Success(listOf(album))
        coEvery { getArtistsUseCase.invoke() } returns Resource.Success(
            listOf(Artist(1L, album.artistName, albumCount = 1, trackCount = tracks.size))
        )
        coEvery { getTracksUseCase.invoke() } returns Resource.Success(tracks)
    }

    private suspend fun TestScope.initialize(viewModel: AlbumOverviewViewModel) {
        viewModel.onEvent(AlbumOverviewUiEvent.Initialize(album.id))
        advanceUntilIdle()
        assertEquals(tracks, viewModel.uiState.value.data?.tracks)
    }


    @Test
    fun `create destination and add pending source`() = runTest {
        stubLoadedAlbum()
        val viewModel = createViewModel()
        initialize(viewModel)
        viewModel.onEvent(AlbumOverviewUiEvent.ShowAlbumPlaylistPicker)
        coEvery { createPlaylistUseCase.invoke(playlist.name) } returns Resource.Success(playlist)
        coEvery { addTracksToPlaylistUseCase.invoke(playlist.id, tracks) } returns Resource.Success(Unit)
        viewModel.onEvent(AlbumOverviewUiEvent.ShowCreatePlaylistDialog)
        viewModel.onEvent(AlbumOverviewUiEvent.CreatePlaylist(playlist.name))
        viewModel.onEvent(AlbumOverviewUiEvent.CreatePlaylist(playlist.name))
        viewModel.onEvent(AlbumOverviewUiEvent.DismissPlaylistPicker)
        advanceUntilIdle()
        coVerify(exactly = 1) { createPlaylistUseCase.invoke(playlist.name) }
        coVerify(exactly = 1) { addTracksToPlaylistUseCase.invoke(playlist.id, tracks) }
        assertTrue(viewModel.uiState.value.data?.playlistPickerTracks?.isEmpty() == true)
    }

    @Test
    fun `failed add retains source and retries existing destination`() = runTest {
        stubLoadedAlbum()
        val viewModel = createViewModel()
        initialize(viewModel)
        viewModel.onEvent(AlbumOverviewUiEvent.ShowAlbumPlaylistPicker)
        coEvery { createPlaylistUseCase.invoke(playlist.name) } returns Resource.Success(playlist)
        coEvery { addTracksToPlaylistUseCase.invoke(playlist.id, tracks) } returnsMany listOf(Resource.Error(LibraryResourceError.STORAGE_UNAVAILABLE), Resource.Success(Unit))
        viewModel.onEvent(AlbumOverviewUiEvent.ShowCreatePlaylistDialog)
        viewModel.onEvent(AlbumOverviewUiEvent.CreatePlaylist(playlist.name))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.data?.playlistPickerTracks?.isNotEmpty() == true)
        viewModel.onEvent(AlbumOverviewUiEvent.AddTrackToPlaylist(playlist.id))
        advanceUntilIdle()
        coVerify(exactly = 1) { createPlaylistUseCase.invoke(playlist.name) }
        assertTrue(viewModel.uiState.value.data?.playlistPickerTracks?.isEmpty() == true)
    }

    @Test
    fun `given album load fails when retried then the album is published without the error`() = runTest {
        stubLoadedAlbum()
        coEvery { getTracksUseCase.invoke() } returnsMany listOf(
            Resource.Error(LibraryResourceError.STORAGE_UNAVAILABLE),
            Resource.Success(tracks)
        )
        val viewModel = createViewModel()
        viewModel.onEvent(AlbumOverviewUiEvent.Initialize(album.id))
        advanceUntilIdle()
        val failed = viewModel.uiState.value
        assertEquals(UIStatus.ERROR, failed.status)

        requireNotNull(failed.error?.retryAction).invoke()
        advanceUntilIdle()

        assertEquals(UIStatus.SUCCESS, viewModel.uiState.value.status)
        assertEquals(null, viewModel.uiState.value.error)
        assertEquals(tracks, viewModel.uiState.value.data?.tracks)
    }

    @Test
    fun `cancel create returns to pending source`() = runTest {
        stubLoadedAlbum()
        val viewModel = createViewModel()
        initialize(viewModel)
        viewModel.onEvent(AlbumOverviewUiEvent.ShowAlbumPlaylistPicker)
        viewModel.onEvent(AlbumOverviewUiEvent.ShowCreatePlaylistDialog)
        viewModel.onEvent(AlbumOverviewUiEvent.DismissCreatePlaylistDialog)
        assertTrue(viewModel.uiState.value.data?.playlistPickerTracks?.isNotEmpty() == true)
        assertTrue(viewModel.uiState.value.data?.isCreatePlaylistDialogVisible == false)
    }

    @Test
    fun `failed creation retains pending source`() = runTest {
        stubLoadedAlbum()
        val viewModel = createViewModel()
        initialize(viewModel)
        viewModel.onEvent(AlbumOverviewUiEvent.ShowAlbumPlaylistPicker)
        coEvery { createPlaylistUseCase.invoke(playlist.name) } returns Resource.Error(LibraryResourceError.STORAGE_UNAVAILABLE)
        viewModel.onEvent(AlbumOverviewUiEvent.ShowCreatePlaylistDialog)
        viewModel.onEvent(AlbumOverviewUiEvent.CreatePlaylist(playlist.name))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.data?.playlistPickerTracks?.isNotEmpty() == true)
        coVerify(exactly = 0) { addTracksToPlaylistUseCase.invoke(playlist.id, tracks) }
    }

    private fun createViewModel(): AlbumOverviewViewModel = AlbumOverviewViewModel(
        createPlaylistUseCase = createPlaylistUseCase,
        getAlbumsUseCase = getAlbumsUseCase,
        getArtistsUseCase = getArtistsUseCase,
        getTracksUseCase = getTracksUseCase,
        playTrackUseCase = playTrackUseCase,
        observePlaybackStateUseCase = observePlaybackStateUseCase,
        observeLikedSongIdsUseCase = observeLikedSongIdsUseCase,
        setTracksLikedUseCase = setTracksLikedUseCase,
        observePlaylistsUseCase = observePlaylistsUseCase,
        addTrackToPlaylistUseCase = addTrackToPlaylistUseCase,
        addTracksToPlaylistUseCase = addTracksToPlaylistUseCase,
        playNextUseCase = playNextUseCase,
        playTracksNextUseCase = playTracksNextUseCase,
        addTrackToQueueUseCase = addTrackToQueueUseCase,
        addTracksToQueueUseCase = addTracksToQueueUseCase,
        navigationManager = FakeNavigationManager(),
        stringResolver = TestStringResolver,
        uiErrorMapper = TestUiErrorMapper
    )

    private fun sampleTrack(id: Long, number: Int): Track = Track(
        id = id,
        title = "Track $number",
        artistName = album.artistName,
        albumTitle = album.title,
        albumId = album.id,
        durationMs = 180_000L,
        uri = "content://tracks/$id",
        trackNumber = number,
        discNumber = 1,
        audioFormat = AudioFormat.UNKNOWN,
        fileSizeBytes = 1L,
        dateAdded = 0L
    )
}
