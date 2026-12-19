package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Artist
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/**
 * Artist list row rendered inside the library catalogue.
 *
 * @param artist Artist rendered in the row.
 * @param onClick Callback opening the selected artist destination.
 * @param onImageRequest Callback requesting best-effort remote enrichment when
 *   this visible row has no cached artist image.
 * @param modifier Optional [Modifier] for the root surface.
 */
@Composable
internal fun LibraryArtistRow(
    artist: Artist,
    onClick: () -> Unit,
    onImageRequest: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val albumCountLabel = pluralStringResource(R.plurals.library_album_count, artist.albumCount, artist.albumCount)
    val trackCountLabel = pluralStringResource(R.plurals.library_track_count, artist.trackCount, artist.trackCount)
    // Memoize the secondary label — listOf + joinToString allocate every recomposition.
    val subtitleText = remember(artist.id, albumCountLabel, trackCountLabel) {
        listOf(albumCountLabel, trackCountLabel).joinToString(separator = " · ")
    }

    // Editorial restyle: a flat row (no card or elevation) on the design's type scale;
    // the content (round portrait, name, album and track counts) is unchanged.
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = LibraryEditorialTokens.PlaylistRowHeight)
            .clip(RoundedCornerShape(LibraryEditorialTokens.TrackRowCorner))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(LibraryEditorialTokens.PlaylistRowGap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArtistArtwork(
            artist = artist,
            shape = CircleShape,
            onImageRequest = onImageRequest,
            modifier = Modifier.size(LibraryEditorialTokens.PlaylistMosaicSize)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = artist.name,
                fontSize = LibraryEditorialTokens.TrackTitleSize,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitleText,
                fontSize = LibraryEditorialTokens.TrackSubtitleSize,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF101114)
@Composable
private fun LibraryArtistRowPreview() {
    AudiophileMusicPlayerTheme {
        LibraryArtistRow(
            artist = Artist(
                id = 22L,
                name = "Miles Davis",
                albumCount = 18,
                trackCount = 142
            ),
            onClick = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}
