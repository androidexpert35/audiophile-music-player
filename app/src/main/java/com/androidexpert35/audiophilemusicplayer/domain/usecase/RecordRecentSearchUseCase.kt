package com.androidexpert35.audiophilemusicplayer.domain.usecase

import com.androidexpert35.audiophilemusicplayer.domain.model.library.RecentSearch
import com.androidexpert35.audiophilemusicplayer.domain.repository.RecentSearchRepository
import com.tony.coreui.domain.resource.Resource

/**
 * Remembers an item the listener opened from Search, so it can be reached again without typing.
 *
 * @property recentSearchRepository Repository managing the Search history.
 * @constructor Creates the use case with the required repository dependency.
 */
class RecordRecentSearchUseCase(
    private val recentSearchRepository: RecentSearchRepository
) {
    /**
     * @param item Artist, album or track that was opened.
     * @return [Resource.Success] when stored, [Resource.Error] if the storage rejects the write.
     */
    suspend operator fun invoke(item: RecentSearch): Resource<Unit> =
        recentSearchRepository.record(item)
}
