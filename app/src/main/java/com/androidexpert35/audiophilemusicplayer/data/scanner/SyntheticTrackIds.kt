package com.androidexpert35.audiophilemusicplayer.data.scanner

/**
 * Deterministic identifiers for library rows that have no MediaStore ID to borrow.
 *
 * Track IDs live in the negative range so a freshly allocated one never equals a MediaStore
 * `_ID`; the identity reconciler still checks every allocation against IDs already in use,
 * because a negative ID is not proof of a DSD file and a positive one is not proof of a free
 * MediaStore slot.
 */
object SyntheticTrackIds {

    private const val FNV_OFFSET_BASIS = -3750763034362895579L
    private const val FNV_PRIME = 1099511628211L

    /**
     * Proposes a negative track ID for a document.
     *
     * Derived from a 64-bit FNV-1a hash of [documentKey], so the proposal is stable across scans;
     * collisions are resolved (and then persisted) by the identity reconciler.
     *
     * @param documentKey Persistent document identity (authority + document ID).
     * @return Negative, non-zero ID.
     */
    fun forDocumentKey(documentKey: String): Long {
        var hash = FNV_OFFSET_BASIS
        documentKey.forEach { character ->
            hash = hash xor character.code.toLong()
            hash *= FNV_PRIME
        }
        return -(hash and Long.MAX_VALUE) - 1L
    }

    /**
     * Groups document-only tracks under a synthetic album or artist ID, with the same 31-bit
     * formula the DSD scanner has always used for its own albums and artists.
     *
     * @param name Album or artist key.
     * @return Negative, non-zero ID.
     */
    fun forName(name: String): Long = -(name.hashCode().toLong().and(0x7FFF_FFFFL) + 1L)
}
