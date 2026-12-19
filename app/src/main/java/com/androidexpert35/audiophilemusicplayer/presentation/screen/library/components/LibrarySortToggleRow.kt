package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibrarySortOrder

/**
 * Sort row of the Album, Artist, Playlist and metadata sections.
 *
 * Shows the Editorial [LibrarySortMenuLabel] on the right; its menu picks a
 * [LibrarySortOrder] and switches between list and grid.
 *
 * @param sortOrder Currently active sort strategy.
 * @param isGridView Whether the two-column grid layout is currently active.
 * @param onSetSortOrder Invoked when the user selects a new sort order from the menu.
 * @param onToggleViewMode Invoked when the user picks the list/grid entry of the menu.
 * @param modifier Optional [Modifier] for the root row.
 */
@Composable
internal fun LibrarySortToggleRow(
    sortOrder: LibrarySortOrder,
    isGridView: Boolean,
    onSetSortOrder: (LibrarySortOrder) -> Unit,
    onToggleViewMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Editorial restyle: the sort label sits on the right; its menu also holds the
    // list/grid switch, so the row carries no separate toggle icon.
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.End
    ) {
        LibrarySortMenuLabel(
            sortOrder = sortOrder,
            isGridView = isGridView,
            onSetSortOrder = onSetSortOrder,
            onToggleViewMode = onToggleViewMode,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF10141D, name = "LibrarySortToggleRow – List view")
@Composable
private fun LibrarySortToggleRowListPreview() {
    AudiophileMusicPlayerTheme {
        LibrarySortToggleRow(
            sortOrder = LibrarySortOrder.RECENTLY_ADDED,
            isGridView = false,
            onSetSortOrder = {},
            onToggleViewMode = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF10141D, name = "LibrarySortToggleRow – Grid view")
@Composable
private fun LibrarySortToggleRowGridPreview() {
    AudiophileMusicPlayerTheme {
        LibrarySortToggleRow(
            sortOrder = LibrarySortOrder.ALPHABETICAL,
            isGridView = true,
            onSetSortOrder = {},
            onToggleViewMode = {}
        )
    }
}



