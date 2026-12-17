package com.androidexpert35.audiophilemusicplayer.data.repository

/** Step of a library scan, recorded so a report shows where an attempt stopped. */
enum class LibraryScanPhase {
    /** Reading the stored folder selection and its grants. */
    SELECTION,

    /** Checking that every selected folder is authorised and mounted. */
    VERIFICATION,

    /** Querying MediaStore for folders with verified coordinates. */
    MEDIA_QUERY,

    /** Walking the granted document trees. */
    ENUMERATION,

    /** Reading and resolving playlist files. */
    PLAYLISTS,

    /** Building the catalogue entities from the scanned files. */
    MERGE,

    /** Validating the selection and writing the catalogue transactionally. */
    COMMIT,

    /** The attempt committed successfully. */
    DONE,
}
