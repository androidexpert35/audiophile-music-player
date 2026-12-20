package com.androidexpert35.audiophilemusicplayer.presentation.screen.search.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Album
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Artist
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.ArtistAlbumArtwork
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.ArtistArtwork
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.MOSAIC_COVERS
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.TrackAlbumArtwork
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.search.SearchRecentItem

/**
 * Artist found by the query, with the album and track counts.
 *
 * @param artist Matching artist.
 * @param coverAlbums Albums standing in for a missing photo.
 * @param onImageRequest Asks for the missing photo of a visible artist.
 * @param onClick Opens the artist page.
 */
@Composable
internal fun SearchArtistRow(
    artist: Artist,
    coverAlbums: List<Album>,
    onImageRequest: () -> Unit,
    onClick: () -> Unit,
) {
    val albums = pluralStringResource(R.plurals.library_album_count, artist.albumCount, artist.albumCount)
    val tracks = pluralStringResource(R.plurals.library_track_count, artist.trackCount, artist.trackCount)
    SearchItemRow(title = artist.name, subtitle = "$albums · $tracks", onClick = onClick) {
        SearchArtistArtwork(artist, coverAlbums, onImageRequest)
    }
}

/**
 * Artist, album or track opened earlier from Search.
 *
 * @param item Recent item still present in the library.
 * @param coverAlbums Albums standing in for a missing artist photo.
 * @param onImageRequest Asks for the missing photo of a visible artist.
 * @param onClick Opens the item again.
 */
@Composable
internal fun SearchRecentRow(
    item: SearchRecentItem,
    coverAlbums: List<Album>,
    onImageRequest: (Artist) -> Unit,
    onClick: () -> Unit,
) {
    val coverModifier = Modifier
        .size(LibraryEditorialTokens.TrackCoverSize)
        .outerHairline(LibraryEditorialTokens.TrackCoverCorner)
        .clip(RoundedCornerShape(LibraryEditorialTokens.TrackCoverCorner))
    when (item) {
        is SearchRecentItem.ArtistItem -> SearchItemRow(
            title = item.artist.name,
            subtitle = stringResource(R.string.search_recent_artist),
            onClick = onClick,
        ) {
            SearchArtistArtwork(item.artist, coverAlbums) { onImageRequest(item.artist) }
        }
        is SearchRecentItem.AlbumItem -> SearchItemRow(
            title = item.album.title,
            subtitle = stringResource(R.string.search_recent_album, item.album.artistName),
            onClick = onClick,
        ) {
            ArtistAlbumArtwork(item.album, coverModifier)
        }
        is SearchRecentItem.TrackItem -> SearchItemRow(
            title = item.track.title,
            subtitle = stringResource(R.string.search_recent_track, item.track.artistName),
            onClick = onClick,
        ) {
            TrackAlbumArtwork(item.track, shape = null, modifier = coverModifier, fallbackIconSize = 22.dp)
        }
    }
}

/** Round artwork; the design outlines photos and single covers, not the mosaic. */
@Composable
private fun SearchArtistArtwork(artist: Artist, coverAlbums: List<Album>, onImageRequest: () -> Unit) {
    val isMosaic = artist.imageUrl.isNullOrBlank() && coverAlbums.size >= MOSAIC_COVERS
    val size = LibraryEditorialTokens.TrackCoverSize
    ArtistArtwork(
        artist = artist,
        shape = CircleShape,
        onImageRequest = onImageRequest,
        modifier = Modifier
            .size(size)
            .then(if (isMosaic) Modifier else Modifier.outerHairline(size / 2)),
        coverAlbums = coverAlbums,
    )
}

/** 62 dp row shared by recents and artists; its pressed wash matches the track rows. */
@Composable
private fun SearchItemRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    artwork: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .padding(horizontal = SearchEditorialTokens.RowOuterInset)
            .fillMaxWidth()
            .height(LibraryEditorialTokens.TrackRowHeight)
            .clip(RoundedCornerShape(LibraryEditorialTokens.TrackRowCorner))
            .clickable(onClick = onClick)
            .padding(horizontal = LibraryEditorialTokens.TrackRowInset),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LibraryEditorialTokens.TrackRowGap),
    ) {
        artwork()
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(LibraryEditorialTokens.TrackTextGap),
        ) {
            Text(
                text = title,
                fontSize = LibraryEditorialTokens.TrackTitleSize,
                lineHeight = LibraryEditorialTokens.TrackTitleLineHeight,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                fontSize = LibraryEditorialTokens.TrackSubtitleSize,
                lineHeight = LibraryEditorialTokens.TrackSubtitleLineHeight,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
