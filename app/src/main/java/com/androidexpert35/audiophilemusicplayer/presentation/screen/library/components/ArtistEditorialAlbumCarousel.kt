package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Album
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/**
 * Shows the artist's releases or credited appearances using the shared Editorial cover cards.
 *
 * @param albums Local albums ordered by release year.
 * @param tracksByAlbum Indexed artist tracks associated with each album.
 * @param isAppearance Whether to use the compact cover and album artist subtitle.
 * @param onAlbumClick Opens an album overview.
 */
@Composable
internal fun ArtistEditorialAlbumCarousel(
    albums: List<Album>,
    tracksByAlbum: Map<Long, List<Track>>,
    isAppearance: Boolean,
    onAlbumClick: (Long) -> Unit,
) {
    if (albums.isEmpty()) return
    Column(Modifier.padding(top = LibraryEditorialTokens.SectionTopGap)) {
        SectionHeader(
            title = stringResource(
                if (isAppearance) R.string.artist_description_appears_on_title
                else R.string.artist_description_albums_title
            ),
            modifier = Modifier.padding(horizontal = LibraryEditorialTokens.PagePadding),
        )
        LazyRow(
            modifier = Modifier.padding(top = 12.dp),
            contentPadding = PaddingValues(horizontal = LibraryEditorialTokens.PagePadding),
            horizontalArrangement = Arrangement.spacedBy(LibraryEditorialTokens.CarouselGap),
        ) {
            items(albums, key = { it.id }) { album ->
                val tracks = tracksByAlbum[album.id].orEmpty()
                // An album-wide badge is only available when all indexed album tracks agree.
                val quality = remember(tracks, album.trackCount, isAppearance) {
                    if (isAppearance || tracks.size != album.trackCount) null
                    else tracks.map { LibraryTrackSpecFormatter.build(it).tag }.distinct().singleOrNull()
                }
                EditorialAlbumCoverCard(
                    title = album.title,
                    subtitle = if (isAppearance) album.artistName else
                        album.year.takeIf { it > 0 }?.toString().orEmpty(),
                    onClick = { onAlbumClick(album.id) },
                    albumId = album.id,
                    coverArtwork = album.artUri ?: album.remoteArtUrl,
                    coverSize = if (isAppearance) 120.dp else LibraryEditorialTokens.CarouselCoverSize,
                    quality = quality,
                ) { artworkModifier, _ ->
                    ArtistAlbumArtwork(album, artworkModifier)
                }
            }
        }
    }
}

@Preview(widthDp = 390, showBackground = true)
@Composable
private fun ArtistEditorialAlbumCarouselPreview() {
    AudiophileMusicPlayerTheme {
        ArtistEditorialAlbumCarousel(
            listOf(Album(1, "Night Sessions", "Aria Lenz", null, trackCount = 8, year = 2024)),
            emptyMap(), false, {},
        )
    }
}
