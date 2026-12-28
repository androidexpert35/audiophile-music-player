package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Album
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Album
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion.rememberAlbumCoverDeparture
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/**
 * Album list row used by the library catalogue.
 *
 * @param album Album rendered in the row.
 * @param onClick Callback invoked when the user opens the detailed album overview.
 * @param modifier Optional [Modifier] for the root surface.
 */
@Composable
internal fun LibraryAlbumRow(
    album: Album,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // Memoize the ImageRequest so that recompositions caused by neighbouring state
    // changes (e.g. liked-state updates) do not cancel an in-flight Coil load.
    val imageRequest = remember(album.artUri) {
        ImageRequest.Builder(context)
            .data(album.artUri)
            .crossfade(200)
            .build()
    }

    val trackCountLabel = pluralStringResource(R.plurals.library_track_count, album.trackCount, album.trackCount)

    // Memoize the secondary label string — joinToString allocates every call.
    val metadataText = remember(album.id, trackCountLabel, album.year) {
        buildList {
            add(trackCountLabel)
            if (album.year > 0) add(album.year.toString())
        }.joinToString(separator = " · ")
    }

    // Editorial restyle: a flat row (no card or elevation) with the design's cover radius
    // and type scale; the content (cover, title, artist, track count, year) is unchanged.
    val cover = rememberAlbumCoverDeparture(
        album.id, album.artUri, LibraryEditorialTokens.PlaylistMosaicCorner, onClick
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = LibraryEditorialTokens.PlaylistRowHeight)
            .clip(RoundedCornerShape(LibraryEditorialTokens.TrackRowCorner))
            .clickable(onClick = cover.onClick ?: onClick)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(LibraryEditorialTokens.PlaylistRowGap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = cover.modifier
                .size(LibraryEditorialTokens.PlaylistMosaicSize)
                .clip(RoundedCornerShape(LibraryEditorialTokens.PlaylistMosaicCorner))
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center
        ) {
            if (album.artUri != null) {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Album,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = album.title,
                fontSize = LibraryEditorialTokens.TrackTitleSize,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = album.artistName,
                fontSize = LibraryEditorialTokens.TrackSubtitleSize,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = metadataText,
                fontFamily = FontFamily.Monospace,
                fontSize = LibraryEditorialTokens.TrackSpecSize,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF101114)
@Composable
private fun LibraryAlbumRowPreview() {
    AudiophileMusicPlayerTheme {
        LibraryAlbumRow(
            album = Album(
                id = 10L,
                title = "Kind of Blue",
                artistName = "Miles Davis",
                artUri = null,
                trackCount = 5,
                year = 1959
            ),
            onClick = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}

