package com.androidexpert35.audiophilemusicplayer.domain.model.library

/**
 * Whether a granted music folder can be read right now, and which recovery fits when it cannot.
 */
enum class MusicFolderStatus {
    /** The folder is authorised and its storage is present. */
    AVAILABLE,

    /**
     * The folder is still authorised but its storage (for example a removed SD card) is not
     * mounted. Retrying once the storage is back is enough; the catalogue is kept meanwhile.
     */
    STORAGE_UNAVAILABLE,

    /**
     * Android no longer holds the app's access to the folder, or it cannot be addressed at all.
     * The user must select it again (or remove it); no automatic retry can fix this.
     */
    NEEDS_REAUTHORIZATION,
}
