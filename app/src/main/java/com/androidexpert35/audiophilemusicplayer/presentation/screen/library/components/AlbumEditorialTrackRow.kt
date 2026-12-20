package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.background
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.TrackOptionsMenu
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.EditorialRobotoMono

/**
 * Show a numbered album track, highlighting playback and displaying exceptional file specs.
 *
 * @param track Indexed track.
 * @param trackNumber Display position within the disc.
 * @param isPlaying Whether the track is currently loaded.
 * @param showSpec Whether its quality differs from the principal album format.
 * @param onClick Play the track within the album.
 * @param onPlayNext Queue the track next.
 * @param onAddToQueue Append the track.
 * @param onAddToPlaylist Open the playlist picker.
 * @param onGoToArtist Open the artist when appropriate.
 * @param modifier Optional modifier for the track.
 */
@Composable
internal fun AlbumEditorialTrackRow(
    track: Track,
    trackNumber: Int,
    isPlaying: Boolean,
    showSpec: Boolean,
    onClick: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onGoToArtist: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val spec = remember(track, showSpec) {
        if (showSpec) LibraryTrackSpecFormatter.build(track, codecFirst = true).specText else ""
    }
    val duration = remember(track.durationMs) { formatTrackDuration(track.durationMs) }
    val muted = Color(0xFF9EA7B8)
    Row(
        modifier = modifier.fillMaxWidth().height(LibraryEditorialTokens.AlbumTrackRowHeight)
            .clip(RoundedCornerShape(LibraryEditorialTokens.TrackRowCorner))
            .background(if (isPlaying) primary.copy(alpha = LibraryEditorialTokens.PlayingRowAlpha) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(
                start = LibraryEditorialTokens.AlbumTrackRowStartPadding,
                end = LibraryEditorialTokens.AlbumTrackRowEndPadding,
            ),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(22.dp), contentAlignment = Alignment.Center) {
            if (isPlaying) {
                EqualizerBars(modifier = Modifier.size(22.dp, 18.dp), coverOverlay = false)
            } else {
                Text(
                    text = trackNumber.toString(),
                    fontFamily = EditorialRobotoMono,
                    fontSize = 13.sp,
                    color = muted,
                )
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = track.title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isPlaying) primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (spec.isNotEmpty()) {
                Text(
                    text = spec,
                    fontSize = 11.sp,
                    fontFamily = EditorialRobotoMono,
                    color = muted,
                    maxLines = 1,
                )
            }
        }
        Text(
            text = duration,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TrackOptionsMenu(
                    track = track,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onAddToPlaylist = onAddToPlaylist,
            onGoToArtist = onGoToArtist,
            modifier = Modifier.size(32.dp, 44.dp),
            triggerSize = 32.dp,
            triggerHeight = 44.dp,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun AlbumEditorialTrackRowPreview() {
    val track = Track(
        id = 1L, title = "Nocturne in Blue", artistName = "Aria Lenz",
        albumTitle = "Night Sessions", albumId = 7L, durationMs = 312_000L,
        uri = "content://tracks/1", trackNumber = 1, discNumber = 1,
        audioFormat = AudioFormat(96_000, 24, 2, AudioCodec.FLAC, true),
        fileSizeBytes = 110_000_000L, dateAdded = 0L,
    )
    AudiophileMusicPlayerTheme {
        Column {
            AlbumEditorialTrackRow(track, 1, true, false, {}, {}, {}, {}, null)
            AlbumEditorialTrackRow(track, 2, false, true, {}, {}, {}, {}, null)
        }
    }
}
