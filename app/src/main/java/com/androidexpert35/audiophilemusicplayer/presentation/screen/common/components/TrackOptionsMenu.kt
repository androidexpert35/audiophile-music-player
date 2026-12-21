package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEligibility
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.presentation.screen.quality.QualityCheckSheetHost
import com.androidexpert35.audiophilemusicplayer.presentation.screen.quality.QualityMenuRowStyle
import com.androidexpert35.audiophilemusicplayer.presentation.screen.quality.rememberQualityAlbumMenuRowStyle
import com.androidexpert35.audiophilemusicplayer.presentation.screen.quality.rememberQualityMenuRowStyle
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityTarget
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Album
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.*
import com.androidexpert35.audiophilemusicplayer.presentation.theme.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.androidexpert35.audiophilemusicplayer.R

/**
 * Presents the shared track actions used across library, album, and playlist rows.
 *
 * Null callbacks omit actions that do not belong to the current context. In
 * particular, playlist detail rows pass no playlist callback because the listener is
 * already inside the destination playlist, and album/artist detail rows omit the
 * destination that matches the screen already on display to avoid a redundant nav.
 *
 * @param onPlayNext Inserts the track immediately after the active queue item.
 * @param onAddToQueue Appends the track to the end of the active queue.
 * @param onAddToPlaylist Opens the playlist destination selector when supported.
 * @param onGoToAlbum Navigates to the track's album, or `null` when unavailable or redundant.
 * @param onGoToArtist Navigates to the track's artist, or `null` when unavailable or redundant.
 * @param iconTint Optional explicit tint for the three-dots trigger icon.
 * @param modifier Optional modifier for the menu anchor.
 * @param onToggleLike Callback adding or removing the track from the liked songs, or `null` to hide it.
 * @param triggerSize Width of the overflow button.
 * @param triggerHeight Height of the overflow button.
 * @param triggerDescription Accessibility label for a context-specific menu.
 * @param isLiked Whether the track is liked; picks the like or unlike label.
 * @param track Indexed source song, when opening song actions.
 * @param album Indexed album, when opening collection actions.
 * @param albumDurationMs Sum of the album's indexed song durations.
 * @param title Fallback source title while album data is loading.
 * @param albumTracks Tracks of [album], so the album's quality check can analyse them; only the
 *   album screen fills it. The quality row shows only when at least one of them is verifiable.
 */
@Composable
internal fun TrackOptionsMenu(
    onPlayNext: (() -> Unit)?,
    onAddToQueue: (() -> Unit)?,
    onAddToPlaylist: (() -> Unit)?,
    onGoToAlbum: (() -> Unit)? = null,
    onGoToArtist: (() -> Unit)? = null,
    iconTint: Color? = null,
    modifier: Modifier = Modifier,
    onToggleLike: (() -> Unit)? = null,
    isLiked: Boolean = false,
    triggerSize: Dp = 36.dp,
    triggerHeight: Dp = triggerSize,
    triggerDescription: String? = null,
    track: Track? = null,
    album: Album? = null,
    albumDurationMs: Long = 0L,
    title: String = "",
    albumTracks: List<Track> = emptyList(),
) {
    if (onPlayNext == null && onAddToQueue == null && onAddToPlaylist == null &&
        onGoToAlbum == null && onGoToArtist == null && onToggleLike == null
    ) {
        return
    }

    var isVisible by remember { mutableStateOf(false) }
    var qualityTarget by remember { mutableStateOf<QualityTarget?>(null) }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        IconButton(
            onClick = { isVisible = true },
            modifier = Modifier.size(width = triggerSize, height = triggerHeight)
        ) {
            Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = triggerDescription ?: stringResource(R.string.cd_track_more_options),
                tint = iconTint ?: MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
        if (isVisible) {
            EditorialPanelSheet({ isVisible = false }, if (track != null) "track-options" else "album-options") { close ->
                // Hidden, never disabled, for a file the check cannot read (DSD, lossy).
                val verifiable = track?.takeIf { QualityEligibility.isVerifiable(it) }
                val verifiableAlbum = album?.takeIf { track == null && albumTracks.any { source -> QualityEligibility.isVerifiable(source) } }
                TrackOptionsContent(track, album, albumDurationMs, title, isLiked, onToggleLike,
                    onPlayNext?.let { { close(it) } }, onAddToQueue?.let { { close(it) } },
                    onAddToPlaylist?.let { { close(it) } }, onGoToAlbum?.let { { close(it) } },
                    onGoToArtist?.let { { close(it) } },
                    qualityRow = verifiable?.let { rememberQualityMenuRowStyle(it) }
                        ?: verifiableAlbum?.let { rememberQualityAlbumMenuRowStyle(albumTracks) },
                    onQualityCheck = verifiable?.let { source -> { close { qualityTarget = QualityTarget.OfTrack(source) } } }
                        ?: verifiableAlbum?.let { source -> { close { qualityTarget = QualityTarget.OfAlbum(source.title, source.artistName, albumTracks) } } })
            }
        }
        // The panel has finished its own close animation before the sheet opens.
        qualityTarget?.let { source -> QualityCheckSheetHost(source) { qualityTarget = null } }
    }
}

