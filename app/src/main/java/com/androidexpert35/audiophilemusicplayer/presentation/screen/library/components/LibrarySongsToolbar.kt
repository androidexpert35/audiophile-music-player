package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.EditorialMenuTokens
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.editorialMenuTextStyle
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryQualityFilter
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibrarySortOrder

/**
 * Songs (Brani) toolbar: the teal "Riproduci" and outlined "Casuale" pills, the sort label
 * on the right ("Ordina ▾"), and under them the quality filter pills.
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
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = horizontalPadding)) {
            val t = LibraryEditorialTokens
            val playLabel = stringResource(R.string.library_play_all)
            val shuffleLabel = stringResource(R.string.library_shuffle)
            val measurer = rememberTextMeasurer()
            val density = LocalDensity.current
            val playText = measurer.measure(playLabel, style = editorialMenuTextStyle(t.PillTextSize, 20.sp, FontWeight.Bold))
            val shuffleText = measurer.measure(shuffleLabel, style = editorialMenuTextStyle(t.PillTextSize, 20.sp, FontWeight.SemiBold))
            val playIdeal = with(density) { playText.size.width.toDp() } + t.PillHorizontalPadding * 2 + t.PillIconSize + t.PillIconGap
            val shuffleIdeal = with(density) { shuffleText.size.width.toDp() } + t.OutlinedPillHorizontalPadding * 2 + t.OutlinedPillIconSize + t.PillIconGap
            val available = (maxWidth - EditorialMenuTokens.SortHeight - t.PillGap * 2).coerceAtLeast(0.dp)
            val ratio = (available.value / (playIdeal + shuffleIdeal).value).coerceIn(0f, 1f)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LibraryEditorialTokens.PillGap),
        ) {
            PillButton(
                text = playLabel,
                modifier = Modifier.testTag("editorial-play").then(if (ratio < 1f) Modifier.widthIn(max = playIdeal * ratio) else Modifier),
                centered = ratio < 1f,
                onClick = onPlayAll,
                style = PillButtonStyle.PRIMARY,
                leadingIcon = Icons.Rounded.PlayArrow,
            )
            PillButton(
                text = shuffleLabel,
                modifier = Modifier.testTag("editorial-shuffle").then(if (ratio < 1f) Modifier.widthIn(max = shuffleIdeal * ratio) else Modifier),
                centered = ratio < 1f,
                onClick = onShuffle,
                style = PillButtonStyle.OUTLINED,
                leadingIcon = Icons.Rounded.Shuffle,
            )
            LibrarySortMenuLabel(
                sortOrder = sortOrder,
                isGridView = isGridView,
                onSetSortOrder = onSetSortOrder,
                onToggleViewMode = onToggleViewMode,
                modifier = Modifier.weight(1f),
            )
        }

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
