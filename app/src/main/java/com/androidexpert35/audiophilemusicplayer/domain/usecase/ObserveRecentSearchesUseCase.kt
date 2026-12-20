package com.androidexpert35.audiophilemusicplayer.domain.usecase

import com.androidexpert35.audiophilemusicplayer.domain.model.library.RecentSearch
import com.androidexpert35.audiophilemusicplayer.domain.repository.RecentSearchRepository
import kotlinx.coroutines.flow.Flow

/**
 * Provides a live stream of the items opened from Search, latest first.
 *
 * @property recentSearchRepository Repository managing the Search history.
 * @constructor Creates the use case with the required repository dependency.
 */
class ObserveRecentSearchesUseCase(
    private val recentSearchRepository: RecentSearchRepository
) {
    /** @return Cold [Flow] emitting the stored history on every change. */
    operator fun invoke(): Flow<List<RecentSearch>> =
        recentSearchRepository.observeRecentSearches()
}
