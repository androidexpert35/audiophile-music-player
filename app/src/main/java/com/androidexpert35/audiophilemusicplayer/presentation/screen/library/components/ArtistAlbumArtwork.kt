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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.Image
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Album
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/**
 * Loads one album cover at its layout constraints, using the cached remote cover if local art fails.
 *
 * @param album Indexed album.
 * @param modifier Exact tile or cover bounds.
 * @param showPlaceholder Whether to draw the album icon under a cover that is missing or still
 *   loading; `false` leaves whatever is behind visible.
 * @param onLoaded Receives the decoded cover. The bitmap is then readable by the CPU.
 * @param onUnavailable Invoked once every source of the album has failed.
 */
@Composable
internal fun ArtistAlbumArtwork(
    album: Album,
    modifier: Modifier = Modifier,
    showPlaceholder: Boolean = true,
    onLoaded: ((Image) -> Unit)? = null,
    onUnavailable: () -> Unit = {},
) {
    val sources = remember(album.artUri, album.remoteArtUrl) {
        listOfNotNull(album.artUri, album.remoteArtUrl).filter(String::isNotBlank).distinct()
    }
    var index by remember(sources) { mutableIntStateOf(0) }
    val context = LocalContext.current
    Box(
        modifier.then(
            if (showPlaceholder) Modifier.background(MaterialTheme.colorScheme.surfaceContainer) else Modifier
        ),
        contentAlignment = Alignment.Center,
    ) {
        if (showPlaceholder) {
            Icon(
                imageVector = Icons.Filled.Album,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(32.dp),
            )
        }
        sources.getOrNull(index)?.let { source ->
            AsyncImage(
                model = if (onLoaded == null) source else remember(source) {
                    ImageRequest.Builder(context).data(source).allowHardware(false).build()
                },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onSuccess = { onLoaded?.invoke(it.result.image) },
                onError = {
                    index++
                    if (index == sources.size) onUnavailable()
                },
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
