package com.androidexpert35.audiophilemusicplayer.data.repository

import com.androidexpert35.audiophilemusicplayer.data.local.dao.RecentSearchDao
import com.androidexpert35.audiophilemusicplayer.data.local.entity.RecentSearchEntity
import com.androidexpert35.audiophilemusicplayer.domain.model.library.RecentSearch
import com.androidexpert35.audiophilemusicplayer.domain.model.library.RecentSearchKind
import com.tony.coreui.domain.resource.Resource
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RecentSearchRepositoryImplTest {

    private val dao = mockk<RecentSearchDao>()

    private fun TestScope.repository() =
        RecentSearchRepositoryImpl(dao, UnconfinedTestDispatcher(testScheduler))

    @Test
    fun `given opened album when recorded then stored with its key and trimmed to ten`() = runTest {
        coEvery { dao.record(any(), any()) } returns Unit

        val result = repository().record(RecentSearch(RecentSearchKind.ALBUM, "7"))

        assertTrue(result is Resource.Success)
        coVerify(exactly = 1) {
            dao.record(match { it.kind == "ALBUM" && it.itemKey == "7" && it.openedAt > 0 }, 10)
        }
    }

    @Test
    fun `given stored rows when observed then order is kept and unknown kinds are skipped`() = runTest {
        every { dao.observeRecentSearches() } returns flowOf(
            listOf(
                RecentSearchEntity("ARTIST", "Aria Lenz", 3),
                RecentSearchEntity("PODCAST", "1", 2),
                RecentSearchEntity("TRACK", "42", 1),
            )
        )

        assertEquals(
            listOf(
                RecentSearch(RecentSearchKind.ARTIST, "Aria Lenz"),
                RecentSearch(RecentSearchKind.TRACK, "42"),
            ),
            repository().observeRecentSearches().first()
        )
    }

    @Test
    fun `given broken database when used then failures stay values`() = runTest {
        every { dao.observeRecentSearches() } returns flow { error("disk") }
        coEvery { dao.record(any(), any()) } throws IllegalStateException("disk")
        coEvery { dao.clear() } throws IllegalStateException("disk")

        assertEquals(emptyList<RecentSearch>(), repository().observeRecentSearches().first())
        assertTrue(repository().record(RecentSearch(RecentSearchKind.TRACK, "1")) is Resource.Error)
        assertTrue(repository().clear() is Resource.Error)
    }
}
