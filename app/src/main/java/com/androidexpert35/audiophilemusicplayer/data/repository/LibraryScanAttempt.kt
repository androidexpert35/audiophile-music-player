package com.androidexpert35.audiophilemusicplayer.data.repository

import com.androidexpert35.audiophilemusicplayer.data.scanner.DocumentProviderCategory
import com.androidexpert35.audiophilemusicplayer.domain.model.common.LibraryResourceError

/**
 * Bounded, privacy-safe summary of one library scan attempt for support reports.
 *
 * Holds only counts, categories, codes and exception class names. It never contains URIs,
 * paths, document IDs, volume identifiers, folder names, tags, SQL arguments or exception
 * messages.
 *
 * @property phase Last phase reached; for a failure, the phase that failed.
 * @property failure Stable failure code, or `null` when the attempt committed.
 * @property failureClass Fully qualified class of the exception behind [failure], if any.
 * @property audioPermissionGranted Whether the optional audio permission was held.
 * @property foldersStored Folders on record.
 * @property foldersReadable Folders ready to scan.
 * @property foldersGrantLost Folders on record without a persisted grant (or unresolvable).
 * @property foldersStorageUnavailable Folders whose volume is unmounted.
 * @property foldersWithMediaStoreLocation Readable folders with verified MediaStore coordinates.
 * @property providerCategories Number of stored folders per provider category.
 * @property mountedVolumes Mounted storage volumes, `-1` when unknown.
 * @property mediaStoreTracks Tracks returned by MediaStore.
 * @property documentTracks Tracks found by walking document trees.
 * @property playlists Playlist files found.
 * @property staleSelectionRetries Times a result was discarded because the selection changed.
 * @property durationMs Wall-clock duration of the attempt.
 */
data class LibraryScanAttempt(
    val phase: LibraryScanPhase,
    val failure: LibraryResourceError?,
    val failureClass: String?,
    val audioPermissionGranted: Boolean,
    val foldersStored: Int,
    val foldersReadable: Int,
    val foldersGrantLost: Int,
    val foldersStorageUnavailable: Int,
    val foldersWithMediaStoreLocation: Int,
    val providerCategories: Map<DocumentProviderCategory, Int>,
    val mountedVolumes: Int,
    val mediaStoreTracks: Int,
    val documentTracks: Int,
    val playlists: Int,
    val staleSelectionRetries: Int,
    val durationMs: Long,
) {
    /**
     * Renders the attempt as one stable `key=value` line for logcat and the session report.
     *
     * @return Single-line description without any user data.
     */
    fun toDiagnosticLine(): String = buildString {
        append("Library scan: phase=").append(phase.name)
        append(" outcome=").append(failure?.let { "${it.code}:${it.name}" } ?: "success")
        failureClass?.let { append(" exception=").append(it) }
        append(" audioPermission=").append(audioPermissionGranted)
        append(" folders(stored=").append(foldersStored)
        append(",readable=").append(foldersReadable)
        append(",grantLost=").append(foldersGrantLost)
        append(",storageUnavailable=").append(foldersStorageUnavailable)
        append(",mediaStoreMapped=").append(foldersWithMediaStoreLocation).append(')')
        append(" providers=")
        append(providerCategories.entries.sortedBy { it.key.ordinal }.joinToString(",") { "${it.key.name}:${it.value}" })
        append(" mountedVolumes=").append(mountedVolumes)
        append(" tracks(mediaStore=").append(mediaStoreTracks)
        append(",documents=").append(documentTracks).append(')')
        append(" playlists=").append(playlists)
        append(" staleRetries=").append(staleSelectionRetries)
        append(" durationMs=").append(durationMs)
    }
}
