package com.androidexpert35.audiophilemusicplayer.presentation.screen.search.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.toSize
import coil3.Image
import coil3.toBitmap
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.ArtistAlbumArtwork
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.outerHairline
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileSurfaceContainer
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.search.SearchGenreTile

/**
 * One line of the genre grid: two equal tiles, or one tile and an empty half.
 *
 * @param tiles One or two genres.
 * @param onGenreClick Opens the tracks of the genre.
 * @param modifier Optional [Modifier] for the line.
 */
@Composable
internal fun SearchGenreRow(
    tiles: List<SearchGenreTile>,
    onGenreClick: (SearchGenreTile) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(SearchEditorialTokens.GenreTileGap),
    ) {
        tiles.forEach { tile ->
            GenreTile(tile = tile, onClick = { onGenreClick(tile) }, modifier = Modifier.weight(1f))
        }
        if (tiles.size == 1) Spacer(Modifier.weight(1f))
    }
}

/** Genre name over a cropped album cover, or over a plain tile when no cover can be loaded. */
@Composable
private fun GenreTile(tile: SearchGenreTile, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(SearchEditorialTokens.GenreTileCorner)
    var coverIndex by remember(tile.covers) { mutableIntStateOf(0) }
    var artwork by remember(tile.covers) { mutableStateOf<Image?>(null) }
    var tileSize by remember { mutableStateOf(Size.Zero) }
    var nameBounds by remember { mutableStateOf(Rect.Zero) }
    // Inspected once per cover and layout, never while scrolling. Read it in composition only: a
    // first calculation during drawing stops the cover's crossfade at its transparent first frame.
    val scrim by remember(tile.covers) {
        derivedStateOf {
            val image = artwork
            val isMeasured = !tileSize.isEmpty() && !nameBounds.isEmpty
            val neededAlpha = if (image != null && isMeasured) {
                scrimAlphaFor(image.toBitmap().lightestColorBehind(tileSize, nameBounds))
            } else {
                0f
            }
            val nameEnd = if (isMeasured) nameBounds.right / tileSize.width else 0f
            Brush.horizontalGradient(*genreScrimStops(neededAlpha, nameEnd))
        }
    }

    Box(
        modifier = modifier
            .height(SearchEditorialTokens.GenreTileHeight)
            .outerHairline(SearchEditorialTokens.GenreTileCorner)
            .clip(shape)
            .background(AudiophileSurfaceContainer)
            .clickable(onClick = onClick)
            .onSizeChanged { tileSize = it.toSize() },
    ) {
        tile.covers.getOrNull(coverIndex)?.let { album ->
            ArtistAlbumArtwork(
                album = album,
                modifier = Modifier.fillMaxSize(),
                showPlaceholder = false,
                onLoaded = { artwork = it },
                // MediaStore gives every album an artwork address, even when there is no artwork.
                onUnavailable = { coverIndex++ },
            )
            if (artwork != null) {
                Box(Modifier.fillMaxSize().background(scrim))
            }
        }
        Text(
            text = tile.name,
            fontSize = SearchEditorialTokens.GenreNameSize,
            lineHeight = SearchEditorialTokens.GenreNameLineHeight,
            fontWeight = FontWeight.Bold,
            letterSpacing = SearchEditorialTokens.GenreNameLetterSpacing,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(
                    start = SearchEditorialTokens.GenreNameStart,
                    end = SearchEditorialTokens.GenreNameStart,
                    bottom = SearchEditorialTokens.GenreNameBottom,
                )
                .onPlaced { nameBounds = it.boundsInParent() },
        )
    }
}

@Preview(widthDp = 390, showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun SearchGenreRowPreview() {
    AudiophileMusicPlayerTheme {
        SearchGenreRow(
            tiles = listOf(SearchGenreTile("Jazz", emptyList()), SearchGenreTile("Contemporanea", emptyList())),
            onGenreClick = {},
            modifier = Modifier.padding(LibraryEditorialTokens.PagePadding),
        )
    }
}
