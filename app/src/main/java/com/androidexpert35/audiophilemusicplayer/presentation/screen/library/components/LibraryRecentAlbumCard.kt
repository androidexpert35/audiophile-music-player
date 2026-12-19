package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileArtworkHairline
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryRecentAlbum

/**
 * One 150 dp cover of the Panoramica "Nuovi nella cartella" row, with title and artist.
 *
 * @param album Recently added album.
 * @param onClick Opens the album overview.
 * @param modifier Optional [Modifier] for the card.
 */
@Composable
internal fun LibraryRecentAlbumCard(
    album: LibraryRecentAlbum,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(LibraryEditorialTokens.CarouselCoverCorner)
    val coverDescription = stringResource(R.string.cd_album_cover, album.title)
    Column(
        modifier = modifier
            .width(LibraryEditorialTokens.CarouselCoverSize)
            .clip(shape)
            .clickable(onClick = onClick),
    ) {
        TrackAlbumArtwork(
            track = album.coverTrack,
            shape = shape,
            modifier = Modifier
                .size(LibraryEditorialTokens.CarouselCoverSize)
                .border(LibraryEditorialTokens.StrokeWidth, AudiophileArtworkHairline, shape)
                .semantics { contentDescription = coverDescription },
        )
        Text(
            text = album.title,
            fontSize = LibraryEditorialTokens.CarouselTitleSize,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 9.dp),
        )
        Text(
            text = album.artistName,
            fontSize = LibraryEditorialTokens.TrackSubtitleSize,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun LibraryRecentAlbumCardPreview() {
    AudiophileMusicPlayerTheme {
        LibraryRecentAlbumCard(
            album = LibraryRecentAlbum(
                key = "id_1",
                title = "Polar Studies",
                artistName = "Nordlicht Ensemble",
                coverTrack = Track(
                    id = 1L,
                    title = "Aurora I",
                    artistName = "Nordlicht Ensemble",
                    albumTitle = "Polar Studies",
                    albumId = 1L,
                    durationMs = 1_000L,
                    uri = "content://tracks/1",
                    trackNumber = 1,
                    discNumber = 1,
                    audioFormat = AudioFormat.UNKNOWN,
                    fileSizeBytes = 1L,
                    dateAdded = 0L,
                ),
            ),
            onClick = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}
