package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Album
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.EditorialArtworkWash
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
    val scrim = remember {
        Brush.verticalGradient(
            0f to AudiophileBlack.copy(alpha = 0.20f),
            0.55f to AudiophileBlack.copy(alpha = 0.55f),
            1f to AudiophileBlack,
        )
    }
    EditorialArtworkWash(
        artwork = album?.remoteArtUrl ?: album?.artUri,
        blur = 80.dp,
        imageAlpha = 0.7f,
        scrim = scrim,
        modifier = modifier,
    )
}

@Preview
@Composable
private fun AlbumEditorialBackgroundPreview() {
    AudiophileMusicPlayerTheme {
        AlbumEditorialBackground(null, Modifier.fillMaxSize())
    }
}
