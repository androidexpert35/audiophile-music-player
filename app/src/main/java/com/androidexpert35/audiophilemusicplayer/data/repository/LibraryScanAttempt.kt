package com.androidexpert35.audiophilemusicplayer.data.repository

import com.androidexpert35.audiophilemusicplayer.data.scanner.DocumentProviderCategory
import com.androidexpert35.audiophilemusicplayer.data.scanner.MediaStoreScanMode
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
 * @property mediaStoreTracks Tracks whose tags came from a MediaStore row paired with a document.
 * @property documentTracks Tracks whose tags came from the documents themselves (conventional and DSD).
 * @property mediaStoreMode How the optional MediaStore accelerator was used; a
 *   [MediaStoreScanMode.FAILED_SAF_FALLBACK] attempt that committed is a recovered SAF-mode success.
 * @property mediaStoreFailureClass Exception class of a MediaStore failure, if any.
 * @property mediaStoreUnmatched MediaStore rows discarded because no unique document matched them.
 * @property tagsReused Unchanged documents whose stored tags were reused.
 * @property directoriesVisited Directories listed by the single folder walk.
 * @property excludedByPolicy Hidden or `.nomedia` audio skipped, as MediaStore would.
 * @property excludedShort Audio documents at most 30 seconds long.
 * @property unknownDuration Audio documents whose duration could not be read.
 * @property readFailures Audio documents that could not be opened.
 * @property idsKept Tracks that kept the ID on record.
 * @property idsNew Tracks that received a new ID.
 * @property idCollisions New IDs moved because the proposed one was taken.
 * @property playlists Playlist files found.
 * @property staleSelectionRetries Times a result was discarded because the selection changed.
 * @property durationMs Wall-clock duration of the attempt.
 * @property phaseDurationsMs Milliseconds spent in each phase reached, to show where a slow
 *   scan spends its time (folder walk, MediaStore query, tag reads, merge, commit).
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
    val mediaStoreMode: MediaStoreScanMode? = null,
    val mediaStoreFailureClass: String? = null,
    val mediaStoreUnmatched: Int = 0,
    val tagsReused: Int = 0,
    val directoriesVisited: Int = 0,
    val excludedByPolicy: Int = 0,
    val excludedShort: Int = 0,
    val unknownDuration: Int = 0,
    val readFailures: Int = 0,
    val idsKept: Int = 0,
    val idsNew: Int = 0,
    val idCollisions: Int = 0,
    val phaseDurationsMs: Map<LibraryScanPhase, Long> = emptyMap(),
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
        append(",documents=").append(documentTracks)
        append(",reused=").append(tagsReused).append(')')
        append(" mediaStore=").append(mediaStoreMode?.name ?: "NOT_REACHED")
        mediaStoreFailureClass?.let { append(" mediaStoreException=").append(it) }
        append(" mediaStoreUnmatched=").append(mediaStoreUnmatched)
        append(" walk(dirs=").append(directoriesVisited)
        append(",excludedPolicy=").append(excludedByPolicy).append(')')
        append(" dropped(short=").append(excludedShort)
        append(",unknownDuration=").append(unknownDuration)
        append(",unreadable=").append(readFailures).append(')')
        append(" ids(kept=").append(idsKept)
        append(",new=").append(idsNew)
        append(",collisions=").append(idCollisions).append(')')
        append(" playlists=").append(playlists)
        append(" staleRetries=").append(staleSelectionRetries)
        append(" durationMs=").append(durationMs)
        if (phaseDurationsMs.isNotEmpty()) {
            append(" phasesMs(")
            append(phaseDurationsMs.entries.sortedBy { it.key.ordinal }.joinToString(",") { "${it.key.name}=${it.value}" })
            append(')')
        }
    }
}
