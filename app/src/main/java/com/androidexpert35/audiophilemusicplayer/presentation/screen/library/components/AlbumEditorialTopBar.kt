package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.TrackOptionsMenu
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.liquidglass.glassCapsule
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/**
 * Keep album navigation and queue actions reachable above the artwork and scrolling list.
 *
 * @param title Album title, revealed when the hero collapses.
 * @param collapseFraction Draw-phase alpha for the collapsed title and bar.
 * @param onBack Navigate to the previous destination.
 * @param onPlayNext Insert the album next.
 * @param onAddToQueue Append the album.
 * @param onAddToPlaylist Open the playlist picker.
 * @param modifier Optional modifier for the bar.
 * @param albumTracks Tracks of [album], handed to the options menu for the album quality check.
 */
@Composable
internal fun AlbumEditorialTopBar(
    title: String,
    collapseFraction: () -> Float,
    onBack: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    modifier: Modifier = Modifier,
    album: com.androidexpert35.audiophilemusicplayer.domain.model.track.Album? = null,
    albumDurationMs: Long = 0L,
    albumTracks: List<com.androidexpert35.audiophilemusicplayer.domain.model.track.Track> = emptyList(),
) {
    val accent = MaterialTheme.colorScheme.onSurface
    Row(
        modifier = modifier.fillMaxWidth().height(56.dp)
            .drawBehind { drawRect(AudiophileBlack, alpha = collapseFraction() * 0.94f) }
            .padding(horizontal = LibraryEditorialTokens.PagePadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(44.dp).glassCapsule(accent)
                .clickable(role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.cd_navigate_back),
                tint = accent,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = title,
            color = accent,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                .graphicsLayer { alpha = collapseFraction() },
        )
        TrackOptionsMenu(
            album = album, albumDurationMs = albumDurationMs, title = title, albumTracks = albumTracks,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onAddToPlaylist = onAddToPlaylist,
            iconTint = accent,
            modifier = Modifier.size(44.dp).glassCapsule(accent),
            triggerSize = 44.dp,
            triggerDescription = stringResource(R.string.album_detail_more_options_content_description),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun AlbumEditorialTopBarPreview() {
    AudiophileMusicPlayerTheme {
        AlbumEditorialTopBar("Night Sessions", { 1f }, {}, {}, {}, {})
    }
}
