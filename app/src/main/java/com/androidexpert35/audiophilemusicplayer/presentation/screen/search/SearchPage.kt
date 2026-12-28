package com.androidexpert35.audiophilemusicplayer.presentation.screen.search

import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Album
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.LocalShellReselections
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.BottomNavDestination
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.ArtistAlbumArtwork
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.EditorialAlbumCoverCard
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.EditorialTrackRow
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.SectionHeader
import com.androidexpert35.audiophilemusicplayer.presentation.screen.search.components.SearchArtistRow
import com.androidexpert35.audiophilemusicplayer.presentation.screen.search.components.SearchEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.screen.search.components.SearchGenreRow
import com.androidexpert35.audiophilemusicplayer.presentation.screen.search.components.SearchInputBar
import com.androidexpert35.audiophilemusicplayer.presentation.screen.search.components.SearchNoResults
import com.androidexpert35.audiophilemusicplayer.presentation.screen.search.components.SearchRecentRow
import com.androidexpert35.audiophilemusicplayer.presentation.theme.EditorialRoboto
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.search.SearchRecentItem
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.search.SearchUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.search.SearchUiModel
import kotlinx.coroutines.flow.filter

/**
 * Search page inside the 390 dp frame: title, field and one of the idle, results or empty states.
 *
 * @param model Current immutable search state.
 * @param shellBottomPadding Space reserved for the mini-player and tab bar, in the scaled unit.
 * @param onEvent Callback routing user intents back to the ViewModel.
 */
@Composable
internal fun SearchPage(
    model: SearchUiModel,
    shellBottomPadding: Dp,
    onEvent: (SearchUiEvent) -> Unit,
) {
    val listState = rememberLazyListState()
    val albumRowState = rememberLazyListState()
    val focusManager = LocalFocusManager.current
    val fieldFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val reselections = LocalShellReselections.current
    // Tapping the Search tab again while here scrolls back to the field and opens the keyboard.
    LaunchedEffect(reselections) {
        reselections.filter { it == BottomNavDestination.SEARCH }.collect {
            listState.scrollToItem(0)
            // The field item may have just been composed by the scroll: wait for that frame.
            withFrameNanos { }
            fieldFocus.requestFocus()
            keyboard?.show()
        }
    }
    // Clearing the focus also hides the keyboard.
    val dismissKeyboard: () -> Unit = { focusManager.clearFocus() }
    val openFromSearch: (SearchUiEvent) -> Unit = { event ->
        dismissKeyboard()
        onEvent(event)
    }

    // Only a finger drag counts: returning to the top after a new query must keep the keyboard.
    val isDragged by listState.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(isDragged) { if (isDragged) dismissKeyboard() }

    // Saved, so coming back from a result restores the scroll position instead of resetting it.
    var scrolledQuery by rememberSaveable { mutableStateOf(model.query) }
    LaunchedEffect(model.query) {
        if (model.query != scrolledQuery) {
            scrolledQuery = model.query
            listState.scrollToItem(0)
            albumRowState.scrollToItem(0)
        }
    }

    ProvideTextStyle(
        TextStyle(
            fontFamily = EditorialRoboto,
            letterSpacing = 0.sp,
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        )
    ) {
        ScaledTouchTargets {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = LibraryEditorialTokens.MastheadTopPadding,
                    bottom = shellBottomPadding,
                ),
            ) {
                item(key = "title", contentType = "title") { SearchTitle() }
                item(key = "field", contentType = "field") {
                    SearchInputBar(
                        query = model.query,
                        onQueryChanged = { onEvent(SearchUiEvent.QueryChanged(it)) },
                        onClearQuery = { onEvent(SearchUiEvent.ClearSearch) },
                        onSearch = dismissKeyboard,
                        focusRequester = fieldFocus,
                        modifier = Modifier.padding(
                            start = LibraryEditorialTokens.PagePadding,
                            end = LibraryEditorialTokens.PagePadding,
                            top = SearchEditorialTokens.TitleToField,
                        ),
                    )
                }
                when {
                    !model.isLibraryReady -> Unit
                    !model.isSearchActive -> {
                        recentItems(model, openFromSearch, onEvent)
                        genres(model, openFromSearch)
                    }
                    model.hasResults -> {
                        artistResults(model, openFromSearch, onEvent)
                        albumResults(model.albumResults, albumRowState, openFromSearch)
                        trackResults(model, openFromSearch)
                    }
                    else -> item(key = "no_results", contentType = "no_results") {
                        SearchNoResults(Modifier.padding(top = SearchEditorialTokens.EmptyTopGap))
                    }
                }
            }
        }
    }
}

