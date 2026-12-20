package com.androidexpert35.audiophilemusicplayer.presentation.screen.search

import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Album
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Artist
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.search.SearchGenreTile
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.search.SearchRecentItem
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.search.SearchUiModel

/** The design must keep its proportions at every phone width, and survive a larger font. */
@Preview(name = "360 dp", locale = "it", widthDp = 360, heightDp = 780)
@Preview(name = "390 dp", locale = "it", widthDp = 390, heightDp = 844)
@Preview(name = "411 dp", locale = "it", widthDp = 411, heightDp = 890)
@Preview(name = "360 dp, font 1.3", locale = "it", widthDp = 360, heightDp = 780, fontScale = 1.3f)
private annotation class SearchPreviews

private val ariaLenz = Artist(1, "Aria Lenz", albumCount = 4, trackCount = 31)
private val bluePier = Artist(2, "Blue Pier Quartet", albumCount = 1, trackCount = 3)
private val blueHour = Album(1, "Blue Hour EP", "Aria Lenz", null, trackCount = 3, year = 2022)
private val harbourRoad = Album(2, "Harbour Road", "Blue Pier Quartet", null, trackCount = 3, year = 2021)

private fun track(id: Long, title: String, artist: String, album: String, format: AudioFormat) = Track(
    id = id, title = title, artistName = artist, albumTitle = album, albumId = id,
    durationMs = 312_000L, uri = "content://tracks/$id", trackNumber = 1, discNumber = 1,
    audioFormat = format, fileSizeBytes = 110_000_000L, dateAdded = 0L,
)

private val hiRes = AudioFormat(96_000, 24, 2, AudioCodec.FLAC, isLossless = true)
private val cd = AudioFormat(44_100, 16, 2, AudioCodec.FLAC, isLossless = true)
private val dsd = AudioFormat(2_822_400, 1, 2, AudioCodec.DSD_64, isLossless = true)

private val idleModel = SearchUiModel(
    isLibraryReady = true,
    recentItems = listOf(
        SearchRecentItem.ArtistItem(ariaLenz),
        SearchRecentItem.AlbumItem(blueHour.copy(title = "Night Sessions")),
        SearchRecentItem.TrackItem(track(3, "Harbour Lights", "The Meridians", "Glass Harbour", hiRes)),
    ),
    genreTiles = listOf("Jazz", "Classica", "Elettronica", "Ambient", "Folk", "Contemporanea")
        .map { SearchGenreTile(it, covers = emptyList()) },
)

private val resultsModel = SearchUiModel(
    query = "blue",
    isLibraryReady = true,
    isSearchActive = true,
    artistResults = listOf(bluePier),
    albumResults = listOf(blueHour, harbourRoad),
    trackResults = listOf(
        track(1, "Blue Hour", "Aria Lenz", "Night Sessions", hiRes),
        track(2, "Blue Hour (live)", "Aria Lenz", "Live at Halle 9", dsd),
        track(3, "Nocturne in Blue", "Aria Lenz", "Night Sessions", hiRes),
        track(4, "Nocturne in Blue (demo)", "Aria Lenz", "Night Sessions", cd),
    ),
    currentPlayingTrackId = 3,
)

private const val LONG_NAME = "An exceptionally long name that cannot possibly fit on one line"

private val longNamesModel = resultsModel.copy(
    query = LONG_NAME,
    artistResults = listOf(bluePier.copy(name = LONG_NAME)),
    albumResults = listOf(blueHour.copy(title = LONG_NAME, artistName = LONG_NAME)),
    trackResults = listOf(track(1, LONG_NAME, LONG_NAME, LONG_NAME, hiRes)),
)

@Composable
private fun PreviewFrame(model: SearchUiModel) {
    AudiophileMusicPlayerTheme {
        Surface(color = AudiophileBlack) {
            SearchContent(model = model, snackbarHostState = remember { SnackbarHostState() }, onEvent = {})
        }
    }
}

@SearchPreviews
@Composable
private fun SearchIdlePreview() = PreviewFrame(idleModel)

@SearchPreviews
@Composable
private fun SearchIdleLongNamesPreview() = PreviewFrame(
    idleModel.copy(
        recentItems = listOf(SearchRecentItem.ArtistItem(ariaLenz.copy(name = LONG_NAME))),
        genreTiles = listOf(SearchGenreTile(LONG_NAME, covers = emptyList())),
    )
)

@SearchPreviews
@Composable
private fun SearchResultsPreview() = PreviewFrame(resultsModel)

@SearchPreviews
@Composable
private fun SearchLongNamesPreview() = PreviewFrame(longNamesModel)

@SearchPreviews
@Composable
private fun SearchNoResultsPagePreview() =
    PreviewFrame(SearchUiModel(query = "chet baker", isLibraryReady = true, isSearchActive = true))
