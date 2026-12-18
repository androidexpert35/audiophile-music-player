package com.androidexpert35.audiophilemusicplayer.presentation.screen.onboarding.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.library.MusicFolder
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/** Readable column width on tablets and landscape; phones use the full width. */
private val ContentMaxWidth = 560.dp

/**
 * Full-screen folder step of onboarding.
 *
 * The explanation and the selected folders share one lazy list, so any number of folders
 * scrolls smoothly, while the primary actions stay pinned at the bottom and never scroll
 * out of reach. The header badge sits inside the list's own padding, so it is never clipped.
 *
 * @param selectedFolders Folders granted so far, in selection order.
 * @param errorMessage Message for a failed grant, or the generic "folder required" prompt
 *   when [showRequiredPrompt] is set; `null` with no prompt shows nothing.
 * @param showRequiredPrompt Whether a previous attempt ended without any folder.
 * @param audioPermissionGranted Hides the optional faster-scanning offer once granted.
 * @param onAddMusicFolder Opens the system folder chooser.
 * @param onContinue Starts indexing the selected folders.
 * @param onRequestPermission Requests the optional audio permission.
 * @param modifier Optional [Modifier] for the root.
 */
@Composable
fun FolderSelectionStep(
    selectedFolders: List<MusicFolder>,
    errorMessage: String?,
    showRequiredPrompt: Boolean,
    audioPermissionGranted: Boolean,
    onAddMusicFolder: () -> Unit,
    onContinue: () -> Unit,
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasSelection = selectedFolders.isNotEmpty()
    val listState = rememberLazyListState()
    // The divider above the action bar only appears while content runs underneath it.
    val showBottomDivider by remember {
        derivedStateOf { listState.canScrollForward }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .widthIn(max = ContentMaxWidth)
                .fillMaxWidth(),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header", contentType = "header") {
                FolderStepHeader(
                    errorText = errorMessage
                        ?: if (showRequiredPrompt) stringResource(R.string.onboarding_folder_required) else null,
                )
            }
            if (hasSelection) {
                item(key = "selected_title", contentType = "section_title") {
                    Text(
                        text = pluralStringResource(
                            R.plurals.onboarding_selected_folders_count,
                            selectedFolders.size,
                            selectedFolders.size,
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                    )
                }
                items(
                    items = selectedFolders,
                    key = { folder -> folder.id },
                    contentType = { "folder" },
                ) { folder ->
                    SelectedFolderItem(folder = folder)
                }
            }
            if (!audioPermissionGranted) {
                item(key = "permission", contentType = "permission") {
                    OptionalPermissionCard(onRequestPermission = onRequestPermission)
                }
            }
        }

        if (showBottomDivider) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        FolderStepActions(
            hasSelection = hasSelection,
            onAddMusicFolder = onAddMusicFolder,
            onContinue = onContinue,
            modifier = Modifier
                .widthIn(max = ContentMaxWidth)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                .padding(horizontal = 24.dp, vertical = 16.dp),
        )
    }
}

/** Badge, title, explanation, picker hint and an optional error line. */
@Composable
private fun FolderStepHeader(errorText: String?) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
            .padding(top = 40.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(80.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.CreateNewFolder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(36.dp),
                )
            }
        }
        Text(
            text = stringResource(R.string.onboarding_folder_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.onboarding_folder_message),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.onboarding_folder_picker_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (errorText != null) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** One granted folder: icon, path (two lines max) and its storage volume. */
@Composable
private fun SelectedFolderItem(folder: MusicFolder) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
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
        }
    }
}

/** The optional "faster scanning" offer, kept at the end of the list so it never competes with the main actions. */
@Composable
private fun OptionalPermissionCard(onRequestPermission: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.onboarding_permission_optional_message),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        TextButton(onClick = onRequestPermission) {
            Text(text = stringResource(R.string.onboarding_permission_optional_action))
        }
    }
}

/** Pinned primary actions: Continue + Add another once a folder exists, otherwise Choose folder. */
@Composable
private fun FolderStepActions(
    hasSelection: Boolean,
    onAddMusicFolder: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        if (hasSelection) {
            Button(onClick = onContinue, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(text = stringResource(R.string.onboarding_continue_action))
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onAddMusicFolder, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(text = stringResource(R.string.onboarding_add_another_folder_action))
            }
        } else {
            Button(onClick = onAddMusicFolder, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(text = stringResource(R.string.onboarding_folder_action))
            }
        }
    }
}

@Preview(name = "Folder step — empty", showBackground = true, backgroundColor = 0xFF000000)
@Preview(
    name = "Folder step — empty (light)",
    showBackground = true,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_NO,
)
@Composable
private fun FolderSelectionStepEmptyPreview() {
    AudiophileMusicPlayerTheme {
        FolderSelectionStep(
            selectedFolders = emptyList(),
            errorMessage = null,
            showRequiredPrompt = false,
            audioPermissionGranted = false,
            onAddMusicFolder = {},
            onContinue = {},
            onRequestPermission = {},
        )
    }
}

@Preview(name = "Folder step — many folders", showBackground = true, backgroundColor = 0xFF000000, heightDp = 800)
@Composable
private fun FolderSelectionStepManyPreview() {
    AudiophileMusicPlayerTheme {
        FolderSelectionStep(
            selectedFolders = List(40) { index ->
                MusicFolder(
                    id = "tree/primary:Music/Album $index",
                    displayPath = "Music/Hi-Res/Artist $index/Album with a rather long title $index",
                    storageLabel = if (index % 2 == 0) "Internal storage" else "SD card",
                )
            },
            errorMessage = null,
            showRequiredPrompt = false,
            audioPermissionGranted = false,
            onAddMusicFolder = {},
            onContinue = {},
            onRequestPermission = {},
        )
    }
}
