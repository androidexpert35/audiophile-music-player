package com.androidexpert35.audiophilemusicplayer.domain.repository

import com.androidexpert35.audiophilemusicplayer.domain.model.library.RecentSearch
import com.tony.coreui.domain.resource.Resource
import kotlinx.coroutines.flow.Flow

/**
 * Provides the short local history of items opened from Search.
 *
 * Each item appears once; opening it again moves it to the top. Typed text is never stored.
 */
interface RecentSearchRepository {

    /**
     * Returns a live stream of the stored items, latest first.
     *
     * A storage failure yields an empty list, so Search keeps working without its history.
     *
     * @return Cold [Flow] emitting the history on every change.
     */
    fun observeRecentSearches(): Flow<List<RecentSearch>>

    /**
     * Stores [item] as the latest one and drops the oldest items beyond the history size.
     *
     * @param item Item the listener opened.
     * @return [Resource.Success] on a successful write, [Resource.Error] otherwise.
     */
    suspend fun record(item: RecentSearch): Resource<Unit>

    /**
     * Empties the history.
     *
     * @return [Resource.Success] on a successful write, [Resource.Error] otherwise.
     */
    suspend fun clear(): Resource<Unit>
}
