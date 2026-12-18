package com.androidexpert35.audiophilemusicplayer.data.scanner

/**
 * What the platform currently says about the storage holding a granted folder.
 *
 * Used to separate a temporarily missing card (retry later, keep the catalogue) from a folder
 * that is readable right now.
 */
enum class FolderStorageState {
    /** The storage volume is mounted (read-write or read-only). */
    AVAILABLE,

    /** The storage volume is known to be absent, ejected, or still mounting. */
    UNAVAILABLE,

    /**
     * The folder comes from a provider that does not expose storage volumes, so only an
     * actual read can tell whether it is reachable.
     */
    UNKNOWN,
}
