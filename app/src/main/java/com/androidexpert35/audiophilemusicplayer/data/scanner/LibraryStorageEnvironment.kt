package com.androidexpert35.audiophilemusicplayer.data.scanner

import android.Manifest
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Environment
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import android.provider.DocumentsContract
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Read-only view of the platform facts the library scope depends on: mounted volumes, the
 * optional audio permission, and provider-supplied folder names.
 *
 * Isolating these calls keeps [MusicFolderScopeResolver] and the scan diagnostics testable and
 * keeps every framework type inside the Data layer.
 *
 * @property context Application context used for system services and permission checks.
 * @property contentResolver Resolver used to read provider metadata of a tree root.
 */
@Singleton
class LibraryStorageEnvironment @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val contentResolver: ContentResolver,
) {

    /**
     * Finds the storage volume an external-storage document ID refers to.
     *
     * @param volumeId Volume part of an external-storage document ID: `primary` or a UUID.
     * @return Volume snapshot, or `null` when no attached volume matches.
     */
    fun findVolume(volumeId: String): StorageVolumeInfo? = runCatching {
        val storageManager = context.getSystemService(StorageManager::class.java) ?: return null
        val volume = storageManager.storageVolumes.firstOrNull { candidate ->
            if (volumeId.equals(PRIMARY_VOLUME_ID, ignoreCase = true)) {
                candidate.isPrimary
            } else {
                candidate.uuid?.equals(volumeId, ignoreCase = true) == true
            }
        } ?: return null
        val state = volume.state
        StorageVolumeInfo(
            mediaStoreVolumeName = runCatching { volume.mediaStoreVolumeName }.getOrNull(),
            description = volume.getDescription(context).orEmpty(),
            isMounted = state == Environment.MEDIA_MOUNTED || state == Environment.MEDIA_MOUNTED_READ_ONLY,
        )
    }.getOrNull()

    /**
     * Counts the attached volumes that are mounted right now, for diagnostics only.
     *
     * @return Number of mounted volumes, or `-1` when the platform cannot be queried.
     */
    fun mountedVolumeCount(): Int = runCatching {
        context.getSystemService(StorageManager::class.java)
            ?.storageVolumes
            ?.count { volume ->
                volume.state == Environment.MEDIA_MOUNTED ||
                    volume.state == Environment.MEDIA_MOUNTED_READ_ONLY
            }
            ?: -1
    }.getOrDefault(-1)

    /**
     * Live set of the storage volumes that are mounted (read-write or read-only).
     *
     * Wraps `StorageManager.registerStorageVolumeCallback` in a `callbackFlow`: the current set
     * is emitted first, every state change emits a fresh snapshot, and the callback is
     * unregistered in `awaitClose`. Volume identities stay inside the Data layer and are never
     * logged. Where the platform refuses the callback the flow still emits the initial state.
     *
     * @return Flow of mounted volume identities (`primary` or the volume UUID).
     */
    fun observeMountedVolumes(): Flow<Set<String>> = callbackFlow {
        val storageManager = runCatching { context.getSystemService(StorageManager::class.java) }.getOrNull()
        fun snapshot(): Set<String> = runCatching {
            storageManager?.storageVolumes.orEmpty()
                .filter { volume -> volume.state == Environment.MEDIA_MOUNTED || volume.state == Environment.MEDIA_MOUNTED_READ_ONLY }
                .mapTo(HashSet()) { volume -> if (volume.isPrimary) PRIMARY_VOLUME_ID else volume.uuid.orEmpty() }
        }.getOrDefault(emptySet())

        trySend(snapshot())
        val callback = object : StorageManager.StorageVolumeCallback() {
            override fun onStateChanged(volume: StorageVolume) {
                trySend(snapshot())
            }
        }
        val registered = storageManager != null && runCatching {
            storageManager.registerStorageVolumeCallback(context.mainExecutor, callback)
        }.isSuccess
        awaitClose {
            if (registered) runCatching { storageManager?.unregisterStorageVolumeCallback(callback) }
        }
    }

    /**
     * Reports whether the optional `READ_MEDIA_AUDIO` permission is currently granted.
     *
     * The library works from document-tree grants alone; this flag only decides whether the
     * MediaStore accelerator can be used and is recorded in diagnostics.
     *
     * @return `true` when the permission is granted.
     */
    fun hasAudioPermission(): Boolean = runCatching {
        context.checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    /**
     * Reads the provider-supplied display name of a document inside a granted tree.
     *
     * Used to label folders whose document IDs are opaque, instead of showing a raw URI.
     *
     * @param treeUri Granted document-tree URI.
     * @param documentId Document to describe, usually the tree root.
     * @return Non-blank display name, or `null` when the provider does not supply one.
     */
    fun queryDisplayName(treeUri: Uri, documentId: String): String? = runCatching {
        val documentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)
        contentResolver.query(documentUri, DISPLAY_NAME_PROJECTION, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                if (index >= 0 && !cursor.isNull(index)) cursor.getString(index) else null
            } else {
                null
            }
        }
    }.getOrNull()?.trim()?.takeIf { it.isNotEmpty() }

    /**
     * Confirms that the root of a granted tree can be listed right now.
     *
     * Runs a single lightweight children query and closes it; see
     * [DocumentTreeQueries.probeTreeRoot]. Must be called off the main thread.
     *
     * @param treeUri Document-tree URI to probe.
     * @throws IncompleteDocumentListingException When the listing is missing or incomplete.
     * @throws SecurityException When the grant does not cover the tree.
     * @throws IllegalArgumentException When [treeUri] is not a document tree.
     */
    fun probeTreeRoot(treeUri: Uri) {
        DocumentTreeQueries.probeTreeRoot(contentResolver, treeUri)
    }

    /**
     * Resolves a localised fallback label for folders whose storage cannot be described.
     *
     * @param resId String resource to resolve.
     * @return Localised text.
     */
    fun string(resId: Int): String = context.getString(resId)

    private companion object {
        /** Document-tree volume ID the framework uses for primary external storage. */
        const val PRIMARY_VOLUME_ID = "primary"

        val DISPLAY_NAME_PROJECTION = arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
    }
}
