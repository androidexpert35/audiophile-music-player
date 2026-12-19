package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.PlaylistUiModel

private const val MILLIS_PER_MINUTE = 60_000L
private const val MINUTES_PER_HOUR = 60L

/**
 * Editorial playlist row: 52 dp 2×2 artwork mosaic (or the favourites heart), the name,
 * and "N brani · durata". Used by the Panoramica "Le tue playlist" section and the
 * Playlist tab.
 *
 * @param playlist Presentation-ready playlist summary.
 * @param onClick Opens the playlist.
 * @param modifier Optional [Modifier] for the row.
 */
@Composable
internal fun EditorialPlaylistRow(
    playlist: PlaylistUiModel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val count = pluralStringResource(R.plurals.playlist_track_count, playlist.trackCount, playlist.trackCount)
    val summary = if (playlist.totalDurationMs > 0L) {
        stringResource(R.string.library_playlist_summary, count, formatPlaylistDuration(playlist.totalDurationMs))
    } else {
        count
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = LibraryEditorialTokens.PlaylistRowHeight)
            .clip(RoundedCornerShape(LibraryEditorialTokens.TrackRowCorner))
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LibraryEditorialTokens.PlaylistRowGap),
    ) {
        PlaylistArtwork(
            kind = playlist.kind,
            albumArtUris = playlist.albumArtUris,
            shape = RoundedCornerShape(LibraryEditorialTokens.PlaylistMosaicCorner),
            modifier = Modifier.size(LibraryEditorialTokens.PlaylistMosaicSize),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = playlist.name,
                fontSize = LibraryEditorialTokens.TrackTitleSize,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = summary,
                fontSize = LibraryEditorialTokens.TrackSubtitleSize,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Formats a playlist length as "3 h 18 min", or "42 min" under an hour. */
@Composable
private fun formatPlaylistDuration(durationMs: Long): String {
    val totalMinutes = (durationMs / MILLIS_PER_MINUTE).coerceAtLeast(1L)
    val hours = totalMinutes / MINUTES_PER_HOUR
    val minutes = totalMinutes % MINUTES_PER_HOUR
    return if (hours > 0L) {
        stringResource(R.string.library_duration_hours_minutes, hours.toInt(), minutes.toInt())
    } else {
        stringResource(R.string.library_duration_minutes, minutes.toInt())
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun EditorialPlaylistRowPreview() {
    AudiophileMusicPlayerTheme {
        EditorialPlaylistRow(
            playlist = PlaylistUiModel(
                id = "notti.m3u",
                name = "Notti Hi-Res",
                trackCount = 42,
                albumArtUris = emptyList(),
                totalDurationMs = 11_880_000L,
            ),
            onClick = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}
