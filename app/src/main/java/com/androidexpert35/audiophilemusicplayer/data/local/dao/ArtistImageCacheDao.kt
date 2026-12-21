package com.androidexpert35.audiophilemusicplayer.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.androidexpert35.audiophilemusicplayer.data.local.entity.ArtistImageCacheEntity

/**
 * Reads and writes the shared artist-photo lookup cache, so Deezer is asked once per artist.
 */
@Dao
interface ArtistImageCacheDao {

    /**
     * Finds the stored lookup for an artist.
     *
     * @param nameKey Trimmed, lowercased artist name.
     * @return The stored lookup, or `null` when this artist was never looked up.
     */
    @Query("SELECT * FROM artist_image_cache WHERE nameKey = :nameKey LIMIT 1")
    suspend fun getByKey(nameKey: String): ArtistImageCacheEntity?

    /**
     * Stores or replaces the lookup for an artist.
     *
     * @param entity The lookup to persist.
     */
    @Upsert
    suspend fun upsert(entity: ArtistImageCacheEntity)
}
