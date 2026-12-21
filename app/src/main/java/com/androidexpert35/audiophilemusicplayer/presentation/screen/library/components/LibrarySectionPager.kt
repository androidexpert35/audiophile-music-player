package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryContentType
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.isActive
import kotlin.math.abs

/**
 * Pager state for [LibrarySectionPager], opened on [selected]'s page.
 *
 * Deliberately not saveable: the ViewModel owns the selection, so a restored page index could
 * only disagree with it (sections reordered in Settings meanwhile, process recreation) and the
 * pager would visibly slide into place on return. Each page's own scroll position is still saved
 * by the pager, keyed by section.
 *
 * @param sections Visible sections in display order.
 * @param selected Section the ViewModel currently shows.
 */
@Composable
internal fun rememberLibrarySectionPagerState(
    sections: List<LibraryContentType>,
    selected: LibraryContentType,
): PagerState {
    val latestSections by rememberUpdatedState(sections)
    return remember {
        PagerState(currentPage = sections.indexOf(selected).coerceAtLeast(0)) { latestSections.size }
    }
}

/**
 * Section the tab row underlines: the page the pager is heading to, so the underline moves as
 * soon as a swipe is released (or crosses half a page) instead of after the snap settles. Equals
 * [selected] whenever the pager rests, since a settled page is always reported to the ViewModel.
 *
 * @param state The pager's state.
 * @param sections Visible sections in display order.
 * @param selected Section the ViewModel currently shows; the fallback for an out-of-range page.
 */
internal fun libraryTabSection(
    state: PagerState,
    sections: List<LibraryContentType>,
    selected: LibraryContentType,
): LibraryContentType = sections.getOrNull(state.targetPage) ?: selected

/**
 * Horizontally swipeable Library sections, one page per entry of [sections].
 *
 * The selection stays in the ViewModel (UDF). The two directions are kept apart so they never
 * feed back into each other:
 * - **Swipe → model.** When the pager comes to rest (no scroll running and no page offset) on a
 *   page whose section differs from [selected], [onSelect] is invoked with it. This covers direct
 *   drags and the drags a horizontal row inside a page hands over once it reaches its end
 *   (Compose's default nested scroll: the row scrolls first, the pager only gets the leftover).
 *   A handed-over drag moves the pager without a running scroll, which is why "at rest" also
 *   needs a zero offset: the page under a finger that is still dragging is never reported.
 * - **Model → pager.** When [selected] (or the section list) changes, the pager scrolls to its
 *   page. A jump of more than one page snaps next to the target first and animates only the
 *   last page, so a tab tap never composes every section in between.
 *
 * While that programmatic scroll runs, rest states are ignored: tapping one tab and then another
 * cancels the first animation part-way, and the page it passed through must not become the
 * selection. A touch cancels the animation too; then the effect is still active, the guard is
 * cleared, and wherever the touch leaves the pager, including back on the page the animation
 * started from, is reported (the rest state is re-emitted after every movement).
 *
 * Only the visible page is composed at rest, and pages are keyed by section so each one keeps
 * its scroll position. Overscroll is off: the edges look exactly as before the pager existed.
 *
 * @param sections Visible sections in display order; never empty (Panoramica is pinned).
 * @param selected Section the ViewModel currently shows.
 * @param onSelect Invoked once with the section a user gesture left the pager on.
 * @param state Pager state from [rememberLibrarySectionPagerState].
 * @param modifier Optional [Modifier] for the pager.
 * @param pageContent Draws one section's page.
 */
@Composable
internal fun LibrarySectionPager(
    sections: List<LibraryContentType>,
    selected: LibraryContentType,
    onSelect: (LibraryContentType) -> Unit,
    state: PagerState,
    modifier: Modifier = Modifier,
    pageContent: @Composable (LibraryContentType) -> Unit,
) {
    val selectedIndex = sections.indexOf(selected).coerceAtLeast(0)
    val latestSections by rememberUpdatedState(sections)
    val latestSelected by rememberUpdatedState(selected)
    val latestOnSelect by rememberUpdatedState(onSelect)
    // Plain holder, not snapshot state: only the rest collector reads it, and changing it must
    // never trigger a recomposition.
    val programmaticScroll = remember { BooleanHolder() }

    LaunchedEffect(state, selectedIndex, sections) {
        if (state.currentPage == selectedIndex && abs(state.currentPageOffsetFraction) < SettledFraction) {
            programmaticScroll.value = false
            return@LaunchedEffect
        }
        programmaticScroll.value = true
        try {
            val distance = selectedIndex - state.currentPage
            if (abs(distance) > 1) {
                state.scrollToPage(selectedIndex - distance.coerceIn(-1, 1))
            }
            state.animateScrollToPage(selectedIndex)
        } finally {
            // Cancelled because the selection changed again: the restarted effect owns the
            // guard. Interrupted by a touch (this effect still active): release it.
            if (isActive) programmaticScroll.value = false
        }
    }

    LaunchedEffect(state) {
        // null while moving, so the same page is emitted again after every movement.
        snapshotFlow {
            if (state.isScrollInProgress || abs(state.currentPageOffsetFraction) >= SettledFraction) {
                null
            } else {
                state.currentPage
            }
        }
            .filterNotNull()
            .collect { page ->
                if (programmaticScroll.value) return@collect
                val section = latestSections.getOrNull(page) ?: return@collect
                if (section != latestSelected) latestOnSelect(section)
            }
    }

    HorizontalPager(
        state = state,
        modifier = modifier,
        key = { page -> sections.getOrNull(page) ?: page },
        overscrollEffect = null,
    ) { page ->
        sections.getOrNull(page)?.let { section -> pageContent(section) }
    }
}

/** Mutable flag kept across recompositions without being observable state. */
private class BooleanHolder(var value: Boolean = false)

/** Page offset below which the pager counts as resting on a page (rounding noise only). */
private const val SettledFraction = 1e-3f
