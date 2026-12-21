package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryContentType

/**
 * Editorial text tabs that switch the visible Library section.
 *
 * Replaces the Material filter chips: the active tab is OnSurface Bold with a 2 dp teal
 * underline, the others are OnSurfaceVariant SemiBold, and a hairline runs under the
 * whole row. The row scrolls horizontally when the user's visible sections (Genres,
 * Years, Composers, …) do not fit the width, and scrolls the selected tab into view (keeping
 * the page margin around it) whenever the selection changes, e.g. when a swipe of the section
 * pager reaches a tab that is off screen; a no-op when it is already visible.
 *
 * @param sections Sections to show, already filtered and ordered by the user's settings.
 * @param selected Section currently visible.
 * @param onSelect Invoked with the tapped section.
 * @param modifier Optional [Modifier] for the root.
 */
@Composable
internal fun EditorialTabRow(
    sections: List<LibraryContentType>,
    selected: LibraryContentType,
    onSelect: (LibraryContentType) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                val stroke = LibraryEditorialTokens.StrokeWidth.toPx()
                drawRect(
                    color = LibraryEditorialTokens.Hairline,
                    topLeft = Offset(0f, size.height - stroke),
                    size = Size(size.width, stroke),
                )
            },
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = LibraryEditorialTokens.PagePadding)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(LibraryEditorialTokens.TabGap),
        ) {
            sections.forEach { section ->
                EditorialTab(
                    label = stringResource(section.labelRes),
                    isSelected = section == selected,
                    onClick = { onSelect(section) },
                )
            }
        }
    }
}

@Composable
private fun EditorialTab(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val indicatorColor = MaterialTheme.colorScheme.primary
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    // Plain holder: the size is only read when the selection changes, never drawn.
    val tabSize = remember { IntArray(2) }
    val margin = with(LocalDensity.current) { LibraryEditorialTokens.PagePadding.toPx() }
    LaunchedEffect(isSelected) {
        if (isSelected) {
            // Wait one frame so a tab composed already selected (state restored) is measured.
            withFrameNanos { }
            // Animated by the row's horizontalScroll; a no-op when the tab is already visible.
            bringIntoViewRequester.bringIntoView(
                Rect(-margin, 0f, tabSize[0] + margin, tabSize[1].toFloat()),
            )
        }
    }
    Box(
        modifier = Modifier
            .height(LibraryEditorialTokens.TabHeight)
            .onSizeChanged { measured: IntSize ->
                tabSize[0] = measured.width
                tabSize[1] = measured.height
            }
            .bringIntoViewRequester(bringIntoViewRequester)
            .selectable(selected = isSelected, role = Role.Tab, onClick = onClick)
            .then(
                if (isSelected) {
                    Modifier.drawBehind {
                        val indicator = LibraryEditorialTokens.TabIndicatorHeight.toPx()
                        drawRect(
                            color = indicatorColor,
                            topLeft = Offset(0f, size.height - indicator),
                            size = Size(size.width, indicator),
                        )
                    }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = LibraryEditorialTokens.TabTextSize,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
            color = if (isSelected) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun EditorialTabRowPreview() {
    AudiophileMusicPlayerTheme {
        EditorialTabRow(
            sections = LibraryContentType.entries,
            selected = LibraryContentType.TRACKS,
            onSelect = {},
        )
    }
}
