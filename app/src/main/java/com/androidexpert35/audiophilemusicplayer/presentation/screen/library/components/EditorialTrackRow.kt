package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.QualityBadge
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.TrackOptionsMenu
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileArtworkHairline
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.EditorialRobotoMono

/**
 * Editorial Songs row: 46 dp cover, title and "artista · album", and on the right the
 * quality tag above the monospace spec, then the ⋮ options menu.
 *
 * The playing row gets an 8 % teal wash, a teal title and animated [EqualizerBars] on the
 * cover. Everything is drawn with plain fills and borders (no glass or blur) so a long
 * list scrolls smoothly; the spec text is memoised per track.
 *
 * Without any menu action the ⋮ button is left out and the spec ends at the row's inset.
 *
 * @param track Track rendered in the row.
 * @param isCurrentlyPlaying Whether this row is the track loaded in playback.
 * @param onClick Starts playback of this track within the visible list.
 * @param onPlayNextClick Inserts the track after the active item.
 * @param onAddToQueueClick Appends the track to the active queue.
 * @param onAddToPlaylistClick Opens the playlist picker for the track.
 * @param onGoToAlbumClick Opens the track's album, or `null` when unavailable.
 * @param onGoToArtistClick Opens the track's artist, or `null` when unavailable.
 * @param modifier Optional [Modifier] for the row.
 * @param isLiked Whether the track is in the liked songs.
 * @param onToggleLikeClick Adds or removes the track from the liked songs (⋮ menu).
 * @param rank Optional personal listening rank for the artist overview.
 */
@Composable
internal fun EditorialTrackRow(
    track: Track,
    isCurrentlyPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onPlayNextClick: (() -> Unit)? = null,
    onAddToQueueClick: (() -> Unit)? = null,
    onAddToPlaylistClick: (() -> Unit)? = null,
    onGoToAlbumClick: (() -> Unit)? = null,
    onGoToArtistClick: (() -> Unit)? = null,
    isLiked: Boolean = false,
    onToggleLikeClick: (() -> Unit)? = null,
    rank: Int? = null,
) {
    val spec = remember(track.id, track.audioFormat, track.fileSizeBytes, track.durationMs) {
        LibraryTrackSpecFormatter.build(track)
    }
    val subtitle = remember(track.artistName, track.albumTitle) {
        listOf(track.artistName, track.albumTitle).filter(String::isNotBlank).joinToString(" · ")
    }
    val hasMenu = onPlayNextClick != null || onAddToQueueClick != null ||
        onAddToPlaylistClick != null || onGoToAlbumClick != null ||
        onGoToArtistClick != null || onToggleLikeClick != null
    val rowShape = RoundedCornerShape(LibraryEditorialTokens.TrackRowCorner)
    val coverShape = RoundedCornerShape(LibraryEditorialTokens.TrackCoverCorner)
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(LibraryEditorialTokens.TrackRowHeight)
            .clip(rowShape)
            .then(
                if (isCurrentlyPlaying) {
                    Modifier.background(primary.copy(alpha = LibraryEditorialTokens.PlayingRowAlpha))
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick)
            .padding(
                start = LibraryEditorialTokens.TrackRowInset,
                end = if (rank != null || !hasMenu) LibraryEditorialTokens.TrackRowInset else 0.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LibraryEditorialTokens.TrackRowGap),
    ) {
        rank?.let {
            Text(
                text = it.toString(),
                fontFamily = EditorialRobotoMono,
                fontSize = 13.sp,
                color = secondary,
                modifier = Modifier.width(16.dp),
            )
        }
        Box(
            modifier = Modifier
                .size(LibraryEditorialTokens.TrackCoverSize)
                .border(LibraryEditorialTokens.StrokeWidth, AudiophileArtworkHairline, coverShape)
                .clip(coverShape),
        ) {
            TrackAlbumArtwork(
                track = track,
                shape = null,
                modifier = Modifier.size(LibraryEditorialTokens.TrackCoverSize),
                fallbackIconSize = 22.dp,
            )
            if (isCurrentlyPlaying) {
                EqualizerBars()
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(LibraryEditorialTokens.TrackTextGap),
        ) {
            Text(
                text = track.title,
                fontSize = LibraryEditorialTokens.TrackTitleSize,
                lineHeight = LibraryEditorialTokens.TrackTitleLineHeight,
                fontWeight = FontWeight.SemiBold,
                color = if (isCurrentlyPlaying) primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (rank == null) subtitle else track.albumTitle,
                fontSize = LibraryEditorialTokens.TrackSubtitleSize,
                lineHeight = LibraryEditorialTokens.TrackSubtitleLineHeight,
                color = secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (spec.tag != null || spec.specText.isNotEmpty()) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(LibraryEditorialTokens.TrackTrailingGap),
            ) {
                spec.tag?.let { tag -> QualityBadge(tag = tag) }
                if (spec.specText.isNotEmpty()) {
                    Text(
                        text = spec.specText,
                        fontFamily = EditorialRobotoMono,
                        fontSize = LibraryEditorialTokens.TrackSpecSize,
                        lineHeight = LibraryEditorialTokens.TrackSpecLineHeight,
                        color = secondary,
                        maxLines = 1,
                    )
                }
            }
        }

        // The design's 32 × 44 dp ⋮ target; the Material 48 dp minimum is released so the
        // narrow trigger does not steal width from the title.
        if (hasMenu) {
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                TrackOptionsMenu(
                    track = track,
                    onPlayNext = onPlayNextClick,
                    onAddToQueue = onAddToQueueClick,
                    onAddToPlaylist = onAddToPlaylistClick,
                    onGoToAlbum = onGoToAlbumClick,
                    onGoToArtist = onGoToArtistClick,
                    iconTint = secondary,
                    onToggleLike = onToggleLikeClick,
                    isLiked = isLiked,
                    modifier = Modifier
                        .padding(end = 2.dp)
                        .size(width = LibraryEditorialTokens.TrackMenuWidth, height = 44.dp),
                )
            }
        }
    }
}

private val previewTrack = Track(
    id = 1L,
    title = "Nocturne in Blue",
    artistName = "Aria Lenz",
    albumTitle = "Night Sessions",
    albumId = 7L,
    durationMs = 312_000L,
    uri = "content://tracks/1",
    trackNumber = 1,
    discNumber = 1,
    audioFormat = AudioFormat(96_000, 24, 2, AudioCodec.FLAC, isLossless = true),
    fileSizeBytes = 110_000_000L,
    dateAdded = 0L,
)

@Preview(showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun EditorialTrackRowPreview() {
    AudiophileMusicPlayerTheme {
        Column(modifier = Modifier.padding(8.dp)) {
            EditorialTrackRow(track = previewTrack, isCurrentlyPlaying = true, onClick = {})
            EditorialTrackRow(
                track = previewTrack.copy(
                    id = 2L,
                    title = "Harbour Lights",
                    audioFormat = AudioFormat(2_822_400, 1, 2, AudioCodec.DSD_64, isLossless = true),
                ),
                isCurrentlyPlaying = false,
                onClick = {},
            )
            EditorialTrackRow(
                track = previewTrack.copy(
                    id = 3L,
                    title = "Paper Moons",
                    audioFormat = AudioFormat(44_100, 0, 2, AudioCodec.MP3, isLossless = false),
                    fileSizeBytes = 12_500_000L,
                ),
                isCurrentlyPlaying = false,
                onClick = {},
            )
        }
    }
}
