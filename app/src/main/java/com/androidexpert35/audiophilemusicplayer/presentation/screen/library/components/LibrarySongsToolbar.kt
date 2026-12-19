package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryQualityFilter
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibrarySortOrder

/**
 * Songs (Brani) toolbar: the teal "Riproduci" and outlined "Casuale" pills, the sort label
 * on the right ("Titolo A–Z ▾"), and under them the quality filter pills.
 *
 * The sort menu reuses the section's existing [LibrarySortOrder] and also carries the
 * list/grid switch, which the Editorial design moved off the toolbar.
 *
 * @param sortOrder Current Songs sort order.
 * @param isGridView Whether the Songs section shows the grid.
 * @param qualityFilter Selected quality pill.
 * @param onPlayAll Plays the visible list from the top.
 * @param onShuffle Plays the visible list in a random order.
 * @param onSetSortOrder Applies a new sort order.
 * @param onToggleViewMode Switches between list and grid.
 * @param onSetQualityFilter Applies a quality pill.
 * @param modifier Optional [Modifier] for the root column.
 * @param horizontalPadding Side inset of both rows; the page's 16 dp by default.
 */
@Composable
internal fun LibrarySongsToolbar(
    sortOrder: LibrarySortOrder,
    isGridView: Boolean,
    qualityFilter: LibraryQualityFilter,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onSetSortOrder: (LibrarySortOrder) -> Unit,
    onToggleViewMode: () -> Unit,
    onSetQualityFilter: (LibraryQualityFilter) -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = LibraryEditorialTokens.PagePadding,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LibraryEditorialTokens.PillGap),
        ) {
            PillButton(
                text = stringResource(R.string.library_play_all),
                onClick = onPlayAll,
                style = PillButtonStyle.PRIMARY,
                leadingIcon = Icons.Rounded.PlayArrow,
            )
            PillButton(
                text = stringResource(R.string.library_shuffle),
                onClick = onShuffle,
                style = PillButtonStyle.OUTLINED,
                leadingIcon = Icons.Rounded.Shuffle,
            )
            Spacer(modifier = Modifier.weight(1f))
            SortMenuLabel(
                sortOrder = sortOrder,
                isGridView = isGridView,
                onSetSortOrder = onSetSortOrder,
                onToggleViewMode = onToggleViewMode,
            )
        }

        val filterDescription = stringResource(R.string.cd_library_quality_filter)
        Row(
            modifier = Modifier
                .padding(top = 12.dp)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = horizontalPadding)
                .semantics { contentDescription = filterDescription }
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(LibraryEditorialTokens.FilterGap),
        ) {
            LibraryQualityFilter.entries.forEach { filter ->
                val isSelected = filter == qualityFilter
                PillButton(
                    text = stringResource(filter.labelRes),
                    onClick = { onSetQualityFilter(filter) },
                    style = if (isSelected) PillButtonStyle.SELECTED else PillButtonStyle.OUTLINED,
                    compact = true,
                    isSelected = isSelected,
                )
            }
        }
    }
}

@Composable
private fun SortMenuLabel(
    sortOrder: LibrarySortOrder,
    isGridView: Boolean,
    onSetSortOrder: (LibrarySortOrder) -> Unit,
    onToggleViewMode: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val label = sortOrder.toShortLabel()
    val sortDescription = stringResource(R.string.cd_library_sort, label)
    Box {
        Row(
            modifier = Modifier
                .height(LibraryEditorialTokens.PillHeight)
                .clip(MaterialTheme.shapes.small)
                .clickable(role = Role.DropdownList) { expanded = true }
                .semantics { contentDescription = sortDescription }
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = label,
                fontSize = LibraryEditorialTokens.SectionActionSize,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            LibrarySortOrder.entries.forEach { order ->
                val isSelected = order == sortOrder
                DropdownMenuItem(
                    text = {
                        Text(
                            text = order.toShortLabel(),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                    },
                    leadingIcon = {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Spacer(modifier = Modifier.size(18.dp))
                        }
                    },
                    onClick = {
                        expanded = false
                        onSetSortOrder(order)
                    },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(
                            if (isGridView) R.string.library_view_as_list else R.string.library_view_as_grid
                        ),
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = if (isGridView) Icons.AutoMirrored.Rounded.List else Icons.Rounded.GridView,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                onClick = {
                    expanded = false
                    onToggleViewMode()
                },
            )
        }
    }
}

/** Sort label as the Editorial design words it ("Titolo A–Z" for the alphabetical order). */
@Composable
private fun LibrarySortOrder.toShortLabel(): String = when (this) {
    LibrarySortOrder.ALPHABETICAL -> stringResource(R.string.library_sort_title_a_z)
    LibrarySortOrder.RECENTLY_ADDED -> stringResource(R.string.library_sort_recently_added)
    LibrarySortOrder.RECENTLY_PLAYED -> stringResource(R.string.library_sort_recently_played)
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun LibrarySongsToolbarPreview() {
    AudiophileMusicPlayerTheme {
        LibrarySongsToolbar(
            sortOrder = LibrarySortOrder.ALPHABETICAL,
            isGridView = false,
            qualityFilter = LibraryQualityFilter.ALL,
            onPlayAll = {},
            onShuffle = {},
            onSetSortOrder = {},
            onToggleViewMode = {},
            onSetQualityFilter = {},
            modifier = Modifier.padding(vertical = 16.dp),
        )
    }
}
