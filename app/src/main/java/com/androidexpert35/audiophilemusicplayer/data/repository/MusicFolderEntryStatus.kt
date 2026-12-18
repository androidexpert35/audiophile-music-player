package com.androidexpert35.audiophilemusicplayer.data.repository

/**
 * Why a stored music folder can or cannot be scanned right now.
 *
 * Keeping these apart is what lets the index distinguish "the user removed a folder" (the
 * entry is simply gone), "access was revoked" (ask the user to grant it again), and "the card is
 * out" (retry later, keep the catalogue).
 */
enum class MusicFolderEntryStatus {
    /** The read grant is held and the storage is not known to be missing. */
    AVAILABLE,

    /** The read grant is held but the volume behind the folder is unmounted or mounting. */
    STORAGE_UNAVAILABLE,

    /** The folder is on record but the system no longer holds its persisted read grant. */
    GRANT_LOST,

    /** The stored value is not a document tree the app can address at all. */
    UNRESOLVABLE,
}
