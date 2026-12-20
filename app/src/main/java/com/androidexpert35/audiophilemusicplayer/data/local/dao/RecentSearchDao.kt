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
 * [record] keeps the timestamps strictly increasing, so the last opening is always first, even
 * within the same millisecond or after the device clock moved back.
 */
@Dao
interface RecentSearchDao {

    /** @return Live stream of the stored items, latest first. */
    @Query("SELECT * FROM recent_searches ORDER BY openedAt DESC")
    fun observeRecentSearches(): Flow<List<RecentSearchEntity>>

    /** Inserts [entity], replacing the previous opening of the same item. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RecentSearchEntity)

    /** Deletes everything except the latest [keep] items. */
    @Query(
        """
        DELETE FROM recent_searches WHERE openedAt NOT IN (
            SELECT openedAt FROM recent_searches ORDER BY openedAt DESC LIMIT :keep
        )
        """
    )
    suspend fun trim(keep: Int)

    /** @return Timestamp of the latest opening, or `null` when nothing is stored. */
    @Query("SELECT MAX(openedAt) FROM recent_searches")
    suspend fun latestOpenedAt(): Long?

    /** Atomically stores [entity] as the latest item and trims the history to [keep] items. */
    @Transaction
    suspend fun record(entity: RecentSearchEntity, keep: Int) {
        val next = (latestOpenedAt() ?: 0L) + 1
        upsert(entity.copy(openedAt = maxOf(entity.openedAt, next)))
        trim(keep)
    }

    /** Removes every stored item. */
    @Query("DELETE FROM recent_searches")
    suspend fun clear()
}
