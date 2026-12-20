package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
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
 * Offers artist playback and the current session's follow toggle.
 *
 * @param isFollowed Current follow state.
 * @param onPlay Starts the artist queue.
 * @param onShuffle Shuffles the artist queue.
 * @param onFollow Toggles the follow state.
 * @param modifier Optional modifier for the row.
 */
@Composable
internal fun ArtistEditorialActions(
    isFollowed: Boolean,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onFollow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = LibraryEditorialTokens.PagePadding),
        horizontalArrangement = Arrangement.spacedBy(LibraryEditorialTokens.PillGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PillButton(
            text = stringResource(R.string.artist_description_play_label),
            onClick = onPlay,
            style = PillButtonStyle.PRIMARY,
            leadingIcon = Icons.Rounded.PlayArrow,
        )
        PillButton(
            text = stringResource(R.string.artist_description_shuffle_label),
            onClick = onShuffle,
            style = PillButtonStyle.OUTLINED,
            leadingIcon = Icons.Rounded.Shuffle,
        )
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier.size(LibraryEditorialTokens.PillHeight)
                .clickable(role = Role.Button, onClick = onFollow),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isFollowed) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = stringResource(
                    if (isFollowed) R.string.artist_editorial_unfollow
                    else R.string.artist_editorial_follow
                ),
                tint = if (isFollowed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Preview(widthDp = 390, showBackground = true)
@Composable
private fun ArtistEditorialActionsPreview() {
    AudiophileMusicPlayerTheme { ArtistEditorialActions(false, {}, {}, {}) }
}
