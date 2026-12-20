package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImagePainter
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack

/**
 * Washes an Editorial surface with the blurred colours of a cover, fading into the background.
 *
 * Shared by the album page and the audio details sheet. The cover is blurred inside an
 * offscreen layer so the scrim composites over it in one pass.
 *
 * @param artwork Coil model of the cover (URL or content URI), or `null` for no cover.
 * @param blur Blur radius of the cover.
 * @param imageAlpha Opacity of the blurred cover.
 * @param scrim Vertical scrim drawn over the cover.
 * @param modifier Bounds of the wash.
 * @param fallback Drawn instead of the cover while it loads, fails or is missing;
 *   `null` leaves the plain background.
 */
@Composable
internal fun EditorialArtworkWash(
    artwork: Any?,
    blur: Dp,
    imageAlpha: Float,
    scrim: Brush,
    modifier: Modifier = Modifier,
    fallback: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val request = remember(context, artwork) {
        ImageRequest.Builder(context).data(artwork).build()
    }
    var isLoaded by remember(artwork) { mutableStateOf(false) }
    Box(modifier.background(AudiophileBlack).graphicsLayer {
        compositingStrategy = CompositingStrategy.Offscreen
    }) {
        if (!isLoaded) fallback?.invoke()
        if (artwork != null) {
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().blur(blur),
                alpha = imageAlpha,
                onState = { isLoaded = it is AsyncImagePainter.State.Success },
            )
        }
        Box(Modifier.fillMaxSize().background(scrim))
    }
}
