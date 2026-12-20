package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.track.extractNavigableArtistNames
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.AppDropdownMenu
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.PlayerUiEvent

/**
 * Top bar of the now-playing screen: dismiss chevron, "From the album" context and the
 * "more" menu with the album / artist destinations.
 *
 * Replaces the former Queue / Lyrics / Go-to chips: queue and lyrics moved to
 * [PlayerUtilityRow], the destinations live in this menu. The menu lists "Go to album"
 * (when the track has an album) and "Go to artist"; a track credited to several artists
 * gets one entry per artist, named after the artist. The menu's expanded state is local,
 * so opening it never recomposes the rest of the player.
 *
 * @param albumTitle Album of the current track; the centre block is hidden when blank.
 * @param albumId MediaStore album id; `0` means the track has no navigable album.
 * @param artistName Raw artist credit, split with [extractNavigableArtistNames].
 * @param onDismiss Callback closing the player sheet.
 * @param onEvent Callback emitting the navigation intents.
 * @param modifier Optional [Modifier] for the 48 dp-tall row.
 */
@Composable
internal fun PlayerHeader(
    albumTitle: String,
    albumId: Long,
    artistName: String,
    onDismiss: () -> Unit,
    onEvent: (PlayerUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Splitting the artist credit is O(n): once per credit, not per recomposition.
    val artistChoices = remember(artistName) { extractNavigableArtistNames(artistName) }
    val canOpenAlbum = albumId != 0L
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayerIconButton(
            onClick = onDismiss,
            contentDescription = stringResource(R.string.cd_close_player),
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(PlayerLayoutTokens.HeaderChevronIcon),
            )
        }

        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            if (albumTitle.isNotBlank()) {
                Column(
                    modifier = Modifier.semantics(mergeDescendants = true) {},
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(PlayerLayoutTokens.HeaderLineGap),
                ) {
                    // Stored in sentence case and announced that way, so TalkBack reads
                    // words rather than spelling out the all-caps label.
                    val contextLabel = stringResource(R.string.player_from_the_album)
                    Text(
                        text = contextLabel.uppercase(),
                        modifier = Modifier.clearAndSetSemantics { contentDescription = contextLabel },
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = PlayerLayoutTokens.HeaderLabelLetterSpacing,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = albumTitle,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Box {
            PlayerIconButton(
                onClick = { menuExpanded = true },
                contentDescription = stringResource(R.string.cd_player_more_actions),
                enabled = canOpenAlbum || artistChoices.isNotEmpty(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(PlayerLayoutTokens.HeaderMoreIcon),
                )
            }
            AppDropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
            ) {
                if (canOpenAlbum) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.track_go_to_album_action)) },
                        leadingIcon = { Icon(Icons.Rounded.Album, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onEvent(PlayerUiEvent.NavigateToAlbum(albumId))
                        },
                    )
                }
                artistChoices.forEach { artist ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (artistChoices.size == 1) {
                                    stringResource(R.string.track_go_to_artist_action)
                                } else {
                                    artist
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onEvent(PlayerUiEvent.NavigateToArtist(artist))
                        },
                    )
                }
            }
        }
    }
}

@Preview(name = "Player header", showBackground = true, backgroundColor = 0xFF090B10, widthDp = 390)
@Composable
private fun PlayerHeaderPreview() {
    AudiophileMusicPlayerTheme {
        PlayerHeader(
            albumTitle = "Night Sessions",
            albumId = 7L,
            artistName = "Aria Lenz",
            onDismiss = {},
            onEvent = {},
        )
    }
}
