package com.androidexpert35.audiophilemusicplayer.domain.model.library

/** Kind of library item the listener can open from Search and find again among the recents. */
enum class RecentSearchKind {
    /** An artist profile, identified by the artist name. */
    ARTIST,

    /** An album overview, identified by the album ID. */
    ALBUM,

    /** A track that started playing, identified by the track ID. */
    TRACK,
}
