package com.androidexpert35.audiophilemusicplayer.data.scanner

/**
 * MediaStore coordinates of a granted folder, known only when they were verified.
 *
 * The pair is indivisible on purpose: a folder either maps to a real MediaStore volume and a
 * path inside it, or it has no MediaStore address at all. Splitting the two (or falling back to
 * `external_primary` / an empty path for an unknown volume) would let a MediaStore query match
 * rows outside the folder the user actually granted.
 *
 * @property volumeName MediaStore volume name reported by the mounted storage volume, e.g.
 *   `external_primary` for internal storage or `1a2b-3c4d` for a removable card.
 * @property relativePath MediaStore-style path inside the volume, slash-terminated
 *   (`Music/DSD/`), or empty when the whole volume was granted.
 */
data class MediaStoreLocation(
    val volumeName: String,
    val relativePath: String,
) {
    /**
     * Reports whether this location contains [other], respecting directory boundaries.
     *
     * Because [relativePath] is always slash-terminated, `Music/` covers `Music/DSD/` but not
     * `Music2/`.
     *
     * @param other Location to test.
     * @return `true` when both locations share the volume and [other] lies under this path.
     */
    fun covers(other: MediaStoreLocation): Boolean =
        volumeName == other.volumeName && other.relativePath.startsWith(relativePath)
}
