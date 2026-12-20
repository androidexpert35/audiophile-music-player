package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Album
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/**
 * Loads one album cover at its layout constraints, using the cached remote cover if local art fails.
 *
 * @param album Indexed album.
 * @param modifier Exact tile or cover bounds.
 */
@Composable
internal fun ArtistAlbumArtwork(album: Album, modifier: Modifier = Modifier) {
    val sources = remember(album.artUri, album.remoteArtUrl) {
        listOfNotNull(album.artUri, album.remoteArtUrl).filter(String::isNotBlank).distinct()
    }
    var index by remember(sources) { mutableIntStateOf(0) }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainer), contentAlignment = Alignment.Center) {
        Icon(
            imageVector = Icons.Filled.Album,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(32.dp),
        )
        sources.getOrNull(index)?.let { source ->
            AsyncImage(
                model = source,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onError = { index++ },
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ArtistAlbumArtworkPreview() {
    AudiophileMusicPlayerTheme {
        ArtistAlbumArtwork(Album(1, "Night Sessions", "Aria Lenz", null, trackCount = 8, year = 2024), Modifier.size(150.dp))
    }
}
