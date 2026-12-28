package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Album
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion.AlbumCoverOrigin
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion.albumCoverInFlight
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileArtworkHairline
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens

/**
 * Center the album artwork and present the release and artist in the Editorial hierarchy.
 *
 * The cover is drawn from the first frame, before the album is loaded, so the one the listener
 * touched has a place to land.
 *
 * @param album Album displayed by the screen, or `null` while it loads.
 * @param arrival Cover that opened this page and travels to the hero, when there is one.
 * @param onArtistClick Opens the corresponding artist.
 * @param modifier Optional modifier for the hero.
 */
@Composable
internal fun AlbumEditorialHero(
    album: Album?,
    arrival: AlbumCoverOrigin?,
    onArtistClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val artwork = album?.let { it.remoteArtUrl ?: it.artUri } ?: arrival?.artwork
    val request = remember(context, artwork) {
        // The smaller copy already on screen stands in while the full size is decoded.
        val shown = artwork?.let { source ->
            SingletonImageLoader.get(context).memoryCache?.let { cache ->
                val key = source.toString()
                // Coil may append "-<last modified>" to the source of a local file.
                cache.keys.firstOrNull { it.key == key || it.key.startsWith("$key-") }
            }
        }
        ImageRequest.Builder(context).data(artwork).placeholderMemoryCacheKey(shown)
            .crossfade(if (shown == null) MotionTokens.DurationMedium else 0).build()
    }
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = LibraryEditorialTokens.PagePadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.albumCoverInFlight(arrival?.key, 18.dp).size(240.dp).shadow(24.dp, shape)
                .clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(1.dp, AudiophileArtworkHairline, shape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Album,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.size(80.dp),
            )
            AsyncImage(
                model = request,
                contentDescription = album?.let { stringResource(R.string.cd_album_art, it.title) },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (album == null) return@Column
        Spacer(Modifier.height(22.dp))
        Text(
            text = if (album.year > 0) stringResource(R.string.album_editorial_year, album.year)
                else stringResource(R.string.album_editorial_overline),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.6.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = album.title,
            fontSize = 32.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.9).sp,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(
            text = album.artistName,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 2.dp).clickable(onClick = onArtistClick),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun AlbumEditorialHeroPreview() {
    AudiophileMusicPlayerTheme {
        AlbumEditorialHero(Album(id = 1L, title = "Night Sessions", artistName = "Aria Lenz", artUri = null, trackCount = 9, year = 2024), arrival = null, onArtistClick = {})
    }
}
