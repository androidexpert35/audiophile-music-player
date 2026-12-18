package com.androidexpert35.audiophilemusicplayer.data.scanner

import android.content.ContentResolver
import android.database.Cursor
import android.net.Uri
import android.os.CancellationSignal
import android.provider.DocumentsContract

/**
 * Shared, strict directory listing for granted document trees.
 *
 * Both the folder-selection probe and the scan walks go through here so they agree on one rule:
 * a listing is either complete or it is an error. A `null` cursor, a provider still loading, or
 * a provider-reported error throws [IncompleteDocumentListingException] instead of silently
 * reading as an empty directory.
 */
internal object DocumentTreeQueries {

    /** Minimal projection used when only the readability of a directory matters. */
    val PROBE_PROJECTION: Array<String> = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID)

    /**
     * Lists the children of [documentId] inside the granted tree [treeUri].
     *
     * URIs are always built with [DocumentsContract.buildChildDocumentsUriUsingTree]; nothing is
     * concatenated, so the query can never escape the granted tree. The caller owns the returned
     * cursor and must close it (`use {}`).
     *
     * @param contentResolver Resolver used for the provider query.
     * @param treeUri Persisted document-tree URI holding the grant.
     * @param documentId Directory document ID inside that tree.
     * @param projection Columns to request.
     * @param cancellationSignal Signal forwarded to providers that support aborting a listing,
     *   or `null` to issue a plain query.
     * @return Open cursor over a complete listing.
     * @throws IncompleteDocumentListingException When the provider returns no cursor, reports
     *   that the listing is still loading, or reports an error.
     * @throws SecurityException When the grant no longer covers the tree.
     */
    fun queryChildren(
        contentResolver: ContentResolver,
        treeUri: Uri,
        documentId: String,
        projection: Array<String>,
        cancellationSignal: CancellationSignal? = null,
    ): Cursor {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, documentId)
        val cursor = if (cancellationSignal == null) {
            contentResolver.query(childrenUri, projection, null, null, null)
        } else {
            contentResolver.query(childrenUri, projection, null, null, null, cancellationSignal)
        } ?: throw IncompleteDocumentListingException(IncompleteDocumentListingException.Reason.NO_CURSOR)
        val extras = cursor.extras
        val failure = when {
            extras?.getBoolean(DocumentsContract.EXTRA_LOADING, false) == true ->
                IncompleteDocumentListingException.Reason.STILL_LOADING
            // The provider's error text is deliberately not read: it may contain paths.
            extras?.containsKey(DocumentsContract.EXTRA_ERROR) == true ->
                IncompleteDocumentListingException.Reason.PROVIDER_ERROR
            else -> null
        }
        if (failure != null) {
            cursor.close()
            throw IncompleteDocumentListingException(failure)
        }
        return cursor
    }

    /**
     * Confirms that the root of [treeUri] can actually be listed right now.
     *
     * An empty but valid listing counts as readable: it is different from a `null` cursor or
     * a provider error.
     *
     * @param contentResolver Resolver used for the provider query.
     * @param treeUri Document-tree URI to probe.
     * @throws IncompleteDocumentListingException When the listing is missing or incomplete.
     * @throws SecurityException When the grant does not cover the tree.
     * @throws IllegalArgumentException When [treeUri] is not a document tree.
     */
    fun probeTreeRoot(contentResolver: ContentResolver, treeUri: Uri) {
        val rootId = DocumentsContract.getTreeDocumentId(treeUri)
        queryChildren(contentResolver, treeUri, rootId, PROBE_PROJECTION).use { }
    }

    /**
     * Reads an optional `long` column, treating an absent column or SQL `NULL` as [fallback].
     *
     * `COLUMN_SIZE` and `COLUMN_LAST_MODIFIED` are optional in the DocumentsProvider contract,
     * so a provider omitting them must not abort a scan.
     *
     * @param cursor Cursor positioned on a row.
     * @param columnIndex Index from [Cursor.getColumnIndex], negative when the column is absent.
     * @param fallback Value returned when the column is absent or null.
     * @return Column value or [fallback].
     */
    fun optionalLong(cursor: Cursor, columnIndex: Int, fallback: Long = 0L): Long =
        if (columnIndex < 0 || cursor.isNull(columnIndex)) fallback else cursor.getLong(columnIndex)
}