private val SearchUiModel.hasResults: Boolean
    get() = artistResults.isNotEmpty() || albumResults.isNotEmpty() || trackResults.isNotEmpty()

@Composable
private fun SearchTitle() {
    Text(
        text = stringResource(R.string.nav_search),
        fontSize = LibraryEditorialTokens.TitleSize,
        lineHeight = LibraryEditorialTokens.TitleLineHeight,
        letterSpacing = LibraryEditorialTokens.TitleLetterSpacing,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        modifier = Modifier
            .padding(horizontal = LibraryEditorialTokens.PagePadding)
            .semantics { heading() },
    )
}

/**
 * Keeps small targets ("Cancella", the clear cross) at 48 system dp inside the scaled frame.
 *
 * The viewport already converts Material's minimum size to the scaled unit; the same value is
 * used for the invisible touch expansion of plain clickables.
 */
@Composable
private fun ScaledTouchTargets(content: @Composable () -> Unit) {
    val system = LocalViewConfiguration.current
    val target = LocalMinimumInteractiveComponentSize.current
    val configuration = remember(system, target) {
        object : ViewConfiguration by system {
            override val minimumTouchTargetSize: DpSize = DpSize(target, target)
        }
    }
    CompositionLocalProvider(LocalViewConfiguration provides configuration, content = content)
}

/** Section title at the page padding, 28 dp below the previous section. */
@Composable
private fun SearchSectionHeader(
    title: String,
    resultCount: Int? = null,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    SectionHeader(
        title = title,
        modifier = Modifier.padding(
            start = LibraryEditorialTokens.PagePadding,
            end = LibraryEditorialTokens.PagePadding,
            top = LibraryEditorialTokens.SectionTopGap,
        ),
        actionLabel = actionLabel,
        onAction = onAction,
        count = resultCount,
        countDescription = resultCount?.let { pluralStringResource(R.plurals.search_result_count, it, it) },
        isActionOnBaseline = true,
    )
}

/** Space between a section header and its first 62 dp row. */
private fun firstRowPadding(index: Int) =
    Modifier.padding(top = if (index == 0) SearchEditorialTokens.HeaderToRows else 0.dp)

private fun LazyListScope.recentItems(
    model: SearchUiModel,
    open: (SearchUiEvent) -> Unit,
    onEvent: (SearchUiEvent) -> Unit,
) {
    if (model.recentItems.isEmpty()) return
    item(key = "recents_header", contentType = "header") {
        SearchSectionHeader(
            title = stringResource(R.string.search_recent_title),
            actionLabel = stringResource(R.string.search_recent_clear),
            onAction = { onEvent(SearchUiEvent.ClearRecentSearches) },
        )
    }
    itemsIndexed(
        items = model.recentItems,
        key = { _, item -> "recent_${item.key}" },
        contentType = { _, _ -> "row" },
    ) { index, item ->
        Box(firstRowPadding(index)) {
            SearchRecentRow(
                item = item,
                coverAlbums = (item as? SearchRecentItem.ArtistItem)
                    ?.let { model.artistCovers[it.artist.id] }.orEmpty(),
                onImageRequest = { onEvent(SearchUiEvent.LoadArtistImage(it)) },
                onClick = {
                    open(
                        when (item) {
                            is SearchRecentItem.ArtistItem -> SearchUiEvent.OpenArtistDescription(item.artist)
                            is SearchRecentItem.AlbumItem -> SearchUiEvent.OpenAlbumOverview(item.album)
                            is SearchRecentItem.TrackItem -> SearchUiEvent.PlayTrack(item.track)
                        }
                    )
                },
            )
        }
    }
}

