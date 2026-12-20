package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.KeyboardArrowDown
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.AppDropdownMenu
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibrarySortOrder

/**
 * Editorial sort label ("Titolo A–Z ▾", 13 sp OnSurfaceVariant) that opens the sort menu.
 *
 * The menu lists every [LibrarySortOrder] and, under a divider, the list/grid switch,
 * which the Editorial design moved off the toolbar.
 *
 * @param sortOrder Current sort order of the visible section.
 * @param isGridView Whether the visible section shows the grid.
 * @param onSetSortOrder Applies a new sort order.
 * @param onToggleViewMode Switches between list and grid.
 */
@Composable
internal fun LibrarySortMenuLabel(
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
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }
        AppDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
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

@Preview(showBackground = true, backgroundColor = 0xFF090B10, name = "LibrarySortMenuLabel – list")
@Composable
private fun LibrarySortMenuLabelPreview() {
    AudiophileMusicPlayerTheme {
        LibrarySortMenuLabel(
            sortOrder = LibrarySortOrder.ALPHABETICAL,
            isGridView = false,
            onSetSortOrder = {},
            onToggleViewMode = {},
        )
    }
}
