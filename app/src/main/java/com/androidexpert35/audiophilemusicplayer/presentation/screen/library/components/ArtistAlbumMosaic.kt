package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Album
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/**
 * Stands in for a missing artist photo with up to four of the artist's album covers.
 *
 * Image constraints are bounded, so Coil decodes each cover at its displayed tile size. One
 * cover fills the bounds and two share them side by side.
 *
 * @param albums Albums of the artist; only the first four are drawn.
 * @param modifier Exact bounds of the mosaic.
 * @param showPlaceholder Whether a cover that fails to load shows the album icon.
 * @param onCoverUnavailable Invoked with an album whose cover cannot be loaded.
 */
@Composable
internal fun ArtistAlbumMosaic(
    albums: List<Album>,
    modifier: Modifier = Modifier,
    showPlaceholder: Boolean = true,
    onCoverUnavailable: (Album) -> Unit = {},
) {
    val covers = albums.take(4)
    if (covers.isEmpty()) return
    val rows = if (covers.size <= 2) listOf(covers) else covers.chunked(2)
    Column(modifier) {
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth().weight(1f)) {
                row.forEach { album ->
                    ArtistAlbumArtwork(
                        album = album,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        showPlaceholder = showPlaceholder,
                        onUnavailable = { onCoverUnavailable(album) },
                    )
                }
                if (covers.size == 3 && row.size == 1) {
                    Spacer(Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

@Preview
@Composable
private fun ArtistAlbumMosaicPreview() {
    AudiophileMusicPlayerTheme {
        ArtistAlbumMosaic(
            albums = List(4) { Album(it.toLong(), "Night Sessions", "Aria Lenz", null, trackCount = 8, year = 2024) },
            modifier = Modifier.size(150.dp),
        )
    }
}
