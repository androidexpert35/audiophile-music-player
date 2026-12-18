package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.R

/** Shows the current track title and artist with favorite and destination actions.
 *
 * @param title Current track title.
 * @param supportingText Artist or album context shown below the title.
 * @param isFavorite Whether the current track is liked.
 * @param onLikeClick Toggles the favorite state.
 * @param onDestinationClick Opens the track destination.
 * @param isDestinationEnabled Whether the destination action is available.
 * @param modifier Modifier applied to the metadata row.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TrackInfoRow(
    title: String,
    supportingText: String,
    isFavorite: Boolean,
    onLikeClick: () -> Unit,
    onDestinationClick: () -> Unit,
    isDestinationEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 19.sp, fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = Modifier.fillMaxWidth().basicMarquee()
            )
            Text(
                supportingText,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 17.sp),
                color = Color.White.copy(alpha = 0.68f),
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = Modifier.fillMaxWidth().basicMarquee()
            )
        }
        IconButton(onClick = onLikeClick, modifier = Modifier.size(48.dp).clip(CircleShape)) {
            Box(
                modifier = Modifier.size(30.dp).clip(CircleShape)
                    .then(if (isFavorite) Modifier.background(Color(0xFFFFF8E8)) else Modifier),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = stringResource(R.string.cd_toggle_favorite),
                    tint = if (isFavorite) Color(0xFF3B3226) else Color.White,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        IconButton(onClick = onDestinationClick, enabled = isDestinationEnabled, modifier = Modifier.size(48.dp)) {
            Box(
                modifier = Modifier.size(30.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.MoreHoriz, contentDescription = stringResource(R.string.cd_open_track_destinations), tint = Color.White, modifier = Modifier.size(24.dp))
            }
        }
    }
}
