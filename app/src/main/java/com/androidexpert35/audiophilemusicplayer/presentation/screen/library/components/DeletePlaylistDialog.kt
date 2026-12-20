package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.library.PlaylistKind
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.*
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant

/** Confirms permanent removal of a playlist and its entries. */
@Composable
internal fun DeletePlaylistDialog(
    playlistName: String, onDismiss: () -> Unit, onConfirm: () -> Unit,
    albumArtUris: List<String> = emptyList(), count: Int = 0, duration: Long = 0L,
) {
    EditorialPanelSheet(onDismiss, "delete-playlist") { close ->
        DeletePlaylistContent(playlistName, albumArtUris, count, duration, { close {} }, { close(onConfirm) })
    }
}

/** Draws deletion confirmation independently of its hosting window. */
@Composable
internal fun DeletePlaylistContent(name: String, artwork: List<String>, count: Int, duration: Long, onCancel: () -> Unit, onConfirm: () -> Unit) {
    val t = EditorialMenuTokens
    Column(Modifier.fillMaxWidth().padding(t.PlaylistInset)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(t.OptionHeaderGap)) {
            PlaylistArtwork(PlaylistKind.STANDARD, artwork, Modifier.size(t.PlaylistCover).testTag("editorial-playlist-artwork"), RoundedCornerShape(t.OptionCoverRadius))
            Column {
                Text(name, style = editorialMenuTextStyle(t.ButtonText, t.ButtonLine, FontWeight.SemiBold))
                Text(editorialPlaylistSummary(count, duration), style = editorialMenuTextStyle(t.PlaylistMetaText, t.PlaylistMetaLine), color = AudiophileOnSurfaceVariant)
            }
        }
        Spacer(Modifier.height(t.OptionHeaderGap + t.Stroke * 4))
        Text(stringResource(R.string.playlist_delete_title), Modifier.heightIn(min = t.PlaylistTitleHeight), style = editorialMenuTextStyle(t.PlaylistTitleText, t.PlaylistTitleLine, FontWeight.ExtraBold, t.PlaylistTitleTracking))
        Spacer(Modifier.height(t.OptionHeaderPadding))
        Text(stringResource(R.string.playlist_delete_message, name), Modifier.heightIn(min = t.DeleteMessageHeight), style = editorialMenuTextStyle(t.PlaylistMessageText, t.PlaylistMessageLine), color = AudiophileOnSurfaceVariant)
    }
    EditorialDialogButtons(stringResource(R.string.action_cancel), stringResource(R.string.playlist_delete_action), onCancel, onConfirm,
        modifier = Modifier.padding(horizontal = t.PlaylistButtonInset, vertical = t.DeleteButtonVerticalPadding), danger = true)
}

@Preview(widthDp = 390)
@Composable
private fun DeletePlaylistPreview() {
    AudiophileMusicPlayerTheme {
        EditorialPanelFrame("delete-playlist", Modifier.width(370.dp)) {
            DeletePlaylistContent("Notte in cuffia", emptyList(), 24, 6_720_000L, {}, {})
        }
    }
}
