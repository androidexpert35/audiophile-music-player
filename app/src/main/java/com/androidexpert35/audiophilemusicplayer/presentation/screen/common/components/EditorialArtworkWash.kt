package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import coil3.request.crossfade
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
    val hasFallback = fallback != null
    val request = remember(context, artwork, hasFallback) {
        // With a fallback the cover fades in over it instead of replacing it in one frame.
        ImageRequest.Builder(context).data(artwork).apply { if (hasFallback) crossfade(FADE_MILLIS) }.build()
    }
    var isLoaded by remember(artwork) { mutableStateOf(false) }
    val fallbackAlpha by animateFloatAsState(
        targetValue = if (isLoaded) 0f else 1f,
        animationSpec = tween(FADE_MILLIS),
        label = "EditorialArtworkWashFallback",
    )
    Box(modifier.background(AudiophileBlack).graphicsLayer {
        compositingStrategy = CompositingStrategy.Offscreen
    }) {
        if (fallback != null && fallbackAlpha > 0f) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = fallbackAlpha }) { fallback() }
        }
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

/** Cross-fade between the fallback and the loaded cover. */
private const val FADE_MILLIS = 300
