package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.foundation.clickable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/**
 * Present the main album playback actions beside its favorite toggle.
 *
 * @param isLiked Whether all tracks are in favorites.
 * @param onPlay Starts the album in disc/track order.
 * @param onShuffle Starts the album in shuffled order.
 * @param onLike Toggles the album's favorite state.
 * @param modifier Optional modifier for the actions.
 */
@Composable
internal fun AlbumEditorialActions(
    isLiked: Boolean,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onLike: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = LibraryEditorialTokens.PagePadding),
        horizontalArrangement = Arrangement.spacedBy(LibraryEditorialTokens.PillGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PillButton(
            text = stringResource(R.string.library_play_all),
            onClick = onPlay,
            style = PillButtonStyle.PRIMARY,
            leadingIcon = Icons.Rounded.PlayArrow,
        )
        PillButton(
            text = stringResource(R.string.library_shuffle),
            onClick = onShuffle,
            style = PillButtonStyle.OUTLINED,
            leadingIcon = Icons.Rounded.Shuffle,
        )
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier.size(44.dp).clickable(role = Role.Button, onClick = onLike),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = stringResource(
                    if (isLiked) R.string.album_editorial_unlike else R.string.album_editorial_like
                ),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun AlbumEditorialActionsPreview() {
    AudiophileMusicPlayerTheme {
        AlbumEditorialActions(true, {}, {}, {})
    }
}
