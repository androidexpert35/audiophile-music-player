package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.library.PlaylistKind
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Album
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.*
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.PlaylistUiModel
import com.androidexpert35.audiophilemusicplayer.presentation.theme.*

/** Lets a listener select or create a destination playlist for the pending source. */
@Composable
fun PlaylistPickerDialog(
    playlists: List<PlaylistUiModel>, onDismiss: () -> Unit, onPlaylistSelected: (String) -> Unit,
    track: Track? = null, album: Album? = null, onCreate: () -> Unit = {},
    retry: Int = 0,
) {
    key(retry) {
        var selected by remember { mutableStateOf<String?>(null) }
        EditorialContentSheet(
            onDismiss, "playlist-picker",
            artwork = album?.artUri ?: track?.let { rememberTrackArtworkData(it) },
            dismissOnAction = false,
        ) { close ->
            PlaylistPickerContent(playlists, track, album, selected, { close(onDismiss) }, { close(onCreate) }) { id ->
                if (selected == null && close { onPlaylistSelected(id) }) selected = id
            }
        }
    }
}

/** Excludes the reserved favorites collection from user-selectable playlist destinations. */
internal fun List<PlaylistUiModel>.selectablePlaylistDestinations(): List<PlaylistUiModel> =
    filter { it.kind != PlaylistKind.FAVORITES }

/** Provides the shared count and duration copy for playlist summaries. */
@Composable
internal fun editorialPlaylistSummary(count: Int, duration: Long): String {
    val label = pluralStringResource(R.plurals.playlist_track_count, count, count)
    if (duration <= 0L) return label
    val minutes = (duration / 60_000L).coerceAtLeast(1)
    val time = if (minutes >= 60) stringResource(R.string.library_duration_hours_minutes, (minutes / 60).toInt(), (minutes % 60).toInt())
    else stringResource(R.string.library_duration_minutes, minutes.toInt())
    return stringResource(R.string.library_playlist_summary, label, time)
}

/** Presents the source and destination list independently of its hosting window. */
@Composable
internal fun PlaylistPickerContent(playlists: List<PlaylistUiModel>, track: Track?, album: Album?,
    selected: String?, onDismiss: () -> Unit, onCreate: () -> Unit, onSelected: (String) -> Unit) {
    val t = EditorialMenuTokens
    val destinations = remember(playlists) { playlists.selectablePlaylistDestinations() }
    LazyColumn(Modifier.fillMaxWidth().heightIn(min = t.PlaylistPickerHeight)) {
        item("header") {
            Column {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.playlist_picker_title), Modifier.weight(1f), style = editorialMenuTextStyle(t.PlaylistTitleText, t.PlaylistTitleLine, FontWeight.ExtraBold, t.PickerTitleTracking))
        EditorialCircleButton(EditorialMenuIcons.Close, stringResource(R.string.cd_close_playlist_picker), onDismiss)
    }
    Spacer(Modifier.height(t.OptionHeaderGap))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        val shape = RoundedCornerShape(t.OptionHeaderPadding)
        if (album != null) ArtistAlbumArtwork(album, Modifier.size(t.PlaylistSourceCover).clip(shape).testTag("editorial-cover:${album.title}"))
        else if (track != null) TrackAlbumArtwork(track, shape, Modifier.size(t.PlaylistSourceCover).testTag("editorial-cover:${track.albumTitle}"))
        Spacer(Modifier.width(t.OptionHeaderPadding))
        Text(buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(album?.title ?: track?.title.orEmpty()) }
            withStyle(SpanStyle(color = AudiophileOnSurfaceVariant)) { append(" · " + (album?.artistName ?: track?.artistName.orEmpty())) }
        }, style = editorialMenuTextStyle(t.OptionSmallText, t.OptionSmallLine), maxLines = 1, overflow = TextOverflow.Ellipsis)

    }
    Spacer(Modifier.height(t.PlaylistSourceGap))
    HorizontalDivider(color = t.Hairline, thickness = t.Stroke)
    Row(Modifier.fillMaxWidth().heightIn(min = t.PlaylistNewRow).clickable(enabled = selected == null, role = Role.Button, onClick = onCreate),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(t.OptionHeaderGap)) {
        Box(Modifier.size(t.PlaylistCover).clip(RoundedCornerShape(t.OptionCoverRadius)).background(t.PlaylistNewTileFill),
            contentAlignment = Alignment.Center) { Icon(EditorialMenuIcons.Plus, null, tint = AudiophilePrimary, modifier = Modifier.size(t.OptionIcon)) }
        Text(stringResource(R.string.cd_new_playlist), style = editorialMenuTextStyle(t.PlaylistRowText, t.PlaylistRowLine, FontWeight.SemiBold), color = AudiophilePrimary)
    }
            }
        }
        items(destinations, key = { "playlist-${it.id}" }) { playlist ->
        Row(Modifier.fillMaxWidth().heightIn(min = t.PlaylistRow).testTag("editorial-destination:${playlist.name}").clickable(enabled = selected == null, role = Role.Button) { onSelected(playlist.id) },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(t.OptionHeaderGap)) {
            PlaylistArtwork(playlist.kind, playlist.albumArtUris, Modifier.size(t.PlaylistCover).testTag("editorial-playlist-artwork"), RoundedCornerShape(t.OptionCoverRadius))
            Column(Modifier.weight(1f)) {
                Text(playlist.name, style = editorialMenuTextStyle(t.PlaylistRowText, t.PlaylistRowLine, FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(editorialPlaylistSummary(playlist.trackCount, playlist.totalDurationMs), style = editorialMenuTextStyle(t.PlaylistMetaText, t.PlaylistMetaLine), color = AudiophileOnSurfaceVariant)
            }
            val checked = selected == playlist.id
            Box(Modifier.size(t.PlaylistAddCircle).clip(CircleShape).border(t.Stroke, t.CircleOutline, CircleShape)
                .background(if (checked) AudiophilePrimary else androidx.compose.ui.graphics.Color.Transparent), contentAlignment = Alignment.Center) {
                Icon(if (checked) EditorialMenuIcons.Check else EditorialMenuIcons.Plus, null, tint = if (checked) AudiophileBlack else AudiophileOnSurfaceVariant)
            }
        }
    }
        if (destinations.isEmpty()) item("empty") {
            Text(stringResource(R.string.playlist_picker_empty), style = editorialMenuTextStyle(t.PlaylistMessageText, t.PlaylistMessageLine), color = AudiophileOnSurfaceVariant)
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun PlaylistPickerPreview() {
    AudiophileMusicPlayerTheme {
        EditorialContentFrame("playlist-picker") {
            PlaylistPickerContent(
                listOf(PlaylistUiModel("night", "Notte in cuffia", 24, emptyList(), totalDurationMs = 6_720_000L)),
                null, Album(1L, "Night Sessions", "Aria Lenz", null, trackCount = 9, year = 2024),
                null, {}, {}, {})
        }
    }
}
