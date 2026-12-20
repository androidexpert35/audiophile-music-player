package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryRecentAlbum

/**
 * Show local releases by the album artist in the Editorial cover carousel.
 *
 * @param artistName Album artist shown in the section title.
 * @param albums Other indexed albums with playable tracks.
 * @param onArtistClick Opens the artist page.
 * @param onAlbumClick Opens an album by ID.
 * @param modifier Optional modifier for the section.
 */
@Composable
internal fun AlbumEditorialRelatedSection(
    artistName: String,
    albums: List<LibraryRecentAlbum>,
    onArtistClick: () -> Unit,
    onAlbumClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        SectionHeader(
            title = stringResource(R.string.album_editorial_more_by, artistName),
            modifier = Modifier.padding(horizontal = LibraryEditorialTokens.PagePadding),
            actionLabel = stringResource(R.string.album_editorial_artist),
            onAction = onArtistClick,
        )
        LazyRow(
            modifier = Modifier.padding(top = 12.dp),
            contentPadding = PaddingValues(horizontal = LibraryEditorialTokens.PagePadding),
            horizontalArrangement = Arrangement.spacedBy(LibraryEditorialTokens.CarouselGap),
        ) {
            items(albums, key = { it.key }) { album ->
                LibraryRecentAlbumCard(
                    album = album,
                    onClick = { onAlbumClick(album.coverTrack.albumId) },
                    subtitle = album.coverTrack.year.takeIf { it > 0 }?.toString().orEmpty(),
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun AlbumEditorialRelatedSectionPreview() {
    val cover = Track(
        id = 1L, title = "Live", artistName = "Aria Lenz",
        albumTitle = "Live at Halle 9", albumId = 3L, durationMs = 240_000L,
        uri = "content://tracks/1", trackNumber = 1, discNumber = 1,
        audioFormat = AudioFormat.UNKNOWN, fileSizeBytes = 1L, dateAdded = 0L, year = 2023,
    )
    AudiophileMusicPlayerTheme {
        AlbumEditorialRelatedSection(
            "Aria Lenz",
            listOf(LibraryRecentAlbum("id_3", cover.albumTitle, cover.artistName, cover)),
            {}, {},
        )
    }
}
