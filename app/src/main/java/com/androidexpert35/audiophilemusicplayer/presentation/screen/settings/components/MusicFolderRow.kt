package com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.library.MusicFolder
import com.androidexpert35.audiophilemusicplayer.domain.model.library.MusicFolderStatus
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/**
 * Single granted folder entry showing its path, its storage volume, and a remove control.
 *
 * A folder that cannot be scanned right now also shows why and how to fix it: a folder on
 * storage that is not mounted offers Retry (rescan once the card or drive is back), and a
 * folder whose grant was lost offers Select again (re-pick it in the system chooser).
 *
 * @param folder Folder to render.
 * @param onRemove Invoked when the user drops this folder from the scan scope.
 * @param onRetry Invoked to rescan after an unavailable volume returns.
 * @param onSelectAgain Invoked to re-pick a folder whose access was lost.
 * @param modifier Optional [Modifier] for the root row.
 */
@Composable
fun MusicFolderRow(
    folder: MusicFolder,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit = {},
    onSelectAgain: () -> Unit = {},
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp,
        shadowElevation = 4.dp,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Folder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        // A whole-volume grant has no path of its own; its volume name is the label.
                        text = folder.displayPath.ifBlank { folder.storageLabel },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = folder.storageLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.cd_remove_music_folder),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            MusicFolderStatusActions(folder.status, onRetry = onRetry, onSelectAgain = onSelectAgain)
        }
    }
}

@Preview(name = "Light — folder row", showBackground = true)
@Preview(
    name = "Dark — folder row",
    showBackground = true,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun MusicFolderRowPreview() {
    AudiophileMusicPlayerTheme {
        MusicFolderRow(
            folder = MusicFolder(
                id = "tree/primary:Music",
                displayPath = "Music",
                storageLabel = "Internal shared storage",
            ),
            onRemove = {},
        )
    }
}

/**
 * Status line and repair action for a folder that cannot be scanned right now; renders
 * nothing for an available folder.
 */
@Composable
private fun MusicFolderStatusActions(
    status: MusicFolderStatus,
    onRetry: () -> Unit,
    onSelectAgain: () -> Unit,
) {
    val (message, actionLabel, action) = when (status) {
        MusicFolderStatus.AVAILABLE -> return
        MusicFolderStatus.STORAGE_UNAVAILABLE -> Triple(
            R.string.settings_music_folder_status_unavailable,
            R.string.settings_music_folder_retry_action,
            onRetry,
        )
        MusicFolderStatus.NEEDS_REAUTHORIZATION -> Triple(
            R.string.settings_music_folder_status_reauthorize,
            R.string.settings_music_folder_select_again_action,
            onSelectAgain,
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(message),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = action) {
            Text(text = stringResource(actionLabel))
        }
    }
}

@Preview(name = "Folder needing re-selection", showBackground = true)
@Composable
private fun MusicFolderRowReauthorizePreview() {
    AudiophileMusicPlayerTheme {
        MusicFolderRow(
            folder = MusicFolder(
                id = "tree/1234-5678:Music",
                displayPath = "Music",
                storageLabel = "SD card",
                status = MusicFolderStatus.NEEDS_REAUTHORIZATION,
            ),
            onRemove = {},
        )
    }
}
