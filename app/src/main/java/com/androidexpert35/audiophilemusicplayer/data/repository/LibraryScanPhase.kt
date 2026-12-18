package com.androidexpert35.audiophilemusicplayer.data.repository

/** Step of a library scan, recorded so a report shows where an attempt stopped. */
enum class LibraryScanPhase {
    /** Reading the stored folder selection and its grants. */
    SELECTION,

    /** Checking that every selected folder is authorised and mounted. */
    VERIFICATION,

    /** Walking the granted document trees once. */
    ENUMERATION,

    /** Querying MediaStore for folders with verified coordinates. */
    MEDIA_QUERY,

    /** Reading tags of documents MediaStore did not describe, and DSD containers. */
    METADATA,

    /** Reconciling track identities and building the catalogue entities. */
    MERGE,

    /** Reading playlist files and resolving them against the final tracks. */
    PLAYLISTS,

    /** Validating the selection and writing the catalogue transactionally. */
    COMMIT,

    /** The attempt committed successfully. */
    DONE,
}
