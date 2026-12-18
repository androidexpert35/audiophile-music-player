package com.androidexpert35.audiophilemusicplayer.data.scanner

/**
 * Lightweight reference to one library-relevant file found inside a granted folder.
 *
 * Holds only what the walk already received from the provider listing — never file bytes or
 * artwork — so a large library can be enumerated without keeping media in memory.
 *
 * @property folder Granted folder whose tree grant makes [documentUri] openable.
 * @property documentId Provider document ID, treated as opaque.
 * @property documentUri Document URI built with `DocumentsContract.buildDocumentUriUsingTree`
 *   from [folder]'s tree, so it stays openable through that persisted grant.
 * @property displayName File name as reported by the provider.
 * @property mimeType MIME type as reported by the provider, empty when absent.
 * @property sizeBytes Size in bytes, `0` when the provider does not report it.
 * @property lastModifiedMs Modification time in epoch milliseconds, `0` when not reported.
 * @property parentSegments Directory names between the folder root and this file, root first.
 *   Used to rebuild MediaStore coordinates and to anchor relative playlist entries; never
 *   used to open the file.
 * @property kind Category assigned during the walk.
 */
data class SafDocument(
    val folder: MusicFolderScope,
    val documentId: String,
    val documentUri: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val parentSegments: List<String>,
    val kind: SafDocumentKind,
) {
    /**
     * Persistent identity of the document: provider authority plus document ID.
     *
     * It does not depend on which granted tree the document was reached through, so the same
     * file keeps its identity when the user re-picks a parent or child folder.
     */
    val documentKey: String get() = documentKeyOf(folder.providerAuthority, documentId)

    /**
     * Human-readable path shown as scan feedback and used for playlist matching: the folder's
     * display path followed by [parentSegments] and [displayName].
     */
    val displayPath: String
        get() = (listOf(folder.displayPath).filter(String::isNotEmpty) + parentSegments + displayName)
            .joinToString("/")

    /** Display path of the directory holding this document. */
    val parentDisplayPath: String
        get() = (listOf(folder.displayPath).filter(String::isNotEmpty) + parentSegments).joinToString("/")

    /** Builds persistent document identities shared by the walk and the identity reconciler. */
    companion object {
        /**
         * Joins a provider authority and a document ID into one unambiguous key.
         *
         * Authorities never contain `/`, so the first slash always separates the two parts
         * whatever characters the opaque document ID contains.
         *
         * @param authority Document provider authority.
         * @param documentId Opaque document ID.
         * @return Stable key.
         */
        fun documentKeyOf(authority: String, documentId: String): String = "$authority/$documentId"
    }
}
