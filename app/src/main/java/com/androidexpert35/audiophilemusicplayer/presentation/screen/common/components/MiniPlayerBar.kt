package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import android.content.ContentUris
import android.provider.MediaStore
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryTrackSpecFormatter
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerQualityTag
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimary
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileTertiary
import com.androidexpert35.audiophilemusicplayer.presentation.theme.EditorialRoboto
import com.androidexpert35.audiophilemusicplayer.presentation.theme.HiResGold

/**
 * Shows the loaded track and transport controls inside the Editorial floating panel.
 *
 * @param track Indexed track displayed in the row.
 * @param playbackRequested Whether playback is requested, including while buffering.
 * @param onPlayPauseClick Toggles playback.
 * @param onSkipNextClick Advances to the next track.
 * @param onMiniPlayerClick Opens the full player.
 * @param modifier Modifier for the row.
 * @param coverModifier Goes first on the cover, which travels to the full player.
 */
@Composable
fun MiniPlayerBar(
    track: Track,
    playbackRequested: Boolean,
    onPlayPauseClick: () -> Unit,
    onSkipNextClick: () -> Unit,
    onMiniPlayerClick: () -> Unit,
    modifier: Modifier = Modifier,
    coverModifier: Modifier = Modifier,
) {
    val tokens = ShellEditorialTokens
    val context = LocalContext.current
    val artUri = remember(track.artUri, track.albumId) {
        track.artUri?.takeIf { it.isNotBlank() } ?: ContentUris.withAppendedId(
            MediaStore.Audio.Albums.EXTERNAL_CONTENT_URI, track.albumId
        )
    }
    val imageRequest = remember(context, artUri) {
        ImageRequest.Builder(context).data(artUri).crossfade(200).build()
    }
    val spec = remember(track) { LibraryTrackSpecFormatter.build(track, includePcmCodec = false) }
    val textStyle = TextStyle(
        fontFamily = EditorialRoboto,
        letterSpacing = 0.sp,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )
    val subtitleStyle = textStyle.copy(fontSize = tokens.SubtitleSize, lineHeight = tokens.SubtitleLineHeight)
    Row(
        modifier.fillMaxWidth().height(tokens.MiniHeight)
            .clickable(onClick = onMiniPlayerClick)
            .padding(horizontal = tokens.MiniPadding),
        horizontalArrangement = Arrangement.spacedBy(tokens.MiniGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = imageRequest,
            contentDescription = stringResource(R.string.cd_album_art, track.albumTitle),
            contentScale = ContentScale.Crop,
            modifier = coverModifier.size(tokens.Cover).clip(RoundedCornerShape(tokens.CoverCorner)),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(tokens.SubtitleGap)) {
            Text(
                track.title, color = AudiophileOnSurface,
                style = textStyle.copy(fontSize = tokens.TitleSize, lineHeight = tokens.TitleLineHeight, fontWeight = FontWeight.SemiBold),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                val tag = spec.tag
                if (tag != null) {
                    val label = when (tag) {
                        PlayerQualityTag.HiRes -> stringResource(R.string.player_hires_tag)
                        is PlayerQualityTag.Dsd -> tag.rateLabel
                    }
                    Text(
                        label, color = if (tag == PlayerQualityTag.HiRes) HiResGold else AudiophileTertiary,
                        style = subtitleStyle.copy(fontSize = tokens.TagSize, fontWeight = FontWeight.Bold, letterSpacing = tokens.TagTracking),
                        maxLines = 1,
                    )
                    Spacer(Modifier.width(tokens.TagGap))
                }
                Text(
                    track.artistName, color = AudiophileOnSurfaceVariant, style = subtitleStyle,
                    modifier = Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (spec.specText.isNotBlank()) {
                    Text(" · ${spec.specText}", color = AudiophileOnSurfaceVariant, style = subtitleStyle, maxLines = 1)
                }
            }
        }
        Box(
            Modifier.size(tokens.TransportSize).background(AudiophilePrimary, CircleShape)
                .clickable(role = Role.Button, onClick = rememberThrottledClick(onClick = onPlayPauseClick)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(if (playbackRequested) R.drawable.ic_mini_pause else R.drawable.ic_mini_play),
                stringResource(if (playbackRequested) R.string.cd_pause else R.string.cd_play),
                Modifier.size(tokens.PlayIcon), tint = tokens.PlayInk,
            )
        }
        Box(
            Modifier.size(tokens.TransportSize)
                .clickable(role = Role.Button, onClick = rememberThrottledClick(onClick = onSkipNextClick)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_mini_next), stringResource(R.string.cd_skip_next),
                Modifier.size(tokens.NextIcon), tint = AudiophileOnSurface,
            )
        }
    }
}