/** Draws the selected source and available actions independently of its hosting window. */
@Composable
internal fun TrackOptionsContent(
    track: Track?, album: Album?, albumDurationMs: Long, title: String, isLiked: Boolean,
    onToggleLike: (() -> Unit)?, onPlayNext: (() -> Unit)?, onAddToQueue: (() -> Unit)?,
    onAddToPlaylist: (() -> Unit)?, onGoToAlbum: (() -> Unit)?, onGoToArtist: (() -> Unit)?,
    qualityRow: QualityMenuRowStyle? = null, onQualityCheck: (() -> Unit)? = null,
) {
    val t = EditorialMenuTokens
    Row(Modifier.fillMaxWidth().padding(t.OptionHeaderPadding), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.OptionHeaderGap)) {
        val shape = RoundedCornerShape(t.OptionCoverRadius)
        if (track != null) TrackAlbumArtwork(track, shape, Modifier.size(t.OptionCover).testTag("editorial-cover:${track.albumTitle}"))
        else if (album != null) ArtistAlbumArtwork(album, Modifier.size(t.OptionCover).clip(shape).testTag("editorial-cover:${album.title}"))
        Column(Modifier.weight(1f)) {
            Text(track?.title ?: album?.title ?: title, style = editorialMenuTextStyle(t.OptionTitleText, t.OptionTitleLine, FontWeight.ExtraBold, t.OptionTitleTrack), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track?.artistName ?: album?.artistName.orEmpty(), style = editorialMenuTextStyle(t.OptionSmallText, t.OptionSmallLine), color = AudiophileOnSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (track != null) {
                val spec = LibraryTrackSpecFormatter.build(track)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(t.OptionSmallGap)) {
                    spec.tag?.let { QualityBadge(it) }
                    Text(spec.specText, style = editorialMenuTextStyle(t.OptionSpecText, t.OptionSpecLine, mono = true), color = AudiophileOnSurfaceVariant)
                }
            } else if (album != null) {
                val count = pluralStringResource(R.plurals.library_track_count, album.trackCount, album.trackCount)
                val duration = stringResource(R.string.format_duration_minutes_short, albumDurationMs / 60_000L)
                Text(stringResource(R.string.library_playlist_summary, count, duration), style = editorialMenuTextStyle(t.PlaylistMetaText, t.PlaylistMetaLine), color = AudiophileOnSurfaceVariant)
            }
        }
        onToggleLike?.let {
            IconButton(onClick = it, modifier = Modifier.size(t.ButtonHeight)) {
                Icon(if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    stringResource(if (isLiked) R.string.track_unlike_action else R.string.track_like_action),
                    tint = if (isLiked) AudiophilePrimary else AudiophileOnSurfaceVariant)
            }
        }
    }
    Spacer(Modifier.height(if (track != null) t.OptionTrackGap else t.OptionSmallGap))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(t.OptionHeaderPadding)) {
        listOf(
            Triple(EditorialMenuIcons.Next, R.string.editorial_play_next to R.string.track_play_next_action, onPlayNext),
            Triple(EditorialMenuIcons.Queue, R.string.editorial_queue to R.string.track_add_to_queue_action, onAddToQueue),
            Triple(EditorialMenuIcons.Playlist, R.string.editorial_playlist to R.string.playlist_add_track_action, onAddToPlaylist),
        ).forEach { (icon, labels, action) ->
            if (action != null) {
                val description = stringResource(labels.second)
                Column(Modifier.weight(1f).heightIn(min = t.OptionTileHeight).clip(RoundedCornerShape(t.PopoverCorner))
                    .background(t.OptionTileFill).clickable(role = Role.Button, onClick = action)
                    .semantics { contentDescription = description },
                    verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(icon, null, tint = AudiophilePrimary, modifier = Modifier.size(t.OptionIcon))
                    Spacer(Modifier.height(t.OptionSmallGap))
                    Text(stringResource(labels.first), style = editorialMenuTextStyle(t.OptionSmallText, t.OptionSmallLine, FontWeight.SemiBold))
                }
            }
        }
    }
    val hasQuality = qualityRow != null && onQualityCheck != null
    if (onGoToAlbum != null || onGoToArtist != null || hasQuality) Spacer(Modifier.height(t.OptionSmallGap))
    onGoToAlbum?.let { OptionNavigationRow(EditorialMenuIcons.Album, stringResource(R.string.track_go_to_album_action), track?.albumTitle.orEmpty(), it) }
    if (onGoToAlbum != null && onGoToArtist != null) Spacer(Modifier.height(t.OptionNavGap))
    onGoToArtist?.let { OptionNavigationRow(EditorialMenuIcons.Person, stringResource(R.string.track_go_to_artist_action), track?.artistName.orEmpty(), it) }
    if (qualityRow != null && onQualityCheck != null) {
        if (onGoToAlbum != null || onGoToArtist != null) Spacer(Modifier.height(t.OptionNavGap))
        OptionNavigationRow(EditorialMenuIcons.Spectrum, stringResource(R.string.quality_check_action), qualityRow.subtitle, onQualityCheck,
            valueColor = qualityRow.color, valueWeight = qualityRow.weight, valueMaxLines = 2)
    }
}

