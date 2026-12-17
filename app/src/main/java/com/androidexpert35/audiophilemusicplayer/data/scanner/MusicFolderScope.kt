package com.androidexpert35.audiophilemusicplayer.data.scanner

import android.net.Uri

/**
 * One user-granted library location, expressed in every vocabulary the scan needs.
 *
 * The document tree ([treeUri]) is the authoritative scope: it carries the persisted read grant
 * and is the only way DSD containers and files outside MediaStore can be opened. The optional
 * [mediaStoreLocation] is an accelerator that exists only when the folder was verified to live
 * on a mounted volume of the AOSP external-storage provider. Opaque provider IDs never produce
 * MediaStore coordinates, because guessing them could leak rows from outside the grant.
 *
 * @property treeUri Persisted document-tree URI carrying the long-lived read grant.
 * @property providerAuthority Authority of the document provider serving the tree.
 * @property treeDocumentId Opaque document ID of the tree root inside its provider. Together
 *   with [providerAuthority] it is the folder's persistent identity.
 * @property providerCategory Privacy-safe classification of the provider, for diagnostics.
 * @property mediaStoreLocation Verified MediaStore coordinates, or `null` when the folder can
 *   only be read through the Storage Access Framework.
 * @property storageState Mount state of the volume behind the folder, when the provider exposes it.
 * @property displayPath Human-readable path or provider-supplied folder name shown in Settings.
 *   It is never used to open files.
 * @property storageLabel Localised volume or provider description shown next to [displayPath].
 */
data class MusicFolderScope(
    val treeUri: Uri,
    val providerAuthority: String,
    val treeDocumentId: String,
    val providerCategory: DocumentProviderCategory,
    val mediaStoreLocation: MediaStoreLocation?,
    val storageState: FolderStorageState,
    val displayPath: String,
    val storageLabel: String,
) {
    /**
     * Persistent identity of the folder root (provider authority + tree document ID), the same
     * format as [SafDocument.documentKey]. Used to keep playlist matches inside their own folder.
     */
    val rootKey: String get() = SafDocument.documentKeyOf(providerAuthority, treeDocumentId)

    /**
     * Reports whether walking this folder already covers everything inside [other].
     *
     * Containment is only claimed when it can be proven: either both folders have verified
     * MediaStore coordinates on the same volume and [other] lies below this path, or both are
     * the very same document of the same provider. Prefixes of opaque document IDs are never
     * compared, so two unrelated vendor folders are always kept as separate grants.
     *
     * @param other Folder to test.
     * @return `true` when [other] is provably contained in this folder.
     */
    fun covers(other: MusicFolderScope): Boolean {
        if (providerAuthority == other.providerAuthority && treeDocumentId == other.treeDocumentId) {
            return true
        }
        val ownLocation = mediaStoreLocation ?: return false
        val otherLocation = other.mediaStoreLocation ?: return false
        return providerAuthority == other.providerAuthority && ownLocation.covers(otherLocation)
    }
}
