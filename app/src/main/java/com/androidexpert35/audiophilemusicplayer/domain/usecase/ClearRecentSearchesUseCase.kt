package com.androidexpert35.audiophilemusicplayer.domain.usecase

import com.androidexpert35.audiophilemusicplayer.domain.repository.RecentSearchRepository
import com.tony.coreui.domain.resource.Resource

/**
 * Empties the history of items opened from Search.
 *
 * @property recentSearchRepository Repository managing the Search history.
 * @constructor Creates the use case with the required repository dependency.
 */
class ClearRecentSearchesUseCase(
    private val recentSearchRepository: RecentSearchRepository
) {
    /** @return [Resource.Success] when emptied, [Resource.Error] if the storage rejects the write. */
    suspend operator fun invoke(): Resource<Unit> =
        recentSearchRepository.clear()
}
