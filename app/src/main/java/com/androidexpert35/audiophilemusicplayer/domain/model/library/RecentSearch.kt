package com.androidexpert35.audiophilemusicplayer.domain.model.library

/**
 * Points at one library item the listener opened from Search.
 *
 * Only the identity is kept: titles and artwork are resolved against the current catalogue, so
 * a retagged item shows its new name and a removed one can be skipped.
 *
 * @property kind Kind of item that was opened.
 * @property itemKey Stable identity inside [kind]: the ID of an album or track, the name of an
 *   artist (like the artist route, because artist IDs are rebuilt with the index).
 */
data class RecentSearch(
    val kind: RecentSearchKind,
    val itemKey: String,
)
