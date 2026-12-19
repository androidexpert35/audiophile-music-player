package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/**
 * Now-playing title, artist and like button, drawn straight on the blurred backdrop.
 *
 * The title (22 sp bold) scrolls with a marquee when it does not fit, as before the
 * redesign; the artist line (14 sp) ellipsizes. The album moved to [PlayerHeader].
 * The heart has no container: filled `primary` when liked, outlined `onSurfaceVariant`
 * otherwise.
 *
 * @param title Track title.
 * @param artist Artist credit of the track.
 * @param isFavorite Whether the track is liked.
 * @param onLikeClick Callback toggling the like state.
 * @param modifier Optional [Modifier] applied to the root row.
 */
@Composable
internal fun TrackInfoRow(
    title: String,
    artist: String,
    isFavorite: Boolean,
    onLikeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PlayerLayoutTokens.TitleLikeGap - PlayerLayoutTokens.TouchSlack)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(PlayerLayoutTokens.ArtistTop)
        ) {
            Text(
                text = title,
                style = TextStyle(
                    fontWeight = FontWeight.Bold,
                    fontSize = PlayerLayoutTokens.TitleSize,
                    lineHeight = PlayerLayoutTokens.TitleLineHeight,
                    letterSpacing = PlayerLayoutTokens.TitleLetterSpacing
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .fillMaxWidth()
                    .basicMarquee()
            )
            Text(
                text = artist,
                style = TextStyle(
                    fontWeight = FontWeight.Normal,
                    fontSize = PlayerLayoutTokens.ArtistSize,
                    lineHeight = PlayerLayoutTokens.ArtistLineHeight,
                    letterSpacing = 0.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }

        PlayerIconButton(
            onClick = onLikeClick,
            contentDescription = stringResource(
                if (isFavorite) R.string.cd_unlike_track else R.string.cd_like_track
            )
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = null,
                tint = if (isFavorite) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(PlayerLayoutTokens.LikeIcon)
            )
        }
    }
}

@Preview(name = "Track info — liked", showBackground = true, backgroundColor = 0xFF090B10, widthDp = 390)
@Composable
private fun TrackInfoRowPreview() {
    AudiophileMusicPlayerTheme {
        TrackInfoRow(
            title = "Nocturne in Blue",
            artist = "Aria Lenz",
            isFavorite = true,
            onLikeClick = {}
        )
    }
}
