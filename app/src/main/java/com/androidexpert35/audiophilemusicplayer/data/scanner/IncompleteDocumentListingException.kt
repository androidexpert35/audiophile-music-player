package com.androidexpert35.audiophilemusicplayer.data.scanner

import java.io.IOException

/**
 * Signals that a document provider did not return a complete directory listing.
 *
 * A listing that is missing, still loading, or flagged with a provider error must not be read
 * as "this directory is empty": doing so would let a transient provider hiccup wipe part of the
 * catalogue. The message carries only the [reason] name — never a URI or provider text.
 *
 * @property reason Why the listing cannot be trusted.
 */
class IncompleteDocumentListingException(
    val reason: Reason,
) : IOException("Document listing incomplete: ${reason.name}") {

    /** Why a directory listing was rejected. */
    enum class Reason {
        /** The provider returned no cursor at all. */
        NO_CURSOR,

        /** The provider reported `EXTRA_LOADING`: the result is still being fetched. */
        STILL_LOADING,

        /** The provider reported `EXTRA_ERROR` alongside the cursor. */
        PROVIDER_ERROR,
    }
}
