package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.search

import androidx.lifecycle.viewModelScope
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.di.DefaultDispatcher
import com.androidexpert35.audiophilemusicplayer.domain.model.common.toUserMessage
import com.androidexpert35.audiophilemusicplayer.domain.model.library.RecentSearch
import com.androidexpert35.audiophilemusicplayer.domain.model.library.RecentSearchKind
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Artist
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.domain.model.track.isUnknownArtistName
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
import com.androidexpert35.audiophilemusicplayer.presentation.navigation.overlay.PlayerOverlayManager
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.common.PlaybackStrings
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryContentType
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryFacetFilter
import com.tony.coreui.data.strings.StringResolver
import com.tony.coreui.domain.resource.Resource
import com.tony.coreui.domain.resource.fold
import com.tony.coreui.domain.resource.getOrNull
import com.tony.coreui.presentation.error.UiErrorMapper
import com.tony.coreui.presentation.navigation.NavigationManager
import com.tony.coreui.presentation.viewmodel.BaseViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject

/**
 * ViewModel for the local-library search screen.
 *
 * Loads the full track, album, and artist catalogues into memory once on
 * initialisation and then filters them instantly (with a 120 ms debounce) as
 * the user types. This keeps search results responsive without issuing a
 * database round-trip for every keystroke.
 *
 * @property getTracksUseCase Retrieves all indexed audio tracks.
 * @property getAlbumsUseCase Retrieves all indexed albums.
 * @property getArtistsUseCase Retrieves all indexed artists.
 * @property getArtistImageUseCase Resolves and caches images for visible artist results.
 * @property playTrackUseCase Starts playback of a selected track within a queue.
 * @property observePlaybackStateUseCase Live playback snapshots used to highlight the active row.
 * @property observeRecentSearchesUseCase Streams the items opened from Search, latest first.
 * @property recordRecentSearchUseCase Remembers an item opened from Search.
 * @property clearRecentSearchesUseCase Empties the recent searches.
 * @property defaultDispatcher Dispatcher that indexes the catalogue off the main thread.
 * @constructor Creates the ViewModel with required domain use cases and navigation manager.
 */
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val getTracksUseCase: GetTracksUseCase,
    private val getAlbumsUseCase: GetAlbumsUseCase,
    private val getArtistsUseCase: GetArtistsUseCase,
    private val getArtistImageUseCase: GetArtistImageUseCase,
    private val playTrackUseCase: PlayTrackUseCase,
    private val observePlaybackStateUseCase: ObservePlaybackStateUseCase,
    private val observeRecentSearchesUseCase: ObserveRecentSearchesUseCase,
    private val recordRecentSearchUseCase: RecordRecentSearchUseCase,
    private val clearRecentSearchesUseCase: ClearRecentSearchesUseCase,
    @param:DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
    navigationManager: NavigationManager,
    stringResolver: StringResolver,
    uiErrorMapper: UiErrorMapper,
    private val playerOverlayManager: PlayerOverlayManager
) : BaseViewModel<SearchUiModel, SearchUiEvent, SearchUiEffect>(
    navigationManager = navigationManager,
    stringResolver = stringResolver,
    uiErrorMapper = uiErrorMapper
) {

    // Full catalogue cached after the initial DB load; never exposed to the UI directly.
    private var catalogue = SearchCatalogue.EMPTY

    // Stored history, kept apart from the model because it can arrive before the catalogue.
    private var recentSearches: List<RecentSearch> = emptyList()

    private val pendingArtistImageRequests = mutableSetOf<String>()

    // Backing state for the query; debounced before filtering to avoid excessive work.
    private val queryFlow = MutableStateFlow("")

    init {
        // Render the idle state immediately so the screen is never blank on entry.
        updateUiData(SearchUiModel())
        loadLibraryData()
        observeQuery()
        observePlaybackState()
        observeRecentSearches()
    }

    override fun handleEvent(event: SearchUiEvent) {
        when (event) {
            is SearchUiEvent.QueryChanged -> {
                // Immediately update the displayed query so the OutlinedTextField shows
                // typed characters without waiting for the debounce pipeline to complete.
                // The queryFlow drives the debounced filter-only work.
                patchModel { copy(query = event.query) }
                queryFlow.value = event.query
            }
            is SearchUiEvent.ClearSearch -> clearSearch()
            is SearchUiEvent.LoadArtistImage -> loadArtistImage(event.artist)
            is SearchUiEvent.PlayTrack -> {
                playTrack(event.track)
                recordRecent(RecentSearchKind.TRACK, event.track.id.toString())
            }
            is SearchUiEvent.OpenAlbumOverview -> {
                navigateToRoute(AppRoutes.albumOverviewRoute(event.album.id))
                recordRecent(RecentSearchKind.ALBUM, event.album.id.toString())
            }
            is SearchUiEvent.OpenArtistDescription -> {
                navigateToRoute(AppRoutes.artistDescriptionRoute(event.artist.name))
                recordRecent(RecentSearchKind.ARTIST, event.artist.name)
            }
            is SearchUiEvent.OpenGenre -> navigateToRoute(
                AppRoutes.libraryFacetTracksRoute(
                    LibraryFacetFilter(section = LibraryContentType.GENRES, name = event.name)
                )
            )
            is SearchUiEvent.ClearRecentSearches -> clearRecentSearches()
        }
    }

    /**
     * Resolves artwork for one visible artist and shows it in every row of that artist.
     *
     * @param artist Artist currently shown without a photo.
     */
    private fun loadArtistImage(artist: Artist) {
        if (!artist.imageUrl.isNullOrBlank() || artist.name.isUnknownArtistName()) return

        val requestKey = artist.name.trim().lowercase(Locale.ROOT)
        if (requestKey.isBlank() || !pendingArtistImageRequests.add(requestKey)) return

        viewModelScope.launch(exceptionHandler) {
            try {
                val result = getArtistImageUseCase(artist.name)
                if (result is Resource.Success) {
                    catalogue = catalogue.withArtistImage(artist.id, result.data)
                    patchModel { withArtistImage(artist.id, result.data) }
                }
            } finally {
                pendingArtistImageRequests.remove(requestKey)
            }
        }
    }

    /**
     * Loads tracks, albums, and artists concurrently from the Room index.
     *
     * The three queries run in parallel so the cold-start time is bounded by the
     * slowest query rather than their sum. Once all data is in memory, any query
     * that was already typed is applied immediately.
     */
    private fun loadLibraryData() {
        viewModelScope.launch(exceptionHandler) {
            catalogue = coroutineScope {
                val tracksDeferred = async { getTracksUseCase() }
                val albumsDeferred = async { getAlbumsUseCase() }
                val artistsDeferred = async { getArtistsUseCase() }
                val tracks = tracksDeferred.await().getOrNull().orEmpty()
                val albums = albumsDeferred.await().getOrNull().orEmpty()
                val artists = artistsDeferred.await().getOrNull().orEmpty()

                withContext(defaultDispatcher) { SearchCatalogue.from(tracks, albums, artists) }
            }

            // Apply any query that was typed while the library was still loading.
            setSuccessState(
                applyFilter(
                    currentModel().copy(
                        isLibraryReady = true,
                        genreTiles = catalogue.genreTiles,
                        artistCovers = catalogue.artistCovers,
                        recentItems = catalogue.resolveRecents(recentSearches, MAX_RECENT_ITEMS),
                    ),
                    queryFlow.value
                )
            )
        }
    }

    /**
     * Watches the query [MutableStateFlow] and re-filters the in-memory catalogue
     * each time the debounced value changes.
     *
     * The 120 ms debounce absorbs rapid keystrokes without cancelling the underlying
     * coroutine, which means filter results arrive within one animation frame of the
     * user pausing their typing. The [exceptionHandler] is included so any unexpected
     * exception inside [applyFilter] is handled gracefully instead of silently
     * terminating the query-observation coroutine.
     */
    @OptIn(FlowPreview::class)
    private fun observeQuery() {
        viewModelScope.launch(exceptionHandler) {
            queryFlow
                .debounce(120L)
                .collect { query ->
                    // Skip filtering until the library is in memory.
                    if (currentModel().isLibraryReady) {
                        patchModel { applyFilter(this, query) }
                    }
                }
        }
    }

    /** Tracks only the playing ID: position updates must never reach this screen. */
    private fun observePlaybackState() {
        observePlaybackStateUseCase()
            .map { playbackState -> playbackState.currentTrack?.id }
            .distinctUntilChanged()
            .onEach { playingTrackId -> patchModel { copy(currentPlayingTrackId = playingTrackId) } }
            .launchIn(viewModelScope)
    }

    /** Keeps the visible recents in step with the stored history. */
    private fun observeRecentSearches() {
        observeRecentSearchesUseCase()
            .onEach { history ->
                recentSearches = history
                patchModel {
                    copy(recentItems = catalogue.resolveRecents(history, MAX_RECENT_ITEMS))
                }
            }
            .launchIn(viewModelScope)
    }

    /** Stores an opened item; a storage failure only costs the shortcut, so it stays silent. */
    private fun recordRecent(kind: RecentSearchKind, itemKey: String) {
        viewModelScope.launch { recordRecentSearchUseCase(RecentSearch(kind, itemKey)) }
    }

    /** Empties the section at once, then the stored history behind it. */
    private fun clearRecentSearches() {
        recentSearches = emptyList()
        patchModel { copy(recentItems = emptyList()) }
        viewModelScope.launch { clearRecentSearchesUseCase() }
    }

    /**
     * Resets the search field and clears all result sections.
     */
    private fun clearSearch() {
        queryFlow.value = ""
        patchModel { applyFilter(copy(query = ""), "") }
    }

    /**
     * Applies [query] to the in-memory catalogue and returns an updated [SearchUiModel].
     *
     * A blank [query] clears all result lists and deactivates search mode.
     * Matching is case-insensitive and substring-based across all relevant fields.
     * The text in the field belongs to the keystrokes: a debounced pass never rewrites it.
     *
     * @param model Current UI model to base the copy on.
     * @param query Free-text search string from the user.
     * @return Updated [SearchUiModel] with filtered results.
     */
    private fun applyFilter(model: SearchUiModel, query: String): SearchUiModel {
        if (query.isBlank()) {
            return model.copy(
                query = if (model.query.isBlank()) "" else model.query,
                artistResults = emptyList(),
                albumResults = emptyList(),
                trackResults = emptyList(),
                isSearchActive = false
            )
        }

        val lowerQuery = query.lowercase(Locale.getDefault())

        return model.copy(
            artistResults = catalogue.artists.filter { artist ->
                artist.name.lowercase(Locale.getDefault()).contains(lowerQuery)
            },
            albumResults = catalogue.albums.filter { album ->
                album.title.lowercase(Locale.getDefault()).contains(lowerQuery) ||
                    album.artistName.lowercase(Locale.getDefault()).contains(lowerQuery)
            },
            trackResults = catalogue.tracks.filter { track ->
                track.title.lowercase(Locale.getDefault()).contains(lowerQuery) ||
                    track.artistName.lowercase(Locale.getDefault()).contains(lowerQuery) ||
                    track.albumTitle.lowercase(Locale.getDefault()).contains(lowerQuery)
            },
            isSearchActive = true
        )
    }

    /**
     * Starts playback of the selected track using the current search result tracks as the queue,
     * then navigates to the player screen.
     *
     * Navigation is initiated immediately so the UI never blocks waiting for the Media3 engine
     * to prepare the queue; the player screen observes the playback flow and adapts as the
     * engine transitions through BUFFERING → PLAYING.
     *
     * @param track Track to begin playing.
     */
    private fun playTrack(track: Track) {
        val model = currentModel()
        val queue = if (model.isSearchActive && model.trackResults.isNotEmpty()) {
            model.trackResults
        } else {
            catalogue.tracks
        }

        if (queue.isEmpty()) {
            emitEffect(
                SearchUiEffect.PlaybackError(
                    resolveString(R.string.search_playback_empty_queue)
                )
            )
            return
        }

        // Open the player overlay immediately so the UI never blocks waiting for the Media3 engine
        // to prepare the queue; the player screen observes the playback flow and adapts as the
        // engine transitions through BUFFERING → PLAYING.
        playerOverlayManager.open()

        viewModelScope.launch(exceptionHandler) {
            playTrackUseCase(track, queue).fold(
                onSuccess = { /* navigation already triggered above */ },
                onError = { error ->
                    emitEffect(
                        SearchUiEffect.PlaybackError(
                            error?.toUserMessage() ?: PlaybackStrings.playbackFailed
                        )
                    )
                }
            )
        }
    }

    /**
     * Applies [patch] to the latest model, so independent updates never drop each other's fields.
     *
     * Always called on the main thread with no suspension between read and write. Only the data
     * changes, so a background update cannot dismiss an error dialog.
     */
    private fun patchModel(patch: SearchUiModel.() -> SearchUiModel) {
        updateUiData(currentModel().patch())
    }

    /** Returns the current [SearchUiModel] snapshot or a default if none is set. */
    private fun currentModel(): SearchUiModel = uiState.value.data ?: SearchUiModel()

    private companion object {
        /** Recent rows shown above the genres. */
        const val MAX_RECENT_ITEMS = 3
    }
}

/** Shows a resolved photo wherever the artist is already on screen, without filtering again. */
private fun SearchUiModel.withArtistImage(artistId: Long, imageUrl: String?): SearchUiModel = copy(
    artistResults = artistResults.map { if (it.id == artistId) it.copy(imageUrl = imageUrl) else it },
    recentItems = recentItems.map { item ->
        if (item is SearchRecentItem.ArtistItem && item.artist.id == artistId) {
            SearchRecentItem.ArtistItem(item.artist.copy(imageUrl = imageUrl))
        } else {
            item
        }
    }
)
