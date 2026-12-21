package com.androidexpert35.audiophilemusicplayer.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.androidexpert35.audiophilemusicplayer.data.local.entity.QualityReportEntity
import kotlinx.coroutines.flow.Flow

/**
 * Reads and writes the stored quality-check summaries.
 *
 * Rows are returned as stored; deciding whether one still describes the current file is the
 * repository's job.
 */
@Dao
interface QualityReportDao {

    /**
     * Observes the stored report of one track.
     *
     * @param trackId Library track id.
     * @return The row, or `null` while the track has none.
     */
    @Query("SELECT * FROM quality_reports WHERE trackId = :trackId LIMIT 1")
    fun observeByTrackId(trackId: Long): Flow<QualityReportEntity?>

    /**
     * Observes the stored reports of a small set of tracks.
     *
     * @param trackIds Library track ids; keep below SQLite's bound-variable limit.
     */
    @Query("SELECT * FROM quality_reports WHERE trackId IN (:trackIds)")
    fun observeByTrackIds(trackIds: List<Long>): Flow<List<QualityReportEntity>>

    /** Observes every stored report; used when a set of tracks is too large for an `IN` list. */
    @Query("SELECT * FROM quality_reports")
    fun observeAll(): Flow<List<QualityReportEntity>>

    /**
     * Stores or replaces the report of a track.
     *
     * @param entity The report row to persist.
     */
    @Upsert
    suspend fun upsert(entity: QualityReportEntity)

    /** @return The ids of every stored report. */
    @Query("SELECT trackId FROM quality_reports")
    suspend fun getTrackIds(): List<Long>

    /**
     * Deletes reports whose track is no longer in the library.
     *
     * @return The number of rows removed.
     */
    @Query("DELETE FROM quality_reports WHERE trackId NOT IN (SELECT id FROM tracks)")
    suspend fun deleteOrphans(): Int
}
