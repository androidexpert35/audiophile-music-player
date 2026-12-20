package com.androidexpert35.audiophilemusicplayer.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.androidexpert35.audiophilemusicplayer.data.local.entity.RecentSearchEntity
import kotlinx.coroutines.flow.Flow

/**
 * Stores the items opened from Search, each at most once.
 *
 * Ties on the timestamp are resolved by `rowid`: a replaced row gets a new one, so the last
 * write always wins even within the same millisecond.
 */
@Dao
interface RecentSearchDao {

    /** @return Live stream of the stored items, latest first. */
    @Query("SELECT * FROM recent_searches ORDER BY openedAt DESC, rowid DESC")
    fun observeRecentSearches(): Flow<List<RecentSearchEntity>>

    /** Inserts [entity], replacing the previous opening of the same item. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RecentSearchEntity)

    /** Deletes everything except the latest [keep] items. */
    @Query(
        """
        DELETE FROM recent_searches WHERE rowid NOT IN (
            SELECT rowid FROM recent_searches ORDER BY openedAt DESC, rowid DESC LIMIT :keep
        )
        """
    )
    suspend fun trim(keep: Int)

    /** Atomically stores [entity] and trims the history to the latest [keep] items. */
    @Transaction
    suspend fun record(entity: RecentSearchEntity, keep: Int) {
        upsert(entity)
        trim(keep)
    }

    /** Removes every stored item. */
    @Query("DELETE FROM recent_searches")
    suspend fun clear()
}