private fun LazyListScope.genres(model: SearchUiModel, open: (SearchUiEvent) -> Unit) {
    if (model.genreTiles.isEmpty()) return
    item(key = "genres_header", contentType = "header") {
        SearchSectionHeader(title = stringResource(R.string.library_genres_section_label))
    }
    itemsIndexed(
        items = model.genreTiles.chunked(2),
        key = { _, row -> "genre_${row.first().name}" },
        contentType = { _, _ -> "genres" },
    ) { index, row ->
        SearchGenreRow(
            tiles = row,
            onGenreClick = { open(SearchUiEvent.OpenGenre(it.name)) },
            modifier = Modifier.padding(
                start = LibraryEditorialTokens.PagePadding,
                end = LibraryEditorialTokens.PagePadding,
                top = if (index == 0) SearchEditorialTokens.HeaderToCovers else SearchEditorialTokens.GenreTileGap,
            ),
        )
    }
}

private fun LazyListScope.artistResults(
    model: SearchUiModel,
    open: (SearchUiEvent) -> Unit,
    onEvent: (SearchUiEvent) -> Unit,
) {
    if (model.artistResults.isEmpty()) return
    item(key = "artists_header", contentType = "header") {
        SearchSectionHeader(stringResource(R.string.library_artists_section_label), model.artistResults.size)
    }
    itemsIndexed(
        items = model.artistResults,
        key = { _, artist -> "artist_${artist.id}" },
        contentType = { _, _ -> "row" },
    ) { index, artist ->
        Box(firstRowPadding(index)) {
            SearchArtistRow(
                artist = artist,
                coverAlbums = model.artistCovers[artist.id].orEmpty(),
                onImageRequest = { onEvent(SearchUiEvent.LoadArtistImage(artist)) },
                onClick = { open(SearchUiEvent.OpenArtistDescription(artist)) },
            )
        }
    }
}

private fun LazyListScope.albumResults(
    albums: List<Album>,
    rowState: LazyListState,
    open: (SearchUiEvent) -> Unit,
) {
    if (albums.isEmpty()) return
    item(key = "albums_header", contentType = "header") {
        SearchSectionHeader(stringResource(R.string.library_albums_section_label), albums.size)
    }
    item(key = "albums", contentType = "albums") {
        LazyRow(
            state = rowState,
            modifier = Modifier.padding(top = SearchEditorialTokens.HeaderToCovers),
            contentPadding = PaddingValues(horizontal = LibraryEditorialTokens.PagePadding),
            horizontalArrangement = Arrangement.spacedBy(LibraryEditorialTokens.CarouselGap),
        ) {
            items(albums, key = { it.id }) { album ->
                EditorialAlbumCoverCard(
                    title = album.title,
                    subtitle = listOfNotNull(album.artistName, album.year.takeIf { it > 0 }?.toString())
                        .filter(String::isNotBlank).joinToString(" · "),
                    onClick = { open(SearchUiEvent.OpenAlbumOverview(album)) },
                    albumId = album.id,
                    coverArtwork = album.artUri ?: album.remoteArtUrl,
                    subtitleGap = 0.dp,
                ) { artworkModifier, _ ->
                    ArtistAlbumArtwork(album, artworkModifier)
                }
            }
        }
    }
}

private fun LazyListScope.trackResults(model: SearchUiModel, open: (SearchUiEvent) -> Unit) {
    if (model.trackResults.isEmpty()) return
    item(key = "tracks_header", contentType = "header") {
        SearchSectionHeader(stringResource(R.string.search_songs_section_label), model.trackResults.size)
    }
    itemsIndexed(
        items = model.trackResults,
        key = { _, track -> "track_${track.id}" },
        contentType = { _, _ -> "track" },
    ) { index, track ->
        EditorialTrackRow(
            track = track,
            isCurrentlyPlaying = track.id == model.currentPlayingTrackId,
            onClick = { open(SearchUiEvent.PlayTrack(track)) },
            modifier = firstRowPadding(index).padding(horizontal = SearchEditorialTokens.RowOuterInset),
        )
    }
}