/** One navigation row of the options panel; [valueColor] and [valueWeight] style its second line. */
@Composable
internal fun OptionNavigationRow(icon: ImageVector, label: String, value: String, action: () -> Unit,
    valueColor: Color = AudiophileOnSurfaceVariant, valueWeight: FontWeight = FontWeight.Normal,
    valueMaxLines: Int = 1) {
    val t = EditorialMenuTokens
    Row(Modifier.fillMaxWidth().heightIn(min = t.OptionRowHeight).clickable(role = Role.Button, onClick = action)
        .padding(horizontal = t.OptionCoverRadius), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.OptionHeaderGap)) {
        Icon(icon, null, tint = t.MutedIcon, modifier = Modifier.size(t.OptionIcon))
        Column(Modifier.weight(1f)) {
            Text(label, style = editorialMenuTextStyle(t.ButtonText, t.ButtonLine, FontWeight.SemiBold))
            Text(value, style = editorialMenuTextStyle(t.PlaylistMetaText, t.PlaylistMetaLine, valueWeight), color = valueColor, maxLines = valueMaxLines, overflow = TextOverflow.Ellipsis)
        }
        Icon(EditorialMenuIcons.Chev, null, tint = t.MutedIcon, modifier = Modifier.size(t.OptionChev))
    }
}

@Preview(widthDp = 390)
@Composable
private fun TrackOptionsPreview() {
    AudiophileMusicPlayerTheme {
        EditorialPanelFrame("album-options", Modifier.width(370.dp)) {
            TrackOptionsContent(null, Album(1L, "Night Sessions", "Aria Lenz", null, trackCount = 9, year = 2024),
                3_480_000L, "", false, null, {}, {}, {}, null, null)
        }
    }
}
