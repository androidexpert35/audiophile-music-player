package com.androidexpert35.audiophilemusicplayer.data.scanner

/**
 * MediaStore coordinates of one file: the key that pairs a MediaStore row with the document the
 * folder walk found.
 *
 * The volume is part of the key on purpose: two removable cards can hold the same
 * `Music/Album/01.flac`, and those are two different tracks. Coordinates are only built for
 * folders whose [MediaStoreLocation] was verified, never guessed from opaque document IDs.
 *
 * @property volumeName MediaStore volume name, e.g. `external_primary` or `1a2b-3c4d`.
 * @property relativePath Slash-terminated directory path inside the volume, e.g. `Music/A/`.
 * @property displayName File name including extension.
 */
data class MediaStoreFileKey(
    val volumeName: String,
    val relativePath: String,
    val displayName: String,
) {
    /** Builds keys for documents found by the folder walk. */
    companion object {
        /**
         * Derives the MediaStore coordinates of [document], or `null` when its folder has no
         * verified MediaStore location.
         *
         * @param document Document found inside a granted folder.
         * @return Coordinates comparable with a MediaStore row's volume, path and name.
         */
        fun of(document: SafDocument): MediaStoreFileKey? {
            val location = document.folder.mediaStoreLocation ?: return null
            val below = document.parentSegments.joinToString(separator = "") { "$it/" }
            return MediaStoreFileKey(location.volumeName, location.relativePath + below, document.displayName)
        }
    }
}
