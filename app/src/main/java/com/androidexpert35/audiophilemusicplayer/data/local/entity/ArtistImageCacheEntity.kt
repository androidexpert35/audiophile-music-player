package com.androidexpert35.audiophilemusicplayer.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Remembers the Deezer photo lookup for any artist name, indexed in the library or not.
 *
 * `artists.remoteImageUrl` only exists for artists that own a library row, so a featured
 * artist named only inside a credit ("A feat. B") or a name Deezer cannot match would be
 * looked up again on every request. This table makes every lookup a one-off: a found photo
 * is kept forever, and a definite "no exact match" answer is kept for a while before one
 * retry. Network failures are never stored, so they are retried on the next request.
 *
 * @property nameKey Artist name trimmed and lowercased (`Locale.ROOT`), the same key the
 *   repository locks on.
 * @property imageUrl Deezer photo URL, or `null` when Deezer had no exact-name match.
 * @property resolvedAt Epoch milliseconds of the lookup, used to expire `null` answers.
 */
@Entity(tableName = "artist_image_cache")
data class ArtistImageCacheEntity(
    @PrimaryKey val nameKey: String,
    val imageUrl: String?,
    val resolvedAt: Long
)
