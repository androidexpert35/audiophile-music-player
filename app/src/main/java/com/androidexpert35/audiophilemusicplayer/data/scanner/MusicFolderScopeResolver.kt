package com.androidexpert35.audiophilemusicplayer.data.scanner

import android.net.Uri
import android.provider.DocumentsContract
import com.androidexpert35.audiophilemusicplayer.R
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Translates a document-tree grant into the addressing schemes each scan pass speaks.
 *
 * The tree URI is always usable through the Storage Access Framework. MediaStore coordinates
 * are added only when they can be verified: the tree must come from the AOSP external-storage
 * provider, its document ID must follow the `volume:path` form (`primary:Music/DSD`), and the
 * volume must be attached and mounted with a MediaStore name. Every other provider — vendor
 * file managers, DAP-specific storage providers, cloud shortcuts — is treated as opaque: its
 * document ID is never split, and the folder is read through SAF only.
 *
 * @property environment Platform view of volumes and provider metadata.
 */
@Singleton
class MusicFolderScopeResolver @Inject constructor(
    private val environment: LibraryStorageEnvironment,
) {

    /**
     * Resolves a persisted tree URI into a [MusicFolderScope].
     *
     * @param treeUri Document-tree URI previously returned by the system folder chooser.
     * @return The resolved scope, or `null` only when [treeUri] is not a document tree at all.
     *   An opaque or unmapped tree still resolves, with a `null` MediaStore location.
     */
    fun resolve(treeUri: Uri): MusicFolderScope? {
        val authority = treeUri.authority?.takeIf { it.isNotEmpty() } ?: return null
        val documentId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }
            .getOrNull()
            ?.takeIf { it.isNotEmpty() }
            ?: return null
        val category = DocumentProviderCategory.fromAuthority(authority)

        return if (category == DocumentProviderCategory.EXTERNAL_STORAGE) {
            resolveExternalStorage(treeUri, authority, documentId)
        } else {
            null
        } ?: resolveOpaque(treeUri, authority, documentId, category)
    }

    /**
     * Resolves an external-storage tree whose document ID has the documented `volume:path`
     * shape, or returns `null` so the caller treats it as opaque.
     */
    private fun resolveExternalStorage(
        treeUri: Uri,
        authority: String,
        documentId: String,
    ): MusicFolderScope? {
        val separatorIndex = documentId.indexOf(':')
        if (separatorIndex <= 0) return null

        val volumeId = documentId.substring(0, separatorIndex)
        val displayPath = documentId.substring(separatorIndex + 1).trim('/')
        val volume = environment.findVolume(volumeId)
        val mediaStoreVolumeName = volume?.takeIf { it.isMounted }?.mediaStoreVolumeName

        return MusicFolderScope(
            treeUri = treeUri,
            providerAuthority = authority,
            treeDocumentId = documentId,
            providerCategory = DocumentProviderCategory.EXTERNAL_STORAGE,
            mediaStoreLocation = mediaStoreVolumeName?.let { volumeName ->
                MediaStoreLocation(
                    volumeName = volumeName,
                    relativePath = if (displayPath.isEmpty()) "" else "$displayPath/",
                )
            },
            storageState = if (volume?.isMounted == true) {
                FolderStorageState.AVAILABLE
            } else {
                FolderStorageState.UNAVAILABLE
            },
            displayPath = displayPath,
            storageLabel = volume?.description?.takeIf { it.isNotBlank() }
                ?: environment.string(R.string.music_folder_storage_unavailable_label),
        )
    }

    /**
     * Resolves a tree whose document ID cannot be interpreted. Its label comes from the
     * provider's own display name, never from the raw URI or ID.
     */
    private fun resolveOpaque(
        treeUri: Uri,
        authority: String,
        documentId: String,
        category: DocumentProviderCategory,
    ): MusicFolderScope = MusicFolderScope(
        treeUri = treeUri,
        providerAuthority = authority,
        treeDocumentId = documentId,
        providerCategory = category,
        mediaStoreLocation = null,
        storageState = FolderStorageState.UNKNOWN,
        displayPath = environment.queryDisplayName(treeUri, documentId).orEmpty(),
        storageLabel = environment.string(R.string.music_folder_other_location_label),
    )
}
