package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Album
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Artist

/**
 * Renders an artist image or fallback while requesting missing artwork only once per visible item.
 *
 * Both list and grid artist cards use this component so image loading, fallback rendering, and
 * enrichment requests stay visually and behaviorally consistent.
 *
 * @param artist Artist whose photo is shown.
 * @param shape Shape clipping the artwork.
 * @param onImageRequest Asks for a missing photo, once per visible item.
 * @param modifier Exact artwork bounds.
 * @param coverAlbums Albums standing in for a missing photo: four or more draw a 2 × 2 mosaic,
 *   fewer draw a single cover, none keeps the person placeholder.
 */
@Composable
internal fun ArtistArtwork(
    artist: Artist,
    shape: Shape,
    onImageRequest: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    coverAlbums: List<Album> = emptyList()
) {
    val context = LocalContext.current
    val imageRequest = remember(artist.imageUrl) {
        ImageRequest.Builder(context)
            .data(artist.imageUrl)
            .crossfade(200)
            .build()
    }

    var photoLoaded by remember(artist.imageUrl) { mutableStateOf(false) }
    var coverlessAlbumIds by remember(coverAlbums) { mutableStateOf(emptySet<Long>()) }

    LaunchedEffect(artist.id, artist.imageUrl) {
        if (artist.imageUrl.isNullOrBlank()) onImageRequest?.invoke()
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.tertiaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Person,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onTertiaryContainer
        )
        val covers = coverAlbums.filter { it.id !in coverlessAlbumIds }
        if (!photoLoaded && covers.isNotEmpty()) {
            ArtistAlbumMosaic(
                albums = covers.take(if (covers.size >= MOSAIC_COVERS) MOSAIC_COVERS else 1),
                modifier = Modifier.fillMaxSize(),
                showPlaceholder = false,
                // MediaStore gives every album an artwork address, even when there is no artwork:
                // drop the album, so the next one or the person placeholder takes its place.
                onCoverUnavailable = { coverlessAlbumIds = coverlessAlbumIds + it.id }
            )
        }
        if (!artist.imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageRequest,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onSuccess = { photoLoaded = true }
            )
        }
    }
}

/** Covers needed to fill the 2 × 2 mosaic. */
internal const val MOSAIC_COVERS = 4
