package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Album
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/**
 * Wash the top of the album page with the cover colours, fading into the Editorial background.
 *
 * @param album Album whose resolved cover supplies the tint.
 * @param modifier Bounds of the wash.
 */
@Composable
internal fun AlbumEditorialBackground(album: Album?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val artwork = album?.remoteArtUrl ?: album?.artUri
    val request = remember(context, artwork) {
        ImageRequest.Builder(context).data(artwork).build()
    }
    val scrim = remember {
        Brush.verticalGradient(
            0f to AudiophileBlack.copy(alpha = 0.20f),
            0.55f to AudiophileBlack.copy(alpha = 0.55f),
            1f to AudiophileBlack,
        )
    }
    Box(modifier.background(AudiophileBlack).graphicsLayer {
        compositingStrategy = CompositingStrategy.Offscreen
    }) {
        if (artwork != null) {
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().blur(80.dp),
                alpha = 0.7f,
            )
        }
        Box(Modifier.fillMaxSize().background(scrim))
    }
}

@Preview
@Composable
private fun AlbumEditorialBackgroundPreview() {
    AudiophileMusicPlayerTheme {
        AlbumEditorialBackground(null, Modifier.fillMaxSize())
    }
}
