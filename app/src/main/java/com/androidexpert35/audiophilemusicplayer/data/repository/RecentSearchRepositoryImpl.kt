package com.androidexpert35.audiophilemusicplayer.data.repository

import com.androidexpert35.audiophilemusicplayer.data.local.dao.RecentSearchDao
import com.androidexpert35.audiophilemusicplayer.data.local.entity.RecentSearchEntity
import com.androidexpert35.audiophilemusicplayer.di.IoDispatcher
import com.androidexpert35.audiophilemusicplayer.domain.model.library.RecentSearch
import com.androidexpert35.audiophilemusicplayer.domain.model.library.RecentSearchKind
import com.androidexpert35.audiophilemusicplayer.domain.repository.RecentSearchRepository
import com.tony.coreui.domain.resource.Resource
import com.tony.coreui.domain.resource.ResourceError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persists the Search history in Room.
 *
 * The history is a convenience: every failure becomes an empty list or a [Resource.Error], so it
 * can never block searching, navigation or playback.
 *
 * @property recentSearchDao DAO for the `recent_searches` table.
 * @property ioDispatcher Dispatcher for all blocking database operations.
 */
@Singleton
class RecentSearchRepositoryImpl @Inject constructor(
    private val recentSearchDao: RecentSearchDao,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : RecentSearchRepository {

    /** @see RecentSearchRepository.observeRecentSearches */
    override fun observeRecentSearches(): Flow<List<RecentSearch>> =
        recentSearchDao.observeRecentSearches()
            .map { rows -> rows.mapNotNull(RecentSearchEntity::toDomain) }
            .catch { emit(emptyList()) }
            .flowOn(ioDispatcher)

    /** @see RecentSearchRepository.record */
    override suspend fun record(item: RecentSearch): Resource<Unit> =
        write("Failed to record the recent search") {
            recentSearchDao.record(
                entity = RecentSearchEntity(
                    kind = item.kind.name,
                    itemKey = item.itemKey,
                    openedAt = System.currentTimeMillis()
                ),
                keep = HISTORY_SIZE
            )
        }

    /** @see RecentSearchRepository.clear */
    override suspend fun clear(): Resource<Unit> =
        write("Failed to clear the recent searches") { recentSearchDao.clear() }

    private suspend fun write(failureMessage: String, block: suspend () -> Unit): Resource<Unit> =
        withContext(ioDispatcher) {
            runCatching { block() }.fold(
                onSuccess = { Resource.Success(Unit) },
                onFailure = { e ->
                    if (e is CancellationException) throw e
                    Resource.Error(ResourceError.DatabaseError(e.message ?: failureMessage))
                }
            )
        }

    private companion object {
        /** Openings kept: more than Search shows, so removed items can be replaced by older ones. */
        const val HISTORY_SIZE = 10
    }
}

/** Maps a row to the domain, or `null` for a kind written by a newer version of the app. */
private fun RecentSearchEntity.toDomain(): RecentSearch? =
    RecentSearchKind.entries.firstOrNull { it.name == kind }?.let { RecentSearch(it, itemKey) }
