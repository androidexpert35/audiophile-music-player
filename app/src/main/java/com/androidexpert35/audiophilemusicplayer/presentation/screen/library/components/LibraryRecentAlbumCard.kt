package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.QualityBadge
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion.rememberAlbumCoverDeparture
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerQualityTag
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileArtworkHairline
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryRecentAlbum

/**
 * One 150 dp cover of the Panoramica "Nuovi nella cartella" row, with title and artist.
 *
 * @param album Recently added album.
 * @param onClick Opens the album overview, or `null` when the album has no screen (untagged files).
 * @param modifier Optional [Modifier] for the card.
 * @param subtitle Secondary label, defaulting to the artist name.
 */
@Composable
internal fun LibraryRecentAlbumCard(
    album: LibraryRecentAlbum,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    subtitle: String = album.artistName,
) {
    EditorialAlbumCoverCard(
        title = album.title,
        subtitle = subtitle,
        onClick = onClick,
        albumId = album.coverTrack.albumId,
        coverArtwork = rememberTrackArtworkData(album.coverTrack),
        modifier = modifier,
    ) { artworkModifier, shape ->
        TrackAlbumArtwork(track = album.coverTrack, shape = shape, modifier = artworkModifier)
    }
}

/**
 * Shared Editorial carousel card layout for local releases and credited appearances.
 *
 * @param title Album title.
 * @param subtitle Year or album artist.
 * @param onClick Opens the album, when available.
 * @param albumId Album whose page the cover travels to.
 * @param coverArtwork Image source of the cover, shown on the album page while it loads.
 * @param modifier Modifier for the card.
 * @param coverSize Reference cover width and height.
 * @param quality Optional quality badge alongside the subtitle.
 * @param subtitleGap Space between the title and the subtitle.
 * @param artwork Cover renderer supplied with its exact size and shape.
 */
@Composable
internal fun EditorialAlbumCoverCard(
    title: String,
    subtitle: String,
    onClick: (() -> Unit)?,
    albumId: Long,
    coverArtwork: Any?,
    modifier: Modifier = Modifier,
    coverSize: Dp = LibraryEditorialTokens.CarouselCoverSize,
    quality: PlayerQualityTag? = null,
    subtitleGap: Dp = if (coverSize < LibraryEditorialTokens.CarouselCoverSize) 0.dp else 4.dp,
    artwork: @Composable (Modifier, Shape) -> Unit,
) {
    val compact = coverSize < LibraryEditorialTokens.CarouselCoverSize
    val corner = if (compact) 12.dp else LibraryEditorialTokens.CarouselCoverCorner
    val shape = RoundedCornerShape(corner)
    val cardShape = RoundedCornerShape(topStart = corner, topEnd = corner)
    val cover = rememberAlbumCoverDeparture(albumId, coverArtwork, corner, onClick)
    val onCoverClick = cover.onClick
    Column(
        modifier = modifier.width(coverSize).clip(cardShape)
            .then(if (onCoverClick != null) Modifier.clickable(onClick = onCoverClick) else Modifier),
    ) {
        artwork(
            cover.modifier.size(coverSize).border(
                LibraryEditorialTokens.StrokeWidth, AudiophileArtworkHairline, shape
            ).clip(shape),
            shape,
        )
        Text(
            text = title,
            fontSize = if (compact) 13.sp else LibraryEditorialTokens.CarouselTitleSize,
            lineHeight = if (compact) 16.sp else 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 9.dp),
        )
        Row(
            modifier = Modifier.padding(top = subtitleGap),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    fontSize = LibraryEditorialTokens.TrackSubtitleSize,
                    lineHeight = LibraryEditorialTokens.TrackSubtitleLineHeight,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            quality?.let { QualityBadge(tag = it) }
        }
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
