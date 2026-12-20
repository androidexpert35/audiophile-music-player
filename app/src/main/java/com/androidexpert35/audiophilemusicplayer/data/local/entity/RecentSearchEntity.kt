package com.androidexpert35.audiophilemusicplayer.data.local.entity

import androidx.room.Entity

/**
 * Persists one library item the listener opened from Search.
 *
 * The composite key stores each item once: opening it again replaces the row with a newer
 * [openedAt], which moves it to the top.
 *
 * @property kind Name of the domain `RecentSearchKind` value.
 * @property itemKey ID of an album or track, or the name of an artist.
 * @property openedAt Epoch milliseconds of the latest opening.
 */
@Entity(tableName = "recent_searches", primaryKeys = ["kind", "itemKey"])
data class RecentSearchEntity(
    val kind: String,
    val itemKey: String,
    val openedAt: Long
)
