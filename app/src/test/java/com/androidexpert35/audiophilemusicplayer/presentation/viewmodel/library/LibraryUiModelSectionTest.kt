package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library

import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryUiModelSectionTest {

    private val model = LibraryUiModel(
        selectedContentType = LibraryContentType.TRACKS,
        gridViews = LibraryContentType.entries.associateWith { it == LibraryContentType.ALBUMS },
        sortOrders = LibraryContentType.entries.associateWith { contentType ->
            if (contentType == LibraryContentType.ALBUMS) LibrarySortOrder.ALPHABETICAL else LibrarySortOrder.RECENTLY_ADDED
        },
    )

    @Test
    fun `given another section selected when a pager page reads its own section then it gets that section's choices`() {
        assertEquals(true, model.isGridViewFor(LibraryContentType.ALBUMS))
        assertEquals(LibrarySortOrder.ALPHABETICAL, model.sortOrderFor(LibraryContentType.ALBUMS))
    }

    @Test
    fun `given a selected section when its choices are read then they match the selection shortcuts`() {
        assertEquals(model.isGridView, model.isGridViewFor(LibraryContentType.TRACKS))
        assertEquals(model.sortOrder, model.sortOrderFor(LibraryContentType.TRACKS))
        assertEquals(false, model.isGridView)
        assertEquals(LibrarySortOrder.RECENTLY_ADDED, model.sortOrder)
    }

    @Test
    fun `given a section missing from the maps when read then it falls back to list and recently added`() {
        val sparse = LibraryUiModel(gridViews = emptyMap(), sortOrders = emptyMap())

        assertEquals(false, sparse.isGridViewFor(LibraryContentType.GENRES))
        assertEquals(LibrarySortOrder.RECENTLY_ADDED, sparse.sortOrderFor(LibraryContentType.GENRES))
    }
}
